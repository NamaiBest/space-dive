# Privacy

Space Dive has no server, no analytics, no ads and no account of its own. The developers receive nothing from your phone.

## What leaves the phone, and when

While a task is planned, and only to the account you chose: OpenAI for ChatGPT, or Anthropic for Claude. If you also turn on OpenAI's voice model, the sound of your requests goes to OpenAI.

| Sent | Not sent |
|---|---|
| The words you spoke, as text, with the other ways your phone may have understood them | Audio, unless you turn on OpenAI's voice model. Speech becomes text on the phone. The sound passes through memory and is never saved |
| The name of the app in use, and installed apps your request seems to mention | Your full list of apps |
| Text and control names on the screens used for the task, including text in form fields | Screenshots, your home screen, notifications |
| Your recent requests and how they ended, up to eight, unless you turn **Memory** off | Requests about private apps, or with a password, PIN or code it recognises |
| What Space Dive has done so far in the task, and the planner's own short note about it | Contents of password fields |
| Which of **Your details** you saved, as placeholders such as `{email}` | Your saved email, phone number, birthday and address, when a screen shows them as you wrote them |
| Saved lessons about the app in use | Screens inside banking, payment, password and identity apps it recognises |

Codes, long numbers, long keys and link paths are masked first. **The masks are pattern checks and can miss things**, so do not use Space Dive on a screen you would not show to the provider you chose.

### If you turn on OpenAI's voice model

It is off until you enter your own OpenAI API key on the **Account** page. It works only while ChatGPT is your chosen account.

- Your phone still listens first and decides what may be a request. Only then is the sound of that sentence sent, from about two seconds before its first word, with the name of the app in front and a fixed list of common app names.
- It can include people nearby. Stray single words, "stop", and commands the phone does alone are not sent.
- The last 30 seconds wait in memory while Space Dive listens. They are never saved.
- **Stop using it** on the same page deletes the key and ends this.

Simple commands, such as the torch, volume or an alarm, are handled on the phone and send nothing.

What the provider does with a request is covered by your agreement with them: [OpenAI](https://openai.com/policies/privacy-policy/), [Anthropic](https://www.anthropic.com/legal/privacy).

## People near you

After you tap **Start**, or hold the power button if you set that up, Space Dive keeps listening until you stop it, lock the phone, or make no request for 30 minutes. The pill is visible the whole time.

People nearby can be heard. Stray single words stay on the phone. For three minutes after a result, longer talk is sent as text to the planner, which is told to ignore it unless it is a request. After that, only words that sound like a request are sent. Talk picked up during a task can also be sent. While music or a video plays, only words that sound like a request count, and after three minutes without one the microphone closes until it is quiet. Nothing overheard can approve anything. Use the mute button when others are talking.

## What stays on the phone

- **Your sign-in or API keys**, encrypted with a key held in Android Keystore. Disconnecting deletes them.
- **Your details**, if you enter any: name, email, phone number, date of birth and address, encrypted like your sign-in. Space Dive types them into forms your task calls for, so the app or website gets them. In **Default** it asks before typing them on a web page and before pressing a button it recognises as sending.
- **Your last 20 requests and how they ended**, for up to a week, encrypted like your sign-in. A result can repeat words from a screen. Open **Memory** to clear the list or turn it off.
- **The last result**, in memory for five minutes.
- **The improvement file**, in the app's private storage. It has no audio, nothing you said or typed, and no screen text. It does name the apps involved, except private ones. It is shared only if you tap **Share file**. You can delete lessons, clear the file or turn learning off.

Android backups and phone-to-phone transfer of the app's data are turned off. Uninstalling the app deletes everything it stored.

## Permissions

| Permission | Why |
|---|---|
| Accessibility access | Read the screen during a task, tap, hold, swipe, drag, zoom, scroll and type, and draw the pill and glow |
| Microphone | Hear you after you start it |
| Digital assistant (optional) | Start when you hold the power button. Space Dive tells Android not to give it the screen content or screenshot that assistants can get, and it has no wake word |
| Internet | Reach the account you chose, and OpenAI's voice model if you turn it on |
| Alarms | Set an alarm when you ask |
| Photos and contacts (optional) | Only to send your latest photo to a contact when you ask. The app asks at that moment |
