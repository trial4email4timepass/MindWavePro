# MindWave Pro

A science-led sound, wellness and cognitive-performance app for Android phones, tablets, Android TV and TV boxes (Android 8.0+). Kotlin, Jetpack Compose, AudioTrack and Room. Works fully offline, needs no account, and keeps all data on the device.

## What's inside

- **Frequency Laboratory**: a real-time stereo generator. Binaural beats (separate left/right frequency), isochronic pulses, pure tones (incl. 432/528 Hz), white/pink/brown noise, synthesised rain/ocean/wind/stream, mixer, sweeps, fade in/out, timer, pause/resume, safety volume cap, 36 programmes and saved personal presets.
- **Goal selector**: "What do you want to achieve?" recommends a programme, a duration and a matching activity.
- **Daily plan**: readiness check, sleep log, movement, mindfulness, learning reviews and training in one checklist.
- **Readiness check**: a 60-second reaction-time test plus mood, stress and sleep. Gives a push / normal / recover day; the coach eases difficulty on recover days.
- **Brain training**: 10 domains, 13 exercise versions (target detection, digit span, N-back, Stroop, task switching, symbol matching, word-list recognition, alternative uses, number patterns, breathe and reappraise, synonyms, mental rotation, Corsi blocks). Beginner, intermediate and advanced levels, adaptive difficulty, reaction times and personal bests.
- **Metacognition**: Reasoning and Verbal ask how sure you are and measure confidence calibration.
- **Goal-directed training**: real-life goals steer the Adaptive Brain Coach.
- **Learning engine**: spaced-retrieval flashcards (SM-2), bulk import, and a "Teach it back" voice recorder.
- **Movement snacks**: in-bed, seated and standing routines with voice coaching.
- **Meditation**: 7 guided scripts with offline text-to-speech, breathing patterns, and your own audio files.
- **Sleep & recovery**: sleep timer, bedtime routine, sleep diary, quality and bedtime-consistency stats.
- **Personal experiments**: sound vs silence vs neutral noise, and breathing-first vs not. Conditions alternate automatically, and the result is shown as an effect size with a verdict.
- **Performance analytics**: baseline vs recent scores, graphs, monthly report, weekly assessment checklist, stress map, best time of day, calibration trend, CSV export and share.
- **Science & Safety**: evidence levels and references for every feature.

Practice scores are app metrics, not validated psychological or IQ tests. The app does not diagnose or treat any condition.

## Build

Each push to GitHub builds automatically (see `.github/workflows/build.yml`). The APKs appear under **Releases** and as workflow artifacts.

To build locally with Android Studio or the command line (JDK 17):

```
./gradlew testDebugUnitTest assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Signed release APK

`assembleRelease` is currently signed with the debug key, so it installs directly. Before publishing on Google Play, create your own keystore with Android Studio → Build → Generate Signed Bundle / APK, then point `signingConfigs` in `app/build.gradle.kts` at it.

## Tests

`app/src/test` contains audio DSP tests (binaural left/right frequencies, isochronic pulse rate, the volume ceiling, noise and nature layers) and tests for every training generator, the adaptive difficulty, coach, spaced-repetition, readiness, sleep-statistics, experiment-statistics, metacognition and daily-plan logic.
