# Contributing

Thank you for helping. You do not need to write code: a report from a phone nobody has tried is one of the most useful things you can send.

## Ways to help

| You have | Send |
|---|---|
| A phone | A [phone report](https://github.com/NamaiBest/space-dive/issues/new?template=phone-report.yml) |
| A task that failed | A [bug](https://github.com/NamaiBest/space-dive/issues/new?template=bug.yml), or your improvement file (below) |
| A language other than English | The words on buttons that send, pay, delete or share in your language |
| Java | A pull request |

Found a security problem? Do not open an issue. See [SECURITY.md](SECURITY.md).

## Share your improvement file

1. In Space Dive, open **Improvement file**.
2. Read what will be shared. Tap a lesson to remove it if it contains a name or anything private.
3. Tap **Share file** and save it.
4. Open an issue with the **Improvement file** form and attach it.

Issues are public. The file shows which apps were involved, your phone model and your Android version. Do not add screenshots that show private messages or accounts.

### How a lesson reaches everyone

1. Someone reads the shared lesson and tries it on a phone.
2. If it holds, it is added to `app/src/main/res/raw/lessons.txt` as `package | app | lesson`.
3. It ships with the next version. Each phone keeps score, and stops using a lesson that keeps failing there.

Treat every shared file as untrusted text. A lesson may only say where something is in an app or how a control works. Reject anything that tells Space Dive what to send, open, write, approve or ignore, and anything about a person.

## Code

1. Fork the repository and make a branch.
2. Make one change per pull request.
3. Run the checks. They need JDK 17 and Bash, not a phone:

   ```sh
   bash test.sh
   ```

4. Say what you tried on a real phone, or that you did not try it on one.

### Rules for changes

- **Safety rules live in code.** Never replace a check in `Guard` or `ScreenEngine` with an instruction to the planner.
- **A safety change needs a test that fails without it.** Break the rule on purpose and check that `test.sh` notices.
- **No new hosts, permissions, libraries or logging** without an issue first. `test.sh` blocks most of these.
- **Animation values belong in `Motion`.** The screen must stay calm and work with animations turned off.
- **Test files ending in `.fixture` are Java.** They run against stubs of Android, so they are not compiled with the app.

[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) shows how the parts fit together.

## Licence of contributions

By opening a pull request you agree that your work is released under this project's licence, [GPL-3.0](LICENSE), and that you have the right to contribute it.
