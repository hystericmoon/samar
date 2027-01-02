# samar: design brief

The source of truth for how samar should look and behave.

## The app

**samar** is an Android app (Kotlin, Jetpack Compose) that blurs faces in a photo, fully on-device. No server, no uploads, no analytics.

- Headline: "Hide faces before you share."
- Trust line: "Everything stays on this phone."
- Name: "samar" is Indonesian for faint, indistinct, hard to make out. Always lowercase.
- Face detection: ML Kit Face Detection in accurate mode, with the model bundled in the app (no download from Google Play services). The smallest face it looks for is 5% of the photo's width.
- App ID: `app.samar`. Runs on Android 8.0 and newer (minSdk 26). Compiled against and targeting Android SDK 37.
- Test builds are a separate app, "samar dev" (`app.samar.dev`), next to the real one.
- Internet is used only to check GitHub for samar updates and download them. Photos never leave the phone. ML Kit's logging backend is removed so it can't upload.
- Ways in: "Choose photo", "Batch" (up to 20 photos), and sharing one or more images to samar from another app.

## Effects

Five effects, plus one intensity slider (0 to 100%, default 70%) that controls strength.

| Effect (label) | What it looks like |
|---|---|
| Gaussian ("Blur") | Soft blur |
| Glass ("Glass") | Frosted blur with a light white tint (no outline) |
| Smear ("Smear") | A long-exposure "head shake": the head streaks sideways in fine speed lines, with two faint ghost positions, and the streak tails run a little past the head into the background (see docs/readme/smear.png) |
| Pixelate ("Pixel") | Blocky mosaic |
| Solid ("Solid") | Flat fill |

Notes:

- Smear: an AGSL shader on Android 13+ and a CPU version with the same recipe on older phones.
- Smear is a stylistic effect and hides identity less reliably than Solid or Pixelate. In the editor, choosing it shows the note "Smear is stylistic. Solid or Pixel hide identity more reliably."
- Each detected face gets a slightly padded ellipse (about 20% larger than the detected box) so hairline and ears are covered.
- Soft edges: Gaussian, Glass and Pixelate fade out over about 15% of the face's size just outside the area, so they blend into hair and skin. Inside the area they stay fully opaque.
- Smear has its own edge: streaks carry only the head's colours (the background is never dragged in), cover the hair a little above the face box, and fade out softly. The face is fully covered except across the outer padding rim, where it eases off so no oval outline shows. Streak length 50 to 140% and tails 30 to 55% of the face width, from 0 to 100% intensity; slightly darker than the original.
- Rotate the image by its EXIF orientation before detection, or boxes will be misaligned on portrait photos.
- Use a downscaled copy for the live preview (1600px long edge). Run the full-resolution pass only on export.
- Strength scales with each face's size, so the saved photo looks the same as the preview.
- Solid is always a full, opaque cover with a hard edge (no soft fade). When Solid is selected, the intensity slider is replaced by a "Fill colour" row marked "Always full". The chosen one gets a ring. The colour is saved with the photo in Recent and can be undone.

Solid colours are part of the saved photo, so they are samar's own and do not follow the theme:

| Name | Value |
|---|---|
| Charcoal (default) | #22252B |
| Night | #170C3B |
| Off-white | #F6F6F8 |
| Deep violet | #4A3591 |
| Lime | #D1FF3C |

### Presets

| Chip on Home | Effect |
|---|---|
| Default · Blur (chosen at start) | Blur, 70% |
| Story · Smear | Smear, 75% |
| Public · Solid | Solid, Night |

The chosen preset sets the effect for the next photo, batch or shared image. A photo reopened from Recent keeps its own saved edits.

## Screens

### 1. Home

- Top bar: the mark plus the wordmark "samar" on the left, Settings on the right. No light/dark button here: two round buttons side by side look like eyes, and the choice has one place, Settings.
- Headline "Hide faces before you share." and the trust line below it, left-aligned.
- The update banner, only when there is a newer version (see Updates).
- A dark card with a top-right corner light (the only gradient): "Offline model ready", a "Share to blur" label, a cut-paper drawing of a face under three bars with a check badge, then "Faces, ready offline" and "Pick a photo or share straight from WhatsApp." It is a still picture.
- "Presets" (with "One tap"): a scrolling row of the three chips.
- "Recent": heading, "See all", and the latest three saves side by side. Each shows its thumbnail, the number of faces hidden and the effect. Tapping one reopens it in the editor.
  - Empty state: an outlined box that says "Photos you save will show up here." "See all" is hidden while the list is empty.
- Docked at the bottom: "Choose photo" (main) and "Batch".

