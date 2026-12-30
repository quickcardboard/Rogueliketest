# Letter Launch

An Android app (Android 10+) with a see-through home screen widget. Draw a letter, swipe or your own
gesture to open an app. No internet permission; everything stays on the phone.

## How it works

Android widgets only receive taps, never finger movement, so there are two modes:

- **Tap, then draw** (default): tapping the widget opens a see-through full-screen pad.
- **Draw straight on the home screen** (optional): `PadService`, an accessibility service, finds the
  widget on the home screen and keeps an invisible touch surface exactly over it. Hold the widget to
  pause this for 8 seconds, so it can be moved or resized. Home screen pages can't be swiped from
  on top of the widget.

Letters with no app show every app starting with that letter. If two letters are too close to call
and would open different apps, you're asked which one you meant.

## Build

    ./gradlew testDebugUnitTest assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. When it is sideloaded, Android 13+
blocks the accessibility service until you choose App info > ⋮ > Allow restricted settings.

## Letter recognition

`Recognizer.kt` compares a drawing with 416 examples in `res/raw/letters.bin`. On 1,040 letters by 20
people it wasn't built from, the first guess is right 87% of the time and the top three contain the
right letter 95% of the time. That set mixes capitals, small letters and ornate cursive. "Teach it my
handwriting" adds your own examples.

## Credits

Letter examples and test drawings come from
[UJI Pen Characters (Version 2)](https://archive.ics.uci.edu/dataset/177/uji+pen+characters+version+2)
by F. Prat, M. J. Castro, D. Llorens, A. Marzal and J. M. Vilar, UCI Machine Learning Repository,
CC BY 4.0. They were reduced and quantised by `tools/build_templates.py`.
