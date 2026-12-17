# Grandma's Helper

Home-screen widgets for a senior's Android tablet (built for a Redmi Pad Pro, portrait). Native Kotlin, Android only.

| Widget | What it does |
| --- | --- |
| Say a name and call | Listens for a name and calls that person. Only the names of the family cards are accepted. |
| My family | Cards for up to eight contacts from the address book, each with a Call button (normal cellular call) and a WhatsApp button (opens the chat with that person). Resizable from 2 x 1 cells upwards: the cards shrink with the widget, down to a name with two icon buttons. |
| Last messages | The latest WhatsApp messages, read from notifications through a notification listener. Tapping a row opens the chat. |
| Get help | Opens a Google Meet link so a family member can help remotely. |

| Feature | What it does |
| --- | --- |
| Large navigation buttons | An accessibility service draws two large buttons, Back and Home, over the small system navigation bar. It reads no screen content. |
| Home screen (optional) | Grandma's Helper can be the home app of the tablet. It shows the four widgets and three large buttons (phone, WhatsApp, photos) in fixed places, so nothing can be moved, deleted or swiped away. Press and hold the gear at the bottom right for a menu with the settings and "All apps", the list of every installed app (system settings, store, ...). |

The UI ships in English and German.

## Modules

- `app`: the widgets and the settings app (`com.zappingseb.grandmashelper`).
- `wa-simulator`: a test-only messenger simulator (`com.zappingseb.wasimulator`) that stands in for WhatsApp on an emulator. It posts message notifications and opens chats from `https://wa.me/<number>` links.

## Setup on the tablet

1. Install `app-debug.apk` (from the CI run artifacts, or build it yourself).
2. Open "Grandma's Helper" and, in the settings screen:
   - grant the Contacts, Phone and Microphone permissions,
   - enable notification access (needed for the messages widget),
   - pick the family contacts and set the short names (these are the names the voice widget listens for),
   - enter the helper's name and the Google Meet link, or choose a remote-support app for the help button (Google Meet only shows the screen; controlling the tablet needs such an app); with such an app the help button first calls the helper, then opens the app. With an unattended app such as TeamViewer Host, choose "Call the helper only": the button just calls, and the helper connects on their own,
   - either choose Grandma's Helper as home app (section "Home screen"), or add the four widgets to the existing home screen,
   - for the large Back and Home buttons, switch on "Grandma's Helper – large navigation buttons" in the system's accessibility settings (works best with 3-button navigation).

On Xiaomi devices, also allow autostart and disable battery restrictions for the app, otherwise the notification listener and the navigation buttons may be stopped in the background.

## Build

Requires JDK 21 and the Android SDK (platform 37.2).

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

APKs are written to `app/build/outputs/apk/debug/` and `wa-simulator/build/outputs/apk/debug/`. The GitHub Actions workflow runs the same steps on every push and uploads the APKs as the `apks` artifact.

## Testing without WhatsApp

Install both APKs on an emulator, then simulate an incoming message:

```
adb shell pm grant com.zappingseb.wasimulator android.permission.POST_NOTIFICATIONS
adb shell 'am broadcast -n com.zappingseb.wasimulator/.SimReceiver -a com.zappingseb.wasimulator.RECEIVE --es from "Anna" --es phone "+491515550102" --es text "Hello"'
adb shell 'am broadcast -n com.zappingseb.wasimulator/.SimReceiver -a com.zappingseb.wasimulator.CLEAR'
```

The `from` name must match the short name of a family card for the photo and the chat link to be used.

Voice matching can be tested without a microphone in debug builds:

```
adb shell am start -n com.zappingseb.grandmashelper/.voice.VoiceActivity --es debug_spoken "call Anna" --ez debug_no_call true
```