### 2. Editor

- Top bar: Back, a title with a second line under it, "Undo", and an "Original" button.
  - Title: "Finding faces…", "No faces found" or "2 hidden". Second line: file name and zoom, for example "1.0×".
  - "Original" shows the photo without the effect (tap to toggle, not press-and-hold). The face marks hide while it is on.
- Face marks: corner brackets around each face or area, and a toggle on its top-right corner. Hidden: lime brackets, solid line, check. Visible: off-white brackets, dashed line, plus. Tap the toggle to switch.
- Zoom: pinch or double-tap (up to 3x; double-tap goes to 2.5x), and drag to pan while zoomed. Marks follow the zoom, but toggles stay full size. Zoom is kept while editing and resets for a new photo.
- Tapping inside a face's box opens it in the placement screen ("Adjust blur area") to make that blur bigger or smaller, move it, or switch Ellipse/Rectangle. TalkBack: the toggle has an "Adjust blur area" action.
- Long-pressing an empty spot on the photo adds a blur area there (can be undone).
- Bottom sheet:
  - Row: a "Style" / "Detect (3)" switch, "+ Add" (opens Add missed face) and "Marks" (shows or hides all marks, to check the clean result).
  - Style: five effect tiles with labels, then the intensity slider with a percentage, or the Fill colour row for Solid, then the Smear note for Smear. The tiles for Blur, Glass, Smear and Pixel show the real effect on a crop of the first face (or the middle of the photo). The Solid tile is a drawing. The chosen tile has a ring.
  - Detect: an Auto / Manual switch (remembered), "Hide all" or "Show all", and a list with each face's crop, "Face 1" or "Area 2", "Hidden" or "Visible", a toggle and "Adjust". With no faces: "No faces found. Long-press the photo or tap + Add to blur any area."
  - "Export" button, off until face finding is done.
- Auto: every face found is blurred. Manual: faces are found but none blurred. Switching sets all detected faces at once (can be undone); added areas are not changed.
- If the photo can't be opened: "Couldn't open this photo." For a Recent photo: "The original photo isn't available anymore. It may have been deleted or moved."

#### Batch

- The picker takes up to 20 photos; with one photo it opens the normal editor. Sharing several images to samar opens the first 20 as a batch.
- The title is "Batch · 5 photos", the second line says how many faces are blurred on the current photo, and a strip of thumbnails switches between photos. Each has a dot: lime, or butter when nothing on it is blurred.
- "Apply to all" at the end of the strip copies the effect, strength and fill colour to the other photos. Faces stay as they are on each photo.
- The button says "Export 5 photos". A photo that was never opened gets its faces found when you save or share, and follows Auto / Manual and the current effect, strength and fill colour.

### 3. Add missed face

- Also used to adjust an existing blur. Title "Add blur area" or "Adjust blur area", "Drag shape · pull handles" under it, Close, and "Reset" (back to the start position).
- The photo with an ellipse (or rectangle) the user places over a face the detector missed. The photo outside the shape is dimmed.
- Four resize handles. The visible handle is small, but its touch area reaches 24dp around it.
- A line under the photo: the area's size in pixels and the zoom.
- Bottom sheet: "Shape" ("Covers hair & ears"), Ellipse / Rectangle, Cancel, and "Add blur" or "Update blur". A new area uses the current effect and intensity. Updating also turns its blur on.
- A new shape starts where the user was looking in the editor, at the same zoom, and shows the current effect live inside it. While adjusting, the photo behind the shape is shown without that face's old blur.
- Gestures depend on where the first finger lands:
  - On the shape: drag moves it and pinch resizes it.
  - On a handle: stretches that one side. A handle wins only when the finger is closer to it than to the shape's centre.
  - Anywhere else: pans and zooms the photo.
- TalkBack: the shape is one element ("Blur area, ellipse") with actions Move up, Move down, Move left, Move right, Make larger, Make smaller.
- Added areas count in "9 hidden" and can be undone.

### 4. Export

- Top bar: Back (to the editor), "Export" with the file name (or "5 photos queued"), and "Done". Done goes to Home.
  - If the current edits were never saved or shared, Done first asks: "Leave without saving? Your edits to this photo will be lost." (Keep editing / Leave).
- Result preview with a Before / After bar to drag (or tap). "Drag bar to compare", and "Original res" or "2048 px max". No zoom here.
  - TalkBack: one adjustable control, "Before and after comparison", with "50% before, 50% after". Arrow keys move it 5% at a time.
