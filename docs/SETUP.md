# Setting up a phone

You need a phone with Android 12 or later, on-device speech recognition in English, and one of these accounts:

- **ChatGPT.** You sign in to your own plan in the browser. No API key.
- **Claude.** You paste an API key that you create in the [Claude Console](https://platform.claude.com). Anthropic does not let other apps use a Claude plan sign-in, and bills the key for what you use.

## 1. Install

On your phone, download [SpaceDive.apk](https://github.com/NamaiBest/space-dive/raw/main/download/SpaceDive.apk) and open it. Android asks you to allow installs from your browser or file manager. You can turn that off again afterwards.

To check that the file is genuine, compare its SHA-256 with the one on the [download page](../download/README.md):

```sh
shasum -a 256 SpaceDive.apk
```

Google Play Protect may warn about the app or block it, because it uses accessibility access and does not come from Google Play. You can also [build it yourself](../README.md#build-it-yourself).

## 2. Turn on accessibility access

Open **Space Dive**, tap **Set up**, then **Open settings**. Android's accessibility page opens, with a small guide floating above it that shows what to tap:

| Samsung | Most other phones |
|---|---|
| 1. **Installed apps** | 1. **Space Dive**, under Downloaded apps |
| 2. **Space Dive** | 2. Turn on the switch |
| 3. Turn on the switch | 3. **Allow** |
| 4. **Allow** | |

You only need the main switch. Leave **Space Dive shortcut** off. When it is on, the guide closes and brings you back.

The guide cannot see Android's page, so it repeats the steps instead of following you. Drag it away if it covers a button.

If the switch is greyed out, or Android says the setting is restricted, tap **The switch is greyed out** in Space Dive. Or do it by hand:

1. Open **Settings > Apps > Space Dive**.
2. Tap the three dots at the top, then **Allow restricted settings**.
3. Go back and turn on accessibility access.

The three dots appear only after Android has blocked the setting once.

## 3. Connect an account and allow the microphone

Tap **Set up** again. It shows only what is still missing.

**ChatGPT:** tap **Connect ChatGPT** and sign in in the browser.

**Claude:** tap **Claude**, then **Get a Claude API key**. Create a key in the Claude Console, paste it and tap **Connect Claude**. You do not need a ChatGPT account.

**OpenAI's voice model** is optional and works beside ChatGPT. Under **Voice**, tap **Use OpenAI's voice model** and paste an [OpenAI API key](https://platform.openai.com/api-keys). OpenAI charges that key [$0.0045 a minute](https://developers.openai.com/api/docs/models/gpt-transcribe), separately from a ChatGPT plan. The sound of your requests then goes to OpenAI. [What is sent](../PRIVACY.md#if-you-turn-on-openais-voice-model).

## 4. Try it

Tap the start button and say "Turn on the torch". That works without an account. Then try "Set an alarm for 7 tomorrow morning".

You can also start from the home screen widget (open **Home screen widget** in Space Dive), the Quick Settings tile, or hold the app icon for its shortcut.

## 5. Start with the power button

This is optional. Android gives the long press to one digital assistant, usually Gemini, and only you can change it.

1. In Space Dive, open **Power button** and tap **Choose Space Dive**.
2. Select **Space Dive** in Android's list and confirm.
3. Hold the power button in any app and speak.

If the power menu opens instead, set the long press to the digital assistant. On Samsung phones this is under **Settings > Advanced features > Side button**. On Pixel phones it is under **Settings > System > Gestures > Press and hold power button**.

The phone must be unlocked. "Hey Google" and Gemini's other features stop while another assistant is chosen. To go back, open **Power button** again and choose your old assistant.

## If something goes wrong

| Problem | What to do |
|---|---|
| Accessibility access turns itself off | Force stop removes it, and so do some battery savers. Turn it on again, then set Space Dive's battery use to **Unrestricted**. On Xiaomi, OnePlus, Oppo, Realme and Vivo phones, also allow **Autostart**. See [dontkillmyapp.com](https://dontkillmyapp.com) |
| It mishears names | With ChatGPT, turn on OpenAI's voice model (step 3). Or add your own English, such as English (India), to your phone's languages, and download that language in the speech recognition settings |
| It does not hear you | Check that the pill is not muted. Download the English pack in your phone's speech recognition settings |
| "Not set up" after an update | Open the app and tap **Set up** |
| It stops in a banking app | That is on purpose. See [SECURITY.md](../SECURITY.md) |
| Android 17's Advanced Protection is on | It turns off accessibility access for apps like this one |
