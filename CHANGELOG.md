# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions before 1.0 may change how things work.

## 0.14.0 - 2026-12-28

The first version prepared for public release, after a security review, a check of every Android call the app makes, and renders at 36 screen sizes.

### Security

- Typing words you did not say into a web page or address bar now needs your tap. Before, a hostile page could have steered the planner into copying private text there.
- Buttons in other languages and scripts, look-alike letters, prices, icon buttons without a readable name, and many more English words now need your tap.
- "OK" or "Continue" needs your tap when the page is about something with consequences.
- An approval is void if the chat, the text or the chosen row changed after you were asked. A tap in the first 0.6 seconds is ignored.
- Permission, VPN and security screens made by Xiaomi, Oppo, OnePlus, vivo, Huawei and Honor are left to you, like Android's own.
- Switches inside Settings rows are recognised as switches. "OK" in Settings needs your tap.
- Space Dive refuses to ask for a PIN or password aloud, recognises more secret fields, and masks more kinds of codes.
- About 40 more banking, payment and password apps stay closed.
- Screenshots, locking the phone and special dial codes happen only if you said so.
- Stored data is excluded from phone-to-phone transfer.

### Changed

- Android 12 is now the oldest supported version. Older versions have no on-device speech recognition, so voice never worked there.
- Setup says at the start if the phone cannot recognise speech, and explains Android's restricted settings.
- Every launcher counts as the home screen, so the app switcher is not read when another launcher is the default.

### Fixed

- Words in the pill were cut off on many phones.
- Long text in the pill showed its beginning and hid its end. Approvals now show all of it.
- Settings pages were too wide on tablets, foldables and in landscape, and could be covered by the keyboard.
- The Back button was too small to press comfortably.
- A volume or ringer change that Android ignored is no longer reported as done.

### Added

- `tools/check_api_levels.py`, `tests/DeviceMatrixTest.java`, and tests with a hostile planner.
- Documentation, issue forms, CI and artwork.

## 0.13.0 - 2026-12-28

- Two apps side by side, "previous app" and "leave split screen".
- A new mark, Orbit, which changes shape while Space Dive works.
- Calmer motion throughout, which respects Android's setting to remove animations.

## 0.12.0 - 2026-12-28

- Starts on what you said while you are still talking. New requests wait in line.
- Mute button in the pill.
- Claude as a second planning account, through an API key.

## 0.11.0 - 2026-12-28

- The improvement file: short lessons from mistakes, kept on the phone.

## 0.10.0 - 2026-12-28

- Renamed from Halo to Space Dive.
- Phone commands that work without an account. The pill opens to show what you say.

## 0.9.0 and earlier

- Developed privately as Halo and HaloLink.
