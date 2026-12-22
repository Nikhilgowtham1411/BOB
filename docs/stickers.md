# Sticker Studio Repository Study

Reviewed repository: https://github.com/Nikhilgowtham1411/sticker
Branch reviewed: `main`
Review date: 2026-12-22

## Executive summary
The existing Sticker Studio is a standalone Android sticker-authoring app written in Java, with a separate Go sound-sticker sender engine. It already creates animated WebP stickers and maintains WhatsApp-compatible sticker packs through an Android `ContentProvider`. This is valuable reusable product capability, but it is not currently a drop-in library or a documented BOB integration API.

**Recommended direction:** keep Sticker Studio as the owner-facing sticker creator and add a deliberate, user-initiated export/share handoff to BOB. BOB should import sticker files through Android's Storage Access Framework or a narrowly scoped `content://` URI with temporary/persistable read permission. Do not read Sticker Studio's private files directly and do not transplant its whole Activity into BOB.

## Repository inventory observed

| Path | Role / finding |
|---|---|
| `README.md` | Describes Android 10+ app; video/photo animated sticker creation; crop, ratio, trim, border, text, fonts, animation and packs; also sound stickers and MP4 output. |
| `AndroidManifest.xml` | Package `com.nikhil.stickerstudio`; min SDK 29, target SDK 34; launcher Activity; exported sticker ContentProvider. |
| `src/com/nikhil/stickerstudio/MainActivity.java` | Large platform UI/controller Activity. Handles media pickers, crop/trim, style controls, pack management, WhatsApp pack handoff, and sound-sticker workflow. |
| `CropView.java`, `PreviewView.java`, `Style.java` | Crop interaction, preview rendering, and sticker style/drawing state. |
| `Source.java`, `Maker.java`, `Mp4Maker.java`, `WebpAnim.java` | Media loading/decoding, 512×512 animated WebP generation, video/audio processing and WebP muxing. `Maker` targets at most 500 KB for generated animated stickers. |
| `Packs.java` | Persists pack metadata and sticker files in the app's private files directory. |
| `StickerProvider.java` | Exposes pack metadata and sticker assets to WhatsApp through a ContentProvider contract. |
| `SoundSticker.java` | Creates Ogg/Opus audio and adds sound-sticker EXIF metadata to animated WebP. |
| `engine/main.go` | Separate Go sender using `go.mau.fi/whatsmeow` to link a WhatsApp device and send a custom sound-sticker message. |
| `engine/main_test.go` | Small Go engine test file exists. |
| `.github/workflows/engine.yml` | Builds the Go engine in GitHub Actions and publishes build output to an `engine-build` branch. |
| `apk/StickerStudio.apk` | A prebuilt APK is committed in the repository (about 6.7 MB). |

## Existing pack model
- Pack data is serialized in `packs.json` under `Context.getFilesDir()`.
- Sticker files live under the app-private `files/packs/<pack-id>/` directory.
- Each pack tracks an ID, name, version, and WebP filenames.
- `Packs.MAX` is 30 and `Packs.MIN` is 3.
- When a pack contains fewer than three stickers, `published()` repeats existing stickers with generated copy names to meet the minimum.
- A 96×96 `tray.png` is generated from the first sticker.
- `Packs.add()` writes a WebP file, increments the pack version, and refreshes the tray image.

These are useful facts for an integration adapter, but BOB must not attempt to open those private filesystem paths. Android's app sandbox prevents ordinary cross-app file access.

## WhatsApp pack integration already implemented

`StickerProvider` declares authority:

`com.nikhil.stickerstudio.stickercontentprovider`

It implements the WhatsApp sticker-pack provider routes:
- `metadata` (and `metadata/<pack-id>`) returns pack metadata.
- `stickers/<pack-id>` returns sticker filenames and emoji values.
- `stickers_asset/<pack-id>/<filename>` opens the tray icon or sticker asset read-only.

The manifest exports this provider with `android:readPermission="com.whatsapp.sticker.READ"`. This is an access boundary intended for WhatsApp's sticker integration; BOB should not assume it can query the provider. The existing `addToWhatsApp()` launches `com.whatsapp.intent.action.ENABLE_STICKER_PACK` with `sticker_pack_id`, `sticker_pack_authority`, and `sticker_pack_name`, then tries WhatsApp and WhatsApp Business.

Important distinction: this provider is a WhatsApp-facing pack protocol, not a general-purpose BOB sticker browsing API. Its exported status does not mean arbitrary apps have permission to read it.

## Sticker generation details
- `Maker` produces 512×512 WebP animation frames and muxes them as animated WebP.
- The encoder tries progressively lower frame rates/quality/detail to stay under its 500 KB target.
- Pack assets are stored in Sticker Studio's private internal storage.
- The app supports image/video picking through `ACTION_OPEN_DOCUMENT`, which is a useful pattern for BOB's own import flow.

## Sound-sticker path — do not couple BOB to this sender

