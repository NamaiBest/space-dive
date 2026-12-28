# Phones and Android versions

**In short:** Space Dive has run on one real phone, a Galaxy S23 with Android 17. Tasks ran there on versions 0.8 to 0.12 with test speech, not a real voice. Recorded speech was fed to the listening code of version 0.16.0 there, which 0.19.0 keeps, but no whole task has run on either yet. Everything else below comes from drawing the app at other screen sizes, reading the code against Android's own API list, and simulation. Those find many problems, but they do not prove that a phone works.

Have a phone that is not here? Please send a [phone report](https://github.com/NamaiBest/space-dive/issues/new?template=phone-report.yml).

## Android versions

| Android | Status | Notes |
|---|---|---|
| 11 and older | Not supported | No on-device speech recognition |
| 12 | Code checked | Split screen may not open. It says so if it does not |
| 12L, 13 | Code checked | On 13 and later, a downloaded app needs [Allow restricted settings](SETUP.md#2-turn-on-accessibility-access) |
| 14 | Code checked | Some apps can hide parts of their screens from accessibility services |
| 15, 16 | Code checked | |
| 17 | Runs on a Galaxy S23 | Advanced Protection turns off accessibility access for apps like this one |

"Code checked" means that `tools/check_api_levels.py` found no unprotected call to anything newer. Nobody has run it on that version yet.

Google has started to require that app developers register with it, also for apps from outside Google Play. In countries where this applies, Android may refuse to install Space Dive.

## Phone makers

| Maker | Status | Watch for |
|---|---|---|
| Samsung | Runs on a Galaxy S23. Other models untested | Accessibility is under **Installed apps** |
| Google Pixel | Untested | |
| Motorola, Nothing, Sony | Untested | |
| Xiaomi, Redmi, POCO | Untested. Permission screen simulated | Allow **Autostart** and unrestricted battery use. Opening apps from the background may be blocked |
| OnePlus, Oppo, Realme | Untested. Permission screen simulated | Allow auto-launch and unrestricted battery use |
| vivo, iQOO | Untested. Permission screen simulated | Allow autostart |
| Honor, Huawei | Untested. Permission screen simulated | Phones without Google services may have no on-device speech recognition |

"Simulated" means a pretend screen with that maker's app name was shown to the real engine, which left it to the person and sent nothing.

## Screen sizes

Every page and pill state was drawn by the app's own view code at these sizes, off screen, on Android 17. This covered portrait and landscape, three text sizes, two display sizes, and the camera in the centre, in the corner and absent.

Result from 28,584 drawings of version 0.14.0, and 6,480 of the redesigned pages in version 0.15.0 and 1,296 of the home page in version 0.17.0. The size and place of the pill did not change:

| Checked | Result |
|---|---|
| Approval text hidden or cut, including 300-character messages in English, Hindi and Japanese | None |
| Built-in words in the pill cut off | None |
| Pill off the screen, over the camera or across a corner | None |
| Pages too wide, or that cannot be scrolled to the end | None |

Known small flaws: very long app names are shortened in the pill, and can come close to the words beside them. With very large text, some setup steps need scrolling to reach **Not now**. The mute and stop buttons are 40 and 43 dp wide, slightly under the recommended 48.

| Rendered at the size of | |
|---|---|
| **Samsung** | Galaxy S23, S24, S25, S25 Ultra, S26 class, A15, A16, A55, Z Flip6 and Flip7 (inner), Z Fold5, Fold6 and Fold7 (cover and inner), Tab A9 |
| **Google** | Pixel 7a, 8, 9, 9 Pro XL, 10 Pro, Pixel Fold (inner) |
| **Others** | OnePlus 12 and 13, Xiaomi 14 and 15, Redmi Note 13, Oppo Reno 12, vivo V30, Motorola Edge 50 and Moto G, Nothing Phone (2), Xperia 1 V |
| **General** | A small 360 x 640 dp phone and an 8 inch tablet |

Corner radius, camera position and status bar height are assumed for every phone except the S23. `tests/DeviceMatrixTest.java` checks the pill's position at all 36 sizes on every change.

Not covered: other makers' fonts and Android skins, real touch, the cover screens of Flip phones, and mirrored right-to-left layouts.

## What to try on a new phone

1. Turn on accessibility access. Check that it is still on after a restart and after a day.
2. Follow the floating setup guide. Do its steps match your phone?
3. Look at the pill and the glow. Do they fit the camera and the corners?
4. "Turn on the torch".
5. "Set an alarm for 7 tomorrow morning".
6. "Open Clock and Calculator side by side".
7. Ask for something that needs location in an app that does not have it yet. Space Dive should leave Android's question to you.
