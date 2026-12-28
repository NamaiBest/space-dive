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

Open **Space Dive**, tap **Set up**, then turn on **Space Dive** in the list Android shows. On Samsung phones it is under **Installed apps**.

If Android says the setting is restricted:

1. Open **Settings > Apps > Space Dive**.
2. Tap the three dots at the top, then **Allow restricted settings**.
3. Go back and turn on accessibility access.

The three dots appear only after Android has blocked the setting once.

## 3. Connect an account and allow the microphone

Tap **Set up** again. It shows only what is still missing.

## 4. Try it

Tap **Start** and say "Turn on the torch". That works without an account. Then try "Set an alarm for 7 tomorrow morning".

You can also start from the Quick Settings tile, or hold the app icon for its shortcut.

## If something goes wrong

| Problem | What to do |
|---|---|
| Accessibility access turns itself off | Force stop removes it, and so do some battery savers. Turn it on again, then set Space Dive's battery use to **Unrestricted**. On Xiaomi, OnePlus, Oppo, Realme and Vivo phones, also allow **Autostart**. See [dontkillmyapp.com](https://dontkillmyapp.com) |
| It does not hear you | Check that the pill is not muted. Download the English pack in your phone's speech recognition settings |
| "Not set up" after an update | Open the app and tap **Set up** |
| It stops in a banking app | That is on purpose. See [SECURITY.md](../SECURITY.md) |
| Android 17's Advanced Protection is on | It turns off accessibility access for apps like this one |