The README explicitly warns that sound stickers are sent through an unofficial linked-device route and that the sending number may be banned under WhatsApp's terms. The Go engine imports `go.mau.fi/whatsmeow`, performs phone-number device pairing, stores a linked-device session database, uploads media, and sends a custom protocol message containing both sticker and audio payloads.

Recommendation:
- Do not copy, embed, invoke, or depend on `engine/` or its linked-device session database from BOB.
- Do not ask users for their WhatsApp number or pair BOB as an unofficial linked device.
- Do not present this path as an official WhatsApp feature or as safe from account restrictions.
- Keep sound stickers as local media / preview / user-controlled file sharing unless an officially supported WhatsApp mechanism for the intended behavior is verified.
- The normal animated WebP sticker-pack feature and the custom sound-sticker message are different flows; do not conflate them.

## Proposed BOB integration

### Phase A — low-risk user-driven import
1. BOB provides an `Import stickers` action using `ACTION_OPEN_DOCUMENT` (or `ACTION_GET_CONTENT` where persistent access is not needed) with WebP/image MIME filters.
2. The user explicitly selects one or more sticker files from a location they can access.
3. BOB copies selected content into BOB's own app-private sticker library, or retains a URI only when persistable permission is actually granted and the user chooses that behavior.
4. Validate file type, dimensions, size, and whether animated WebP is supported before adding it to the catalogue.
5. Generate local thumbnails and let the assistant suggest stickers based on explicit user input/context. Do not upload sticker assets to a cloud model by default.
6. Add `Share` using Android's chooser and supported WhatsApp intents. Let WhatsApp handle final user-visible send behavior.

### Phase B — optional Sticker Studio handoff
Add an explicit `Export` or `Share to BOB` action inside Sticker Studio. It should send a selected sticker using `ACTION_SEND` / `ACTION_SEND_MULTIPLE` with a `content://` URI and `FLAG_GRANT_READ_URI_PERMISSION`, backed by a narrowly scoped `FileProvider` or a documented export provider. BOB should receive the URI through an activity intent and copy/import only after user confirmation.

Do not expose the entire private pack directory. Do not add a broad exported provider without a specific permission and threat review. A user-initiated chooser/SAF flow is preferred over a custom always-on cross-app API.

### Phase C — pack-aware import/export (only if needed)
If the owner wants complete pack import/export, define a small versioned manifest format containing pack name, attribution, sticker file names, emoji tags, and version. Validate every path and content item; reject path traversal and unexpected MIME types. Import into BOB-owned storage. Keep WhatsApp pack installation as a separate explicit user action.

## Suggested BOB-side interface

Keep this behind a small feature boundary rather than coupling chat UI to Sticker Studio internals:

- `StickerRepository`: list, import, remove, and search locally stored stickers.
- `StickerAsset`: stable local ID, display name, MIME type, local URI/path owned by BOB, animated flag, size, optional emoji/tags.
- `StickerImporter`: handles SAF result URIs, validation, bounded copy, and thumbnail generation.
- `StickerShareLauncher`: opens Android Sharesheet or supported WhatsApp share intent; no hidden sending.
- `StickerSuggestionProvider`: returns local sticker IDs based on the current conversation only; never transmits message text externally by default.

Do not implement this by importing Java source files directly into the Kotlin `core/` module. The existing app is a standalone Android application with Activity/UI and Android framework dependencies. Reuse the file format and user-facing workflows, or extract a small separately reviewed library later if a concrete need justifies it.

## Security, privacy, and compatibility notes
- The existing app uses internal app storage for its packs; cross-app private path access is not an integration strategy.
- Use URI grants and validate imported content. Avoid arbitrary file paths supplied by intents.
- Keep BOB's sticker library local-first and covered by the user's data export/delete controls.
- The existing manifest has `allowBackup=true`; BOB's own privacy policy should make a deliberate backup decision rather than inheriting this setting.
- Existing Sticker Studio targets SDK 34 and minimum SDK 29. BOB's target/min SDK must be chosen independently.
- No license file was observed in the recursive tree at review time. Before copying or extracting code/assets, clarify ownership/license and preserve notices. The owner controls both repos, but the project should still record provenance.
- No build was run as part of this source review. This is a static inspection of repository files.

## Source files inspected
- `README.md`
- `AndroidManifest.xml`
- `src/com/nikhil/stickerstudio/MainActivity.java` (including pack and WhatsApp handoff sections)
- `src/com/nikhil/stickerstudio/Packs.java`
- `src/com/nikhil/stickerstudio/StickerProvider.java`
- `src/com/nikhil/stickerstudio/Maker.java`
- `src/com/nikhil/stickerstudio/SoundSticker.java`
- `engine/main.go`
- `engine/main_test.go`
- `.github/workflows/engine.yml`
- `.gitignore`

## Recommendation to Claude
Please keep sticker integration out of milestone 1's `core/` and `app/` implementation. Once the first app foundation is stable, implement Phase A as a BOB-owned SAF importer and local sticker catalogue. If deeper Sticker Studio handoff is desired, coordinate a separate small change in the sticker repo to add a user-initiated content-URI export/share contract. Do not integrate the unofficial sound-sticker sender engine.