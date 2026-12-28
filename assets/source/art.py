# Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
"""Draws the Space Dive artwork: README banner, social preview, poster and logo.

Usage: python3 art.py            Needs Google Chrome and the DM Sans font (OFL).
Set CHROME to use another Chromium browser. Images are written to assets/.
"""
import math, os, pathlib, random, subprocess, tempfile

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent
CHROME = os.environ.get("CHROME", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
LILAC, BLUE, CYAN = "#EFA8FF", "#A3AAFF", "#78F3F7"
GLOW = "#38edff,#2580ff,#6842ff,#b05aff,#ff62bc,#ffb758,#ff5f8c,#974bff,#386aff,#38edff"  # the app's own edge light


def gradient(name, r):
    return (f'<linearGradient id="{name}" gradientUnits="userSpaceOnUse" x1="{-r}" y1="{-r}" x2="{r}" y2="{r}">'
            f'<stop offset=".12" stop-color="{LILAC}"/><stop offset=".5" stop-color="{BLUE}"/><stop offset=".88" stop-color="{CYAN}"/></linearGradient>')


def mark(size):
    """The Orbit logo, with the same proportions as the app icon."""
    return (f'<svg class="mark" width="{size}" height="{size}" viewBox="-11 -11 22 22"><defs>{gradient("m", 9)}</defs>'
            '<g fill="none" stroke="url(#m)" stroke-width="2"><circle r="9.2"/><ellipse rx="9.2" ry="4.6" transform="rotate(-35)"/></g></svg>')


def orbit(r, front):
    """The logo again, big enough for a phone to dive through. The near side of the ring passes in front of it."""
    w, s = r * .062, 2.8 * r
    x, y = r * math.cos(math.radians(35)), r * math.sin(math.radians(35))
    side = lambda sweep: f'<path d="M{-x:.2f},{y:.2f}A{r},{r * .5} -35 0 {sweep} {x:.2f},{-y:.2f}"/>'
    k = "f" if front else "b"
    defs = gradient(k, r) + f'<filter id="{k}s" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="{12 if front else 24}"/></filter>'
    if front:  # Its shadow falls on the phone only.
        defs += '<clipPath id="p"><rect x="-148" y="-310" width="296" height="620" rx="50" transform="rotate(7)"/></clipPath>'
        under = f'<g clip-path="url(#p)"><g stroke="#03050f" opacity=".85" transform="translate(0 16)" filter="url(#fs)">{side(0)}</g></g>'
        body = side(0)
    else:
        body = f'{side(1)}<circle r="{r}"/>'
        under = f'<g filter="url(#bs)" opacity=".4">{body}</g>'
    return (f'<svg class="orbit" width="{s}" height="{s}" viewBox="{-s / 2} {-s / 2} {s} {s}">'
            f'<defs>{defs}</defs><g fill="none" stroke="url(#{k})" stroke-width="{w}">{under}{body}</g></svg>')


def stars(w, h, n, clear, seed=7):
    """Scattered stars, none behind the words."""
    rnd = random.Random(seed)
    left, top, right, bottom = clear
    spots = [p for p in ((rnd.uniform(0, w), rnd.uniform(0, h)) for _ in range(n)) if not (left < p[0] < right and top < p[1] < bottom)]
    dots = "".join(f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{rnd.choice((.7, .7, 1, 1, 1.6))}" '
                   f'fill="{rnd.choice(("#fff", "#fff", LILAC, CYAN))}" opacity="{rnd.uniform(.15, .7):.2f}"/>' for x, y in spots)
    return f'<svg class="stars" width="{w}" height="{h}">{dots}</svg>'


def phone():
    rows = "<b class=colon>:</b>".join(f'<div class="wheel"><i>{a}</i><b>{b}</b><i>{c}</i></div>' for a, b, c in (("6", "7", "8"), ("59", "00", "01")))
    return f'''<div class="phone"><div class="screen">
      <div class="pill"><div class="row">{mark(20)}<strong>Setting alarm</strong><span class="mute"><svg viewBox="0 0 24 24" width="13"><path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round"/></svg></span><span class="stop"></span></div>
      <p>“Set an alarm for 7 tomorrow morning”</p></div>
      <div class="time">{rows}<em>AM</em></div>
      <div class="field"><small>Tomorrow</small><u></u></div>
    </div></div>'''


CSS = '''*{box-sizing:border-box;margin:0}body{width:WIDTHpx;height:HEIGHTpx;overflow:hidden;position:relative;color:#f4f7ff;font-family:"DM Sans";
background:radial-gradient(circle at var(--x) var(--y),#26285f 0,#141a40 26%,#0a1024 58%,#070b1a 100%)}
.stars{position:absolute;inset:0}.scene{position:absolute;left:var(--x);top:var(--y);transform:scale(var(--s))}
.orbit{position:absolute;transform:translate(-50%,-50%)}
.phone{position:absolute;width:296px;height:620px;transform:translate(-50%,-50%) rotate(7deg);border-radius:50px;padding:4px;
background:conic-gradient(from 200deg,GLOW);box-shadow:0 0 34px #7a5cffaa,0 0 110px #4a6cff66,0 40px 80px #04061699}
.screen{position:relative;width:100%;height:100%;border-radius:46px;background:linear-gradient(170deg,#10142c,#0b1021 45%,#0d1a2c);overflow:hidden;
box-shadow:inset 0 0 26px #8a5cff88,inset 0 0 60px #2580ff33}
.pill{position:absolute;left:14px;right:14px;top:14px;border-radius:24px;background:#080a12f2;border:1px solid #d5def54d;padding:0 9px 15px 13px}
.row{display:flex;align-items:center;height:46px;gap:9px;font-size:15px}.row strong{font-weight:600;flex:1}
.mute,.stop{width:28px;height:28px;border-radius:50%;background:#39415a;display:grid;place-items:center}.stop{background:#e03546}.stop:after{content:"";width:9px;height:9px;border-radius:2px;background:#fff}
.pill p{font-size:14.5px;line-height:1.4;color:#dfe5f5;padding-right:8px}
.time{position:absolute;top:188px;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:26px;font-variant-numeric:tabular-nums}
.wheel{display:grid;justify-items:center}.wheel b{font-size:74px;line-height:88px;font-weight:500;letter-spacing:-.04em}.wheel i{font-style:normal;font-size:34px;color:#8b96b8;opacity:.42;line-height:46px}
.colon{font-size:58px;font-weight:500;margin:-10px -16px 0;color:#8b96b8}.time em{font-style:normal;font-size:20px;color:#91f2df;margin-left:-12px;margin-top:22px}
.field{position:absolute;left:26px;right:26px;top:378px;border-radius:20px;background:#202b4388;padding:17px 18px;display:flex;justify-content:space-between;align-items:center;font-size:19px}.field small{font-size:16px;color:#dfe5f5}
.field u{width:42px;height:24px;border-radius:12px;background:#91f2df;position:relative}.field u:after{content:"";position:absolute;right:3px;top:3px;width:18px;height:18px;border-radius:50%;background:#0b1021}
h1{font-weight:700;letter-spacing:-.045em;line-height:.95}h2{font-weight:500;letter-spacing:-.02em;line-height:1.16}.copy{position:absolute}.copy p{color:#c7d2ea;line-height:1.45}
EXTRA'''


def page(name, w, h, x, y, scale, copy, extra, n, clear, sharp=2):
    css = CSS.replace("WIDTH", str(w)).replace("HEIGHT", str(h)).replace("GLOW", GLOW).replace("EXTRA", extra)
    html = (f'<!doctype html><meta charset="utf-8"><style>:root{{--x:{x}px;--y:{y}px;--s:{scale}}}{css}</style><body>{stars(w, h, n, clear)}'
            f'<div class="scene">{orbit(350, False)}{phone()}{orbit(350, True)}</div><div class="copy">{copy}</div></body>')
    with tempfile.TemporaryDirectory() as d:
        source = pathlib.Path(d, "page.html")
        source.write_text(html, encoding="utf-8")
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--force-device-scale-factor={sharp}", f"--user-data-dir={d}/profile",
                        f"--window-size={w},{h}", f"--screenshot={OUT / name}", source.as_uri()], check=True, stderr=subprocess.DEVNULL)
    print(name, (OUT / name).stat().st_size // 1024, "KB")


TITLE = f'{mark(76)}<h1>Space Dive</h1><h2>Your AI agent for<br>tasks on your phone.</h2>'

if __name__ == "__main__":
    banner = (1280, 640, 925, 322, .82, TITLE + '<p>Say it once. Watch your phone do it.</p><small>For Android</small>', '''
.copy{left:88px;top:112px}h1{font-size:92px;margin:26px 0 22px}h2{font-size:36px}.copy p{font-size:21px;margin-top:22px}
.copy>small{display:inline-block;margin-top:30px;font-size:17px;font-weight:600;color:#91f2df}''', 190, (70, 100, 580, 540))
    page("banner.png", *banner)
    page("social-preview.png", *banner, sharp=1)  # GitHub accepts up to 1 MB
    page("poster.png", 1080, 1620, 540, 930, 1.2, TITLE + '<footer><b>Say it once. Watch your phone do it.</b><span>For Android</span></footer>', '''
.copy{left:80px;top:78px;right:80px}.mark{display:block}.copy .mark{position:absolute;right:0;top:4px;width:104px;height:104px}h1{font-size:132px;margin:0 0 26px}h2{font-size:46px}
footer{position:absolute;top:1392px;left:0;right:0;display:flex;justify-content:space-between;align-items:baseline;font-size:29px}footer b{font-weight:500}footer span{color:#91f2df;font-weight:600}''', 330, (60, 70, 1020, 350))
    (OUT / "logo.svg").write_text(mark(256).replace("<svg ", '<svg xmlns="http://www.w3.org/2000/svg" ', 1) + "\n", encoding="utf-8")