- Warnings, only when needed: "Location and camera info are kept. Turn stripping on before posting publicly." or, for a single photo, "1 face is still visible. Go back if you want to hide everyone." A batch says "2 photos have visible faces. You can hide them before you save." It counts only photos whose faces are already known.
- One card: a summary ("2 hidden · Blur 70%", "Solid full", "No exif" or "Exif kept") and two switches:
  - "Remove location & camera info" (on by default). Strips GPS and EXIF from the saved copy.
  - "Keep original resolution" (on by default).
  - The switches stay as set while the app is open.
- Buttons: "Share" (outlined) and "Save photo" (main). After saving it says "Saved", and a toast "Saved to Pictures/samar" offers "Done".
- A batch has "Share all 5" and "Save all 5". With large text they sit under each other.
  - First samar checks every photo for visible faces. The pressed button says "Checking 2/5" and both buttons are off.
  - If any face is visible, a dialog asks: "3 photos have visible faces", "7 faces are not hidden. Hide them all, or go on and leave them visible." The buttons are "Hide all faces" and "Save anyway" (or "Share anyway"). Tapping outside or Back cancels. samar asks again every time.
  - "Hide all faces" hides every face and added area in every photo, then saves or shares.
  - Then it says "Saving 2/5" or "Preparing 2/5". Share sends every photo, each with its own edits and the Export switches.
  - Closing Export or changing photo cancels the check, the question and a share that is being prepared. A save that has started goes on.
- A failure shows "Couldn't export this photo. Try again." A batch stops at the first failure and says "Saved 2 of 5. Then one photo could not be exported.", "No photos were saved. One photo could not be exported." or "Nothing was shared. One photo could not be exported."
- Saved photos go to Pictures/samar as JPEG (quality 92), named samar_ plus the date, the time to the millisecond and a number, so no two names are the same. Android 8 and 9 ask for storage permission the first time. Newer versions need none.
- Share passes a private temporary copy to the share sheet. Nothing goes over the network. Old temporary copies (over an hour) are removed at the next export.
- "Keep original resolution" on: up to 8192px long edge. Off: 2048px. If memory runs out, half of that.
- Android's JPEG encoder writes no metadata, so stripping is automatic. With the switch off, date, camera and location tags are copied back when the original gives them (the photo picker usually hides location from apps).

### Quick share (one image shared to samar)

- A bottom sheet opens over a dimmed background. Tapping outside or Back closes it.
- Header: the mark, then "Finding faces…", "2 hidden · Ready", "No faces found" ("Tap Edit to hide something yourself.") or "Couldn't check this photo" ("Close this and share it again."). The title is announced when it changes. "Original" and "Edit" sit beside it.
- Every face found is hidden, even when the setting is Manual.
- Preview of the whole photo, never cropped, with face marks. Pinch or double-tap zooms. "Edit" opens the full editor with the same edits and zoom.
- TalkBack on the photo: "Your photo, 2 faces hidden" or "Your photo, nothing hidden".
- Effect chips: Blur, Smear, Pixel, Solid (no Glass).
- "GPS & EXIF stripped" and "No gallery copy". Location and camera info are always removed here, whatever the Export switch says.
- The button says "Send blurred photo", "Send without hiding" (no faces) or "Preparing…", and is off until the photo has been checked. Sending opens the share sheet and closes samar's sheet.

### Recent screen

- "See all" opens it: "Recent", "3 saved locally", and "Edit".
- A 2-column grid. Each card has the thumbnail, "2 hidden", the effect and the date saved. When more than one effect is in the list, chips filter by effect.
- In edit mode each photo gets a × button ("Remove from Recent"), with "Removing photos here keeps the saved copies in your gallery." and "Clear all" at the bottom. Clear all asks first: "Clear Recent?"
- Empty: "No saved photos yet", "Photos you save stay listed here so you can adjust them later." and "Back to Home".

### Settings

- Title "Settings" with the version under it.
- Appearance: System, Light, Night.
- Default selection: Auto, Manual (the same choice as in the editor).
- Updates (see Updates).
- Privacy: Photos "Stay on device", Face model "Bundled offline", Analytics "None", Location "Stripped on save".
- Open-source notices: fonts and libraries; tap one to read its licence. The library list is filled in release builds.
- "Made by Haho Studio".

## Recent photos

When the user saves a photo, samar keeps a small local list for the Recent strip and screen. It is stored only on the device. Sharing alone adds nothing.

