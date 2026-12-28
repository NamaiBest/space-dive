# How Space Dive is built

Space Dive is plain Java with no libraries and no Gradle. `build.sh` calls the Android tools directly. Everything runs on the phone except the planning request, which goes to the account the person chose.

## One task, start to finish

```
   you speak
       |
       v
      Ear            on-device speech recognition
       |
       v
 Speech + Route      can the phone do this alone? ---- yes ---> Control ---> done
       |
       no
       v
 +-> ScreenFrame     list the text and controls on the screen
 |     |
 |     v
 |   Guard           mask codes and long numbers, skip private apps
 |     |
 |     v
 |  HaloPlanner      ask ChatGPT or Claude for the next steps
 |     |
 |     v
 |   Guard           does this step need the person?  ---- yes ---> wait for a tap
 |     |
 |     v
 |  ScreenEngine     check the screen is still the same, then act
 |     |
 +-----+             look again, until done, stopped or out of tries
```

The planner only ever returns proposals as text. It has no access to Android. `ScreenEngine` and `Guard` decide whether a proposal is carried out.

## Where things are

| Part | Files | Job |
|---|---|---|
| Service | `ChatLinkService` | The accessibility service. Starts and ends listening |
| Hearing | `Mic`, `Ear`, `Speech` | `Mic` records without a break and passes the sound to Android's on-device recogniser. `Ear` turns it into sentences, with the recogniser's other guesses. Decides what can start before the sentence ends |
| Simple requests | `Route`, `Control`, `PhoneRequest`, `PhoneAction`, `PhoneExecutor` | Torch, volume, alarms and settings pages, without an account |
| Apps | `PhoneCatalog`, `SplitActivity` | Finds installed apps by how people say their names. Puts two side by side |
| Tasks | `ScreenEngine`, `ScreenFrame`, `RideScreen`, `RideGoal` | The look, plan, check, act loop and the list of controls |
| Gestures | `Gesture`, `Touch` | Real touches, for what a control does not offer by itself. `Touch` works out where the fingers go, `Gesture` checks that the way is clear and makes them |
| Safety | `Guard` | What needs a tap, what is masked and what stays closed |
| Planning | `Planner`, `HaloPlanner`, `Claude`, `PlanAuth`, `PlanAuthProtocol` | The instructions, both accounts, sign-in and encrypted storage |
| Forms | `Form`, `Details` | Your details, encrypted. The planner writes `{email}` and the phone fills it in |
| Memory | `Recall`, `Memory` | The last 20 requests and how they ended. The newest eight go with each new task |
| Learning | `Lessons`, `LessonBook`, `LessonProvider`, `LessonsActivity` | Writes, scores, drops and shares one-line lessons |
| On screen | `HaloOverlay`, `PillShape`, `Mark`, `MarkShape`, `Motion` | The light for each state, the outline around a field, the pill, the logo and every animation curve |
| Better words | `Voice`, `Clip` | Optional. Sends the sound of one request to OpenAI's voice model with the person's own key, and falls back to the phone's words |
| Start sound | `Boom`, `Tone` | Computes the sound and plays it once |
| Pages | `MainActivity`, `SkydiveActivity`, `ScreenSettings`, `PhotoActivity`, `Page` | Home, setup, account and photo pages |
| Look | `Glass`, `Icon`, `Sheet`, `Models` | The scene, frosted panes, buttons, icons, bottom sheets and model names |
| Setup guide | `Guide`, `GuideActivity` | A drawn guide in a picture-in-picture window over Android's settings. It needs no permission and cannot see the page |
| Widget | `SpaceWidget` | Opens the same start page as the button in the app |
| Power button | `Assist`, `AssistSession`, `AssistSpeech` | Lets Android offer Space Dive as the digital assistant. It only starts listening, and is given no screen content |

Some names are older than the product. The app was called Halo until version 0.9.0. Its app ID is still `in.namai.halolink`, because changing it would stop updates from installing over older versions.

## Design choices

- **Labels, not pictures.** The app reads Android's accessibility information. This is faster and more private than sending screenshots, but it cannot use apps that draw their own unlabelled screens.
- **Rules in code, not in the prompt.** The prompt asks the planner to behave. `Guard` and `ScreenEngine` do not rely on it.
- **Look again before every press.** The app in front and the control are checked again just before acting, because screens change while the planner thinks.
- **Presses before touches.** A press or long press is sent to the control itself where the app allows it. Only what is left is a real touch on the screen, because a touch lands on whatever is there.
- **Tests without a phone.** Android is replaced by small stubs, so the real service and engine run against a simulated phone on any computer.
- **One recording.** A speech recogniser that opens the microphone itself stops at every pause and beeps when it starts again. Here the recording belongs to the app, and recognisers can come and go behind it.
- **No libraries.** There is less to audit, and the APK is about 400 KB.

## Checking a running phone

```sh
adb shell dumpsys activity service in.namai.halolink/.ChatLinkService
```

This prints states and counters. It never prints what was said or shown.
