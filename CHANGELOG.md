# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions before 1.0 were for testing.

## 1.0.0 - 2026-12-29

The first full version.

### Added

- **Gestures.** Space Dive can now long press, double tap, swipe in any direction, drag one thing onto another, set a slider, scroll sideways and pinch to zoom. They follow the same rules as a tap. A swipe across a row, a drag or a double tap also waits for your OK unless you asked for that movement, because it can archive, delete or like something without saying so. If Android does not complete a gesture, it is reported as failed.
- Checks that ask whether you are a person, such as "I'm not a robot" or a puzzle slider, are handed to you.
- **OpenAI's voice model**, on the **Account** page beside ChatGPT. It is off until you add your own OpenAI API key, because a ChatGPT plan does not include it for other apps. Your phone still listens first. Only the sound of a request is sent, and if the answer takes more than 4 seconds the phone's own words are used.

### Changed

- The accessibility service now declares that it can perform gestures. Android's page for it says so too.
- Space Dive now uses all the ways your phone understood a sentence, not only the first. If the first names no app but another does, that one counts, so "svigdi" becomes Swiggy. ChatGPT or Claude sees the other guesses too. This needs no key.

### Fixed

- The fields in **Your details** have their names above them, so you can still see which is which once they are filled in. The field you are typing in has a brighter edge.

## 0.19.0 - 2026-12-29

### Changed

- The start button keeps still.
- One start sound, **Swell**. **Start sound** now only turns it on or off. **Drop** and picking your own file are gone.

### Fixed

- Space Dive listens in the English of your SIM's country if your phone lists it, such as Indian English. Before, it always took the phone's first language, which is often US English, and misheard Indian names. If Android does not have that speech model yet, Space Dive asks Android to download it and uses US English until it arrives.
- The planner is told that a word that makes no sense may be a misheard name.

## 0.18.0 - 2026-12-28

### Added

- **Permission mode**, above **Ways to start**. **Default** asks before Space Dive sends, installs or deletes. **Dangerously bypass all permissions** finishes the task without asking and decides small things itself. It replaces **Ask before acting** and keeps what you had chosen there. It still stops for passwords, PINs, codes and card numbers, and before it spends money, closes an account, wipes the phone or lowers its security. Android's own prompts still need you.
- **Your details**: name, email, phone number, date of birth and address, for filling in forms. They are encrypted on the phone. The planner gets only placeholders such as `{email}`, and the phone puts the real value in.

### Changed

- In bypass mode, Space Dive no longer waits on Google's sharing prompts, or on every button it cannot read. Such a button still waits if the page is about money or closing an account.

## 0.17.1 - 2026-12-28

### Changed

- **Swell** is now the start sound unless you choose another. It is about 30% faster at the same pitch.
- The light that spreads when Space Dive starts is faster too, and ends with the sound.

## 0.17.0 - 2026-12-28

### Added

- **Ask before acting** in the app's settings. It is on. Turn it off and Space Dive installs apps, sends, posts, calls, shares and deletes without waiting for your tap. It still asks before it spends money, closes an account or changes the phone's security, and on Google's sign-in and payment sheets. Passwords and Android's own questions stay with you.

### Changed

- The light around the screen is the original one again: one band of color that takes nine seconds to go round. The two fast lights, the pulsing and the quick jumps with your voice are gone. It is softer when ready, full while working and amber when it needs you.
- New background for every page: stars stream past from behind the start button. The planets are gone. It stands still if animations are turned off.
- The start button is a disc of dark glass with a moving voice line.
- New start sounds: **Drop**, one short, deep pulse, and **Swell**, which rises softly. You can also pick an audio file of your own under **Start sound**.

### Fixed

- Each extra redraw of the pill, the edge light or the start button started another endless loop, up to the full speed of the screen. They now share one slow clock, which saves battery.

## 0.16.0 - 2026-12-28

### Added

- Home screen widget: one tap, then speak. Add it from **Home screen widget** in the app.
- Space Dive remembers your last 20 requests for up to a week, so "do that again" and "send it to her instead" work. The list is encrypted on the phone. You can clear it or turn it off under **Memory**.
- In a long task the planner keeps a short note of what is done and what is left, and gets it back with every step.
- When it needs you, Space Dive outlines and underlines the field or button on the screen, with a few words beside it.
- A deep start sound, made by the app. It plays once, when you start, and can be turned off.

### Changed

- Listening is one unbroken recording. The speech recogniser no longer opens and closes the microphone at every pause, so its start and stop sounds are gone and nothing said in between is lost. This needs Android 13; Android 12 works as before.
- Space Dive stays ready for at least three minutes after each request. A short microphone fault is retried by itself instead of asking for a tap.
- Ready, working and waiting for you each have their own light: slow breathing, two lights running around the screen, and amber.
- The start button is a small planet with the logo's orbit. The mute button shows your voice, and a crossed-out microphone when muted.
- The sky behind the pages moves: drifting stars, a breathing sun and a meteor now and then. It keeps still if animations are turned off.
- The app icon has a darker background.

## 0.15.0 - 2026-12-28

### Added

- A small guide floats over Android's settings during setup and shows what to tap. It needs no extra permission.
- Space Dive can be your phone's digital assistant, so holding the power button starts it. You choose this in Android's settings.
- Light runs around the screen when Space Dive starts, from the power button or the camera. While it listens, the light moves with your voice.

### Changed

- New look for every page: frosted glass over a planet at sunrise, new icons, and a checklist for setup.
- The model list shows proper names and descriptions, marks your choice and keeps older models apart.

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
