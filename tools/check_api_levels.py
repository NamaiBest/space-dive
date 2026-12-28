#!/usr/bin/env python3
# Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
"""Fails when the app uses an Android API newer than minSdkVersion without a check that protects it.

    ANDROID_HOME=... python3 tools/check_api_levels.py              compiles the app first
    ANDROID_HOME=... python3 tools/check_api_levels.py CLASSES_DIR  uses classes that are already compiled

Needs JDK 17 (javac and javap on the PATH or in JAVA_HOME), platform 36 and build tools 35.0.0. Uses no network.
It follows each method's branches, so "if(SDK_INT>=31)" covers only the code that runs after it. It does not look
into callers: put the check in the method that uses the API, or add the use to REVIEWED with the reason.
It does not see reflection, numbers and strings written out by hand, or what a phone maker changed.
"""
import collections, os, pathlib, re, subprocess, sys, tempfile
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
MAIN = ROOT / "app/src/main"
A = "{http://schemas.android.com/apk/res/android}"
# Uses that are safe although no check protects them. "where: API" -> (level, reason). An entry that is no longer needed fails too.
REVIEWED = {
    "AndroidManifest.xml: permission.READ_MEDIA_IMAGES": (33, "an unknown permission is ignored; PhotoActivity asks for READ_EXTERNAL_STORAGE below 33"),
    "AndroidManifest.xml: permission.READ_MEDIA_VISUAL_USER_SELECTED": (34, "an unknown permission is ignored; PhotoActivity asks for it from 34"),
    "chat_link.xml: attr.isAccessibilityTool": (31, "an unknown attribute is ignored; false is also the default"),
}


def tool(name):
    home = os.environ.get("JAVA_HOME")
    return str(pathlib.Path(home, "bin", name)) if home else name


def run(*cmd):
    done = subprocess.run([str(c) for c in cmd], capture_output=True, text=True)
    if done.returncode:
        sys.exit("API levels: %s failed\n%s%s" % (pathlib.Path(str(cmd[0])).name, done.stdout, done.stderr))
    return done.stdout


def build(sdk, out):
    """The same steps as build.sh, up to the class files."""
    bt = pathlib.Path(os.environ.get("HALO_BUILD_TOOLS") or sdk / "build-tools/35.0.0")
    jar = pathlib.Path(os.environ.get("HALO_ANDROID_JAR") or sdk / "platforms/android-36/android.jar")
    run(bt / "aapt2", "compile", "--dir", MAIN / "res", "-o", out / "res.zip")
    run(bt / "aapt2", "link", "--manifest", MAIN / "AndroidManifest.xml", "-I", jar, "--java", out / "gen", "-o", out / "res.apk", out / "res.zip")
    sources = sorted(MAIN.glob("java/**/*.java")) + sorted((out / "gen").rglob("R.java"))
    run(tool("javac"), "-nowarn", "-Xlint:-options", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-bootclasspath",
        "%s:%s" % (jar, bt / "core-lambda-stubs.jar"), "-d", out / "classes", *sources)
    return out / "classes"


class Levels:
    """When each framework class and member appeared, from the SDK's own list."""

    def __init__(self, file):
        self.since, self.members, self.parents = {}, {}, {}
        for c in ET.parse(file).getroot().iter("class"):
            name, level = c.get("name"), int(c.get("since", 1))
            self.since[name] = level
            self.members[name] = {m.get("name"): int(m.get("since", level)) for m in c if m.tag in ("method", "field")}
            self.parents[name] = [(p.get("name"), int(p.get("since", 1))) for p in c if p.tag in ("extends", "implements")]

    def member(self, owner, name, app):
        """The lowest level at which owner has this member, itself or by inheritance. None: the app's own, or not a framework class."""
        found, todo, best = [], [(owner, 1)], {}
        while todo:
            c, least = todo.pop()
            if best.get(c, 1 << 30) <= least:
                continue
            best[c] = least
            if c in app:
                if name in app[c][1]:
                    return None
                todo += [(p, least) for p in app[c][0]]
            elif c in self.since:
                least = max(least, self.since[c])
                if name in self.members[c]:
                    found.append(max(least, self.members[c][name]))
                todo += [(p, max(least, since)) for p, since in self.parents[c]]
        return min(found) if found else None


INSTRUCTION = re.compile(r"^\s+(\d+): (\w+)\s*(.*)$")
CATCH = re.compile(r"^\s+(\d+)\s+(\d+)\s+(\d+)\s+(?:Class (\S+)|any)$")
FLIP = {"lt": "gt", "gt": "lt", "le": "ge", "ge": "le", "eq": "eq", "ne": "ne"}
OPPOSITE = {"lt": "ge", "ge": "lt", "gt": "le", "le": "gt", "eq": "ne", "ne": "eq"}


