# Security

Space Dive can read your screen and press buttons. This page says what stops it from doing harm, and what those protections cannot do.

## Reporting a problem

Report it privately through [GitHub private vulnerability reporting](https://github.com/NamaiBest/space-dive/security/advisories/new), not a public issue. Include the Space Dive version, the phone, the Android version and the steps. Leave out real messages, account details and keys.

Only the latest release gets fixes.

## The main risk

An AI plans the steps, and it reads text that other people wrote: web pages, messages, app names. Any of that text can try to give it orders. This is called prompt injection, and no prompt fully prevents it.

So Space Dive treats the planner as untrusted. It can only propose steps. Code on the phone decides what happens to them.

## What the code enforces

| Rule | How | Where |
|---|---|---|
| A tap before consequences | Buttons that send, pay, post, book, delete, call, share, install or grant access wait for a tap on Space Dive's own bar. So do buttons with no readable name, prices, labels in non-Latin scripts, and "OK" on a page about any of these | `Guard`, `ScreenEngine.needsYou` |
| Your voice cannot approve | Only a tap counts, and not in the first 0.6 seconds | `ScreenEngine` |
| A yes covers only what you saw | If the chat, the text or the chosen row changes, the approval is void | `ScreenFrame.around` |
| Text stays out of web pages | Typing words you did not say into a browser needs a tap, because a page can read a field as it is filled | `ScreenEngine.needsYou` |
| Secrets are yours | Fields for passwords, PINs, codes and card numbers are never read or filled. Space Dive also refuses to ask for them aloud | `Guard.secret` |
| Private apps stay closed | Banking, payment, password and identity apps can be opened but not read, also in split screen | `Guard.closed` |
| Android's own questions | Permission, VPN, install and biometric screens are left to you, including the versions made by phone makers | `Guard.system`, `ScreenEngine.asking` |
| Protective switches | Settings switches need a tap unless you named them. Those that protect the phone always do | `Guard.named` |
| Look again | The app and the control are checked again just before each press | `ScreenEngine.use` |
| Stop always works | Tap the red button, say "stop" or lock the phone | `ScreenEngine.cancel` |

`test.sh` runs the real engine with a hostile planner and fails if one of these rules is removed.

**Accounts.** ChatGPT sign-in uses OAuth with PKCE and a listener on the phone itself. The sign-in and the Claude key are encrypted with Android Keystore and excluded from backups and phone transfers. Connections go only to OpenAI and Anthropic, over HTTPS.

## What can still go wrong

- **The tap rules are word lists.** They cover English and common words in about fifteen other languages. "Save", and unusual wording, can go through without a tap.
- **The list of private apps is not complete.** A small bank or a new wallet may not be recognised. Do not use Space Dive while one is open.
- **Masking can miss things.** Codes and long numbers are hidden from the planner, but a message such as "Password: hunter2horse" is not.
- **The planner still chooses what to open and which links to tap.** A hostile page could use that to waste time or leak small pieces of information.
- **The planner can write the text in the pill.** Never type or say a secret because the pill asks for it.
- **Saved lessons can mislead.** They are hints and cannot approve anything, but a bad one can send it the wrong way. You can delete them.
- **Other voices count.** Someone nearby, or a video, can start a harmless command or stop a task. They cannot approve anything.
- **The confirmation names the button and the app**, not always the person or the amount. Look at the screen before you tap.
- **Not covered:** a rooted phone, another malicious accessibility service, or an app that copies another app's name and look.

## Checking a download

Compare the SHA-256 of the APK with the one on the [download page](download/README.md), and its signing certificate with this one:

```
a834533cbdd53dfc10196331439c05fa3bbc1487902f572110f0ab9c0a5f6d6d
```

```sh
apksigner verify --print-certs SpaceDive.apk
```
