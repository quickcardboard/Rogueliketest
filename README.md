# Letter Launch

A home screen for Android 10+ with nothing on it. Draw the first letters of an app's name on the
wallpaper: matches appear as you draw, most used first, and the top one opens when you stop.
No internet permission; everything stays on the phone.

## Using it

- **Letters** can go side by side or on top of each other, capital or small, in any number of strokes.
- **Lifting your finger** starts a short wait (0.5 s, adjustable) before the top app opens. Starting
  another stroke cancels it.
- **Tap another result** to open that instead, or **tap empty space** to cancel.
- **Hold** for all apps, settings and wallpaper.
- Swipes, your own gestures and single letters can each be assigned an app.

"Most used" counts apps opened from Letter Launch, with older use fading over weeks. With the optional
usage access permission it also counts how often each app was opened over the last few days.

### Keeping another launcher

The same pad is available as a see-through widget. Android widgets only receive taps, so either tap it
to open a full-screen pad, or turn on `PadService`, an accessibility service that keeps an invisible
drawing surface exactly over the widget. Hold the widget to pause this for 8 seconds and move it.

## Build

    ./gradlew testDebugUnitTest assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. When it is sideloaded, Android 13+
blocks the accessibility service until you choose App info > ⋮ > Allow restricted settings.

## How drawings are read

`Recognizer.kt` compares strokes with 416 example letters in `res/raw/letters.bin`. `Search.kt` doesn't
settle on letters first: it scores every way of splitting the strokes into letters against the names of
the installed apps, then weighs that against how often each app is used.

Measured on 20 people's handwriting that the examples don't include, with 70 common app names and no
usage data, the first result fits what was written 88% of the time for one letter, 90% for two and 94%
for three. The scoring weights were chosen using 10 of those people. "Teach it my handwriting" adds
your own examples.

## Credits

Letter examples and test drawings come from
[UJI Pen Characters (Version 2)](https://archive.ics.uci.edu/dataset/177/uji+pen+characters+version+2)
by F. Prat, M. J. Castro, D. Llorens, A. Marzal and J. M. Vilar, UCI Machine Learning Repository,
CC BY 4.0. They were reduced and quantised by `tools/build_templates.py`.