def parse(text):
    """Class name -> ([parents], {own members}, [(method, instructions, catches)]) from javap -c -p."""
    app, cls, method, switch = {}, None, None, None
    for line in text.splitlines():
        head = re.match(r"^(?:[\w-]+ )*?(?:class|interface|enum) ([\w.$]+)(?:<.*>)?(?: extends (.+?))?(?: implements (.+?))? \{$", re.sub(r"<[^{]*>", "", line))
        if head and not line.startswith(" "):
            up = ((head.group(2) or "") + "," + (head.group(3) or "")).replace(".", "/").replace(" ", "")
            cls = head.group(1).replace(".", "/")
            app[cls] = ([p for p in up.split(",") if p] or ["java/lang/Object"], set(), [])
            method = None
            continue
        if cls and re.match(r"^  \S.*;$", line):
            name = re.sub(r"<[^(]*>", "", line).split("(")[0].rstrip(";").split()[-1]
            app[cls][1].add("<init>" if name.replace(".", "/") == cls else name)
            method = (line.strip(), [], [])
            app[cls][2].append(method)
            continue
        if switch is not None:
            if line.strip() == "}":
                switch = None
            else:
                switch.append(int(line.split(":")[1]))
            continue
        at = INSTRUCTION.match(line)
        if at and method:
            jumps = []
            method[1].append((int(at.group(1)), at.group(2), at.group(3), jumps))
            if at.group(2) in ("tableswitch", "lookupswitch"):
                switch = jumps
            continue
        at = CATCH.match(line)
        if at and method:
            method[2].append((int(at.group(1)), int(at.group(2)), int(at.group(3)), at.group(4)))
    return app


def number(op, rest):
    if op.startswith("iconst_"):
        return -1 if op == "iconst_m1" else int(op[-1])
    return int(rest.split()[0]) if op in ("bipush", "sipush") else None


def known(code, catches, least):
    """The lowest Android level at which each instruction can run, following every branch."""
    index = {ins[0]: i for i, ins in enumerate(code)}
    level, todo = {0: least}, [0]
    while todo:
        i = todo.pop()
        at, op, rest, jumps = code[i]
        now, out = level[i], []
        test = re.match(r"if_icmp(\w\w)$", op)
        if op.startswith("if") or op.startswith("goto"):
            yes = no = now
            if test and i > 1:
                a, b, how = code[i - 2], code[i - 1], test.group(1)
                if "VERSION.SDK_INT" in b[2]:
                    a, b, how = b, a, FLIP[how]
                n = number(b[1], b[2])
                if "VERSION.SDK_INT" in a[2] and n is not None:
                    sure = {"ge": n, "gt": n + 1, "eq": n}
                    yes, no = max(now, sure.get(how, 0)), max(now, sure.get(OPPOSITE[how], 0))
            out.append((index[int(rest.split()[0])], yes))
            if op.startswith("if"):
                out.append((i + 1, no))
        elif jumps:
            out += [(index[j], now) for j in jumps]
        elif not re.match(r"[ilfda]?return$|athrow$", op):
            out.append((i + 1, now))
        out += [(index[target], now) for start, end, target, _ in catches if start <= at < end]
        for j, value in out:
            if j < len(code) and value < level.get(j, 1 << 30):
                level[j] = value
                todo.append(j)
    return level


def bytecode(app, levels, least):
    """Every too-new class, method or field the compiled code can reach."""
    for cls, (parents, _, methods) in app.items():
        for p in parents:
            if levels.since.get(p, 0) > least:
                yield cls, p, levels.since[p]
        for _, code, catches in methods:
            level = known(code, catches, least) if code else {}
            for start, _, _, caught in catches:
                if caught and levels.since.get(caught, 0) > least:
                    yield cls, "catch " + caught, levels.since[caught]
            for i, (_, op, rest, _) in enumerate(code):
                if i not in level or "//" not in rest:
                    continue
                kind, _, ref = rest.split("//", 1)[1].strip().partition(" ")
                ref = ref.replace('"', "").split(" ")[0]
                names = []
                if kind == "class":
                    names.append((re.sub(r"^\[*L?|;$", "", ref), None))
                elif kind in ("Method", "InterfaceMethod", "Field"):
                    full, _, sign = ref.partition(":")
                    owner, _, member = full.rpartition(".")
                    owner = owner or cls
                    names.append((owner, member + sign if sign.startswith("(") else member))
                for owner, member in names:
                    if owner.startswith("["):
                        continue
                    need = levels.since.get(owner, 0) if member is None else levels.member(owner, member, app) or levels.since.get(owner, 0)
                    if need > level[i]:
                        yield cls, owner + ("." + member if member else ""), need


