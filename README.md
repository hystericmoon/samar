<div align="center">

<img src="docs/readme/icon.svg" width="96" height="96" alt="samar app icon">

# samar

**Blur faces before you share.**<br>
Everything stays on your phone.

<sub><i>samar</i> (Indonesian): faint, indistinct, hard to make out.</sub>

<br>

[**Download for Android**](https://github.com/hystericmoon/samar/releases/latest) &nbsp;·&nbsp; [Website](https://samar.hahostudio.id/) &nbsp;·&nbsp; Android 8.0 or newer &nbsp;·&nbsp; Photos never leave your phone

<br>

<img src="docs/readme/screens.png" alt="samar screens in dark mode: Home, the editor with three faces hidden, Export with before and after, and Settings with ten colour themes; then the editor in light mode">

<br>


https://github.com/user-attachments/assets/f906472c-0703-4918-8402-f40d56a0afd8

<sub>1-minute demo with narration · voice by ElevenLabs</sub>



</div>

<br>

## Why samar

You took a photo with friends, strangers or kids in it, and you want to share it without showing their faces. samar finds the faces, hides them and saves a clean copy, without the photo ever leaving your phone.

| | |
|---|---|
| 🔒 **Fully on-device** | Faces are found with Google's ML Kit model, which is *bundled inside the app*. Photos are never uploaded; the only connection samar makes is to GitHub, to check for its own updates. |
| 🧭 **No tracking** | No accounts, no analytics, no ads, no uploads. |
| 🧹 **Clean copies** | Saved photos have location and camera info (EXIF, GPS) removed by default. |
| 🎨 **Five looks** | Blur, Glass, Smear, Pixel and Solid, with one intensity slider. |
| ✋ **You stay in control** | Auto blurs every face it finds; Manual lets you pick. Resize any blur, keep faces visible, or draw over one the detector missed. |
| 🌗 **Ten colours, light and dark** | Choose them in Settings. Light and dark can follow your phone. |
| 🔄 **Stays up to date** | Checks GitHub once a day for a new version and updates in two taps. You can turn this off. |

<br>

## Five effects

<img src="docs/readme/effects.png" alt="The same portrait hidden with Blur, Glass, Smear, Pixel and Solid">

Every effect except Solid fades softly into the hair and skin around the face, so the result looks natural rather than cut out. Its strength scales with each face's size, so what you see in the preview is what gets saved.

- **Blur**: a soft blur.
- **Glass**: frosted blur with a light white tint.
- **Smear**: a long-exposure "head shake". The head streaks sideways in fine lines and fades into the background.
- **Pixel**: a blocky mosaic.
- **Solid**: a flat, hard-edged cover in charcoal, night, off-white, deep violet or lime. Always fully opaque.

<img src="docs/readme/smear.png" alt="Before and after: a smiling man in a light blue T-shirt, then the same photo with the Smear effect on his face">

> [!NOTE]
> Smear is a stylistic effect. **Solid** or **Pixel** hide identity more reliably.

<br>

## How to use

1. **Choose photo.** Tap *Choose photo* on Home, or *Batch* for up to 20 at once. A *Preset* picks the starting look. samar finds the faces.
2. **Check the faces.** A ✓ means a face will be hidden; tap it to switch to ＋ and keep that face visible. Pinch or double-tap to zoom in.
3. **Pick a look.** Under *Style*, choose an effect and drag *Intensity* (with *Solid*, pick a colour). *Original* shows the photo as it was, and *Marks* hides or shows the boxes.
4. **Add a missed face.** Long-press the photo to blur that spot, or tap *+ Add*, drag the shape, then tap *Add blur*. Tap a face's box to resize its blur, then *Update blur*.
5. **Export.** Tap *Export*, drag the bar to compare, then **Save photo** (to `Pictures/samar`) or **Share**.

Under *Detect*, switch between **Auto** and **Manual**, hide or show all faces, or work through them one by one.

Saved photos appear under *Recent* on Home. Tap one to reopen it, or use *See all → Edit* to remove items. Removing from Recent never deletes the copy in your gallery.

<br>

## Install

samar isn't on Google Play yet. To install it from GitHub:

1. On your Android phone, open the [latest release](https://github.com/hystericmoon/samar/releases/latest) and download **`samar-2.4.apk`**.
2. Open the downloaded file. If Android asks, allow your browser or Files app to *install unknown apps*. You can turn this off again afterwards.
3. Tap **Install**. Google Play Protect may say it doesn't recognise the app, because it isn't from the Play Store. Choose **Install anyway**.

Needs Android 8.0 (Oreo) or newer. On Android 8 and 9, samar asks for storage access the first time you save, since those versions need it to write to *Pictures*.

<details>
<summary><b>Check the download (optional)</b></summary>

<br>

Each release lists the APK's SHA-256 fingerprint. On a computer, run `shasum -a 256 samar-2.4.apk` and compare.

The APK is signed with this certificate (SHA-256):

```
A6:79:71:9D:2B:18:07:2E:C5:63:03:25:7F:E2:A5:3C:A8:3E:E1:6D:3F:3E:68:D3:C4:DF:9E:E5:EB:6E:ED:23
```

</details>

<br>

## Build from source

Kotlin and Jetpack Compose, built with Gradle. minSdk 26, targetSdk 37.

```bash
git clone https://github.com/hystericmoon/samar.git
cd samar
./gradlew :app:assembleDebug
```

Open the folder in Android Studio to run it on a phone or emulator. Test builds install as a separate app, **samar dev**, next to the real one; they keep their own Recent list and don't check for updates. Release builds are signed with a key kept outside this repository; without it, `assembleRelease` produces an unsigned APK.

The Haho colours come from `haho-design-system`, which sends changes here as a pull request; `design/haho-version.json` records the commit they came from. Don't edit the generated files (`HahoColors.kt` and the two `haho_colors.xml`). Merging a colour update changes the next release, not the app people already have.

<details>
<summary><b>Where things are</b></summary>

<br>

| Path | What it does |
|---|---|
| `app/src/main/java/app/samar/editor/` | Loading photos, finding faces (ML Kit), the editor's state |
| `app/src/main/java/app/samar/effects/` | The five effects; Smear runs as an AGSL shader on Android 13+ and on the CPU on older phones |
| `app/src/main/java/app/samar/export/` | Saving and sharing, metadata removal |
| `app/src/main/java/app/samar/ui/` | Screens and components (EffectSwatch, FaceMarks, CompareSlider, IntensitySlider…) |
| `haho/` | The Haho design system: colours, type and shared parts |

</details>

<br>

## Privacy

samar doesn't collect, store or send any data. Photos are read only when you pick them and are processed in memory on your phone. The *Recent* list (small blurred thumbnails and your edits) is stored privately on your phone and is removed when you clear it or uninstall the app.

**Updates.** Once a day, samar asks GitHub's public API for the latest samar release. That request contains nothing about you or your photos; GitHub sees an ordinary request, like opening the releases page. If there's a newer version, a banner appears on Home. The download is checked (it must be samar, newer, and signed with the same key) before Android's installer opens and asks you to confirm. Turn them off in *Settings → Updates → Check automatically*. To check now, tap *Check now* there.

**ML Kit.** ML Kit includes a usage-logging component. samar removes the route it would upload through, so it has nowhere to send anything.

<br>

## Credits

- The grainy light on the website: [Paper Shaders](https://github.com/paper-design/shaders), Apache License 2.0.
- Fonts: Mona Sans, Inter and JetBrains Mono, under the [SIL Open Font License 1.1](haho/src/main/res/raw).
- Face detection: [Google ML Kit](https://developers.google.com/ml-kit/vision/face-detection) (bundled model).
- Every library's licence is listed in the app under *Settings → Open-source notices*.
- The photo in the pictures above was made with AI. The people in it are not real.
- Photos in the demo video are from Unsplash, free to use under the [Unsplash License](https://unsplash.com/license): [four friends](https://unsplash.com/photos/four-men-pose-for-a-photo-outside-LNoV6ykJUPo) by setengah limasore and [portrait](https://unsplash.com/photos/man-wearing-turban-smiling-au84UJ1KmNU) by gede adhiputra.

## Licence

Copyright 2026 Hosni Rachmani. Licensed under the [Apache License 2.0](LICENSE).
