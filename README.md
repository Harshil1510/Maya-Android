# Maya - voice assistant for your Android phone

## Build
1. Install Android Studio. File > Open > select this `Maya` folder. Wait for Gradle sync.
2. Connect your phone (USB debugging ON) and press Run. Or Build > Build APK(s) and install it.

## First-time setup (open the Maya app, press buttons 1 to 5 in order)
1. Allow permissions (mic, contacts, phone, call log, notifications)
2. Notification access: turn Maya ON
3. Accessibility: Installed apps > Maya > ON
4. Display over other apps: allow
5. Battery: set Maya to Unrestricted (Xiaomi/Oppo/Vivo/Realme: also enable Autostart)
Then press START MAYA. After every phone restart, open the app and press START again.

## Commands (English or Hinglish)
- Hey Maya, pick up the call
- Hey Maya, pick up the call and put on speaker
- Hey Maya, whose call is coming? (reads the caller name)
- Hey Maya, cut the call
- Hey Maya, speaker on / speaker off
- Hey Maya, call Rahul / call Rahul and Amit and Mom (one after another)
- Hey Maya, message to Rahul in WhatsApp that I will be late
  (or just "message to Rahul" and she asks what to send; she reads it back and waits for "yes")
- Hey Maya, video call Rahul
- Hey Maya, whose notification came? / read all notifications
- Hey Maya, cancel (stops the remaining calls in a multi-call)

Names are matched against your phone contacts, so say the name as saved.
Edit Config.kt for country code and to turn the "confirm before sending" step off.