def constants(levels, least):
    """The compiler copies a constant's value, so its name is only in the source."""
    fields = collections.defaultdict(list)
    for c, members in levels.members.items():
        for f, need in members.items():
            if need > least and "(" not in f:
                package, _, name = c.rpartition("/")
                fields[f].append((package.replace("/", "."), name.replace("$", "."), need))
    for file in sorted(MAIN.glob("java/**/*.java")):
        source = file.read_text(encoding="utf-8")
        imports = re.findall(r"^\s*import (?:static )?([\w.]+(?:\.\*)?);", source, re.M)
        source = re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])+\'|/\*.*?\*/|//[^\n]*', lambda m: " " if m.group()[0] == "/" else "0", source, flags=re.S)
        blocks = [least]  # What the checks around each open brace make certain. A check counts for its whole statement.
        for statement, end in re.findall(r"([^;{}]*)([;{}]|$)", source):
            sure = max([blocks[-1]] + [int(n) + (sign == ">") for sign, n in re.findall(r"SDK_INT\s*(>=?)\s*(\d+)", statement)])
            for path, f in re.findall(r"([\w.]*\b[A-Z]\w*)\.([A-Z][A-Z0-9_]+)\b", statement):
                for package, name, need in fields.get(f, ()):
                    full = package + "." + name
                    used = [full] + [full[len(i.rpartition(".")[0]) + 1:] for i in imports if full == i or full.startswith(i + ".") or i == package + ".*"]
                    if path in used and need > sure:
                        yield file.name, name + "." + f, need
            if end == "{":
                blocks.append(sure)
            elif end == "}" and len(blocks) > 1:
                blocks.pop()


def resources(levels, least):
    for file in [MAIN / "AndroidManifest.xml"] + sorted(MAIN.glob("res/**/*.xml")):
        qualifier = re.search(r"-v(\d+)$", file.parent.name)
        floor = max(least, int(qualifier.group(1)) if qualifier else 0)
        for e in ET.parse(file).getroot().iter():
            found = [("attr", a[len(A):]) for a in e.attrib if a.startswith(A)]
            for v in list(e.attrib.values()) + [e.text or ""]:
                found += re.findall(r"^\s*[@?]android:(\w+)/([\w.]+)", v)
                found += [("permission", p) for p in re.findall(r"^android\.permission\.(\w+)$", v)]
            if e.tag == "item" and e.get("name", "").startswith("android:"):
                found.append(("attr", e.get("name")[8:]))
            for kind, name in found:
                where = "android/Manifest$permission" if kind == "permission" else "android/R$" + kind
                need = levels.members.get(where, {}).get(name.replace(".", "_"), 0)
                if need > floor:
                    yield file.name, kind + "." + name, need


def main():
    sdk = pathlib.Path(os.environ.get("ANDROID_HOME") or pathlib.Path.home() / "Android/Sdk")
    least = int(ET.parse(MAIN / "AndroidManifest.xml").getroot().find("uses-sdk").get(A + "minSdkVersion"))
    listing = sdk / "platforms/android-36/data/api-versions.xml"
    if not listing.is_file():
        sys.exit("API levels: %s is missing. Set ANDROID_HOME to an Android SDK with platform 36" % listing)
    levels = Levels(listing)
    with tempfile.TemporaryDirectory() as temp:
        classes = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else build(sdk, pathlib.Path(temp))
        files = sorted(classes.rglob("*.class"))
        if not files:
            sys.exit("API levels: no classes in %s" % classes)
        app = parse(run(tool("javap"), "-c", "-p", *files))
    uses = sum(len(code) for _, _, methods in app.values() for _, code, _ in methods)
    if len(app) != len(files) or not uses:
        sys.exit("API levels: read %d of %d classes. javap's output is not as expected." % (len(app), len(files)))
    found = {}
    for source in (bytecode(app, levels, least), constants(levels, least), resources(levels, least)):
        for where, what, need in source:
            found["%s: %s" % (where.rpartition("/")[2], what)] = need
    bad = ["%s needs Android API %d, but minSdkVersion is %d and no check protects it" % (k, n, least)
           for k, n in sorted(found.items()) if k not in REVIEWED or REVIEWED[k][0] != n]
    bad += ["%s is in REVIEWED but no longer needed. Remove it" % k for k, (n, _) in sorted(REVIEWED.items()) if k not in found and n > least]
    if bad:
        sys.exit("API levels: " + "\nAPI levels: ".join(bad))
    print("API levels passed: %d classes and %d instructions for API %d and later, %d reviewed exceptions" % (len(app), uses, least, len(found)))


if __name__ == "__main__":
    main()