- Up to 30 entries, newest first. Each stores a 480px thumbnail of the blurred preview and the edits: blur areas relative to photo size, which are hidden, effect, intensity and fill colour. Saving the same photo again replaces its entry. A batch save adds every photo.
- Reopening opens the original photo with the edits restored, without re-detecting. samar keeps read access to originals that are in Recent and gives it back when they're removed. If the original is gone, the editor says so.
- Removing from Recent never deletes the saved copy in the gallery, and the screen says so.
- An entry saved with the old Shapes effect reopens as Solid.

## Theme (light and dark)

- Follow the system setting by default.
- Settings, under Appearance, overrides it (System, Light, Night), and the choice is remembered.
- Photos are never recoloured by the theme.

## Colour

- samar uses the Haho design system (haho-design-system), in its Studio colours. The values are generated into `HahoColors.kt` and the two `haho_colors.xml`, and come here by pull request; `design/haho-version.json` records the commit. Do not edit those files or copy their values elsewhere. Screens use the roles in `Color.kt` (ground, surface, ink, line, action and so on).
- Marks over photos are the same in light and dark: lime or off-white on a night edge.
- samar's own colours: the Solid fill colours (see Effects), and the thumbnail placeholder while it loads (#C9D6D3).

## Type

- **Mona Sans**: headings, wordmark, buttons.
- **Inter**: interface and body text.
- **JetBrains Mono**: numbers, file names and other data.
- All three are variable fonts bundled in the app, so they work offline. Each is under the SIL Open Font License, which ships with the app and can be read in Settings.

Sizes used (sp): hero headline 34, dialog titles 22, wordmark 21, card titles 18, screen and section titles 17, buttons 15.5 and 13.5, body 15 and 14, captions and data 12 and 12.5. Nothing is smaller than 12.

## Shape

- Corners: 10, 16 (inner boxes), 24 (cards and main buttons), 32 (dialogs and the top of bottom sheets), and fully round for chips and switches.
- Main buttons are flat and 52dp high. No glass.
- Switches: a circle knob that rolls with a small spring.
- Effect tiles: 52dp rounded squares.

## Logo

The mark is called **Smear**: a solid circle whose top half streaks right and bottom half streaks left, like the Smear effect, leaving an s. It looks the same turned upside down. It is a vector drawable and an adaptive app icon.

On a 96 x 96 grid:

| | Full | Small |
|---|---|---|
| Circle centre | 48, 48 | 48, 48 |
| Circle radius | 43 | 43 |
| Cuts per half | 3 | 2 |
| Bar height | 7.4 | 10.6 |
| Cut height | 4.886 | 6.6 |
| Cuts stop at x (top half, top to bottom) | 44, 33, 36 | 40, 33 |

- Bar ends and cut ends are fully round.
- The bottom half is the top half rotated 180 degrees.
- Use Full above 24dp, and Small at 24dp and under.
- App icon: lime mark on night, in light and dark.
- Themed (monochrome) icon: the mark in a single color.
- In the app the mark stands alone, 28dp next to the wordmark and 36dp in Quick share, in the same colour as the words (`ink`). No square around it (owner, 2 January 2027). Only the launcher icon has a shape, and Android draws that one.

## Accessibility

- Face toggles are 48dp, and resize handles have a 48dp touch area.
- A label on every control. Icon-only buttons get content descriptions (Back, Close, Settings, Remove from Recent).
- TalkBack: a face toggle is a checkbox, "Face 1", "Hidden" or "Visible". The slider says "Intensity", "70 percent". Fill colours are read by name. The Smear note and update messages are announced when they appear.
- On photos, state is never shown by color alone: check or plus, solid or dashed line.
- Text contrast at least 4.5:1 in both themes. Non-text outlines at least 3:1.

## Privacy

- Everything runs on the device.
- Strip EXIF and GPS from exported photos by default.
- The app's data is left out of Android backup.
- Do not add analytics or network calls without asking me. (Approved 2026-10-20: the GitHub update check.)

## Updates

- In Settings: a status badge, the version, "Check automatically" ("Once a day from GitHub. Nothing else is sent.", on by default), and "Check now" or "Update to 2.3" with a status line. A test build says it doesn't check for updates.
- Automatic check at most once a day on launch. When a newer release is found, Home shows a banner above the dark card with an "Update" button, then the download progress.
- The APK is verified (package app.samar, higher versionCode, same signing certificate) before Android's installer opens. Android 8+ first asks the user to allow samar to install apps.
- A copy signed with another key can't update itself. samar says so and offers to open the release on GitHub.

## Planned (not built yet)

The plans are in haho-design-system, in `plan/`.

1. Move to the shared library haho-compose, with no visible change (`antigravity-3-samar.md`).
2. Then a theme picker in Settings with ten themes, Studio as samar's own (`antigravity-4-theme-picker.md`).
