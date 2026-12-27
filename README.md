# Studio Light for the HIFFIN HF-550

I wanted to change the colour on my studio wall without getting up from my chair. This little Android remote does that with one permission, **Bluetooth advertising**. It sends a message to the light. It doesn’t need your photos, location or an internet connection.

## Try it on your light

You’ll need a HIFFIN HF-550 and an Android 13 or newer phone that supports Bluetooth Low Energy advertising. I tested the controls on my HF-550 with a Galaxy S25 Ultra using v0.3. The source here is v0.4. Other models may use different commands.

1. Build the app from the source below. This repository contains source code only.
2. Turn on Bluetooth and the light. Check the group and channel on the light’s display.
3. Open **Studio Light** and match those settings. Mine were **F** and **100**. Other lights listening on the same group and channel may respond too.
4. Tap **Turn on** and allow Nearby devices when prompted. Choose a colour and watch the light. The phone gets no confirmation back.
5. Drag towards the centre of the wheel for softer colours, or switch off **Colour mode** for warm to cool white. Tap **Off** to send zero brightness and stop live updates.

If nothing happens, check the group, channel, Bluetooth and Nearby devices permission. Tap **Turn on** again after changing the group or channel or leaving the app.

## Build on Windows

Install Python 3.10 or newer, Android Studio with JBR 21, Android SDK Platform 35, Build Tools 35.0.0 and Platform Tools. In Android Studio you can install the SDK components in SDK Manager.

Choose **Code → Download ZIP** on GitHub. Extract it and open PowerShell in the folder containing `build.py`. Review the source before running it.

```powershell
python -I build.py
```

The script runs the colour wheel and Bluetooth message tests, builds and signs `build/StudioLight-0.4.apk`, verifies its signature and lists its permissions. Look for the single entry `android.permission.BLUETOOTH_ADVERTISE`.

If your tools are installed elsewhere, set `LIGHT_JDK` to the JDK directory and `ANDROID_HOME` to the Android SDK directory before running the command. The build keeps your local test signing key and password in a sibling folder called `.studio-light-local`. Keep that folder private.

To try your build on your own test phone, follow the [Android USB debugging instructions](https://developer.android.com/studio/run/device). With the phone connected and authorised, run this from the project folder if Platform Tools is on your PATH.

```powershell
adb install -r .\build\StudioLight-0.4.apk
```

Disconnect the phone and turn USB debugging off when finished.

## Build a remote for a different light

Start with the model number and the manufacturer’s documentation. A light that uses a different wireless system may need a different approach. Changing the name in the app won’t change how it talks to the light.

Here’s one way to ask an AI coding assistant for help.

> I have a [brand and model] light. I want to change its brightness from my phone. Read this project and ask me what you need to know about my light. Explain which parts I can reuse, which commands my light supports and what permissions are needed. Help me test one change at a time.

- [Light.java](Light.java) puts the group, channel, colour and brightness into a message for the HF-550.
- [MainActivity.java](MainActivity.java) handles the buttons and sends that message.
- [ColourWheel.java](ColourWheel.java) draws the colour picker.
- [Check.java](Check.java) tests the wheel and message format without a light.
- [AndroidManifest.xml](AndroidManifest.xml) lists the app’s permission.

Review any changes to permissions before installing a new build. The tests check the message your phone prepares. Only the physical light can show you whether it worked.

## License

[MIT](LICENSE). You’re welcome to use and adapt the code. This is an independent project by The Tech Leverage.
