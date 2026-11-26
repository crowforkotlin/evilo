# Detail, reader and search changes — 2026-11-25

This records source changes for the twenty-item UI request. It is not a build,
test, APK installation, screenshot, live-provider or device execution record.
Existing uncommitted work was preserved; several requested behaviors were
already present at the start and were retained rather than reimplemented.

## Requirement coverage

| Items | Implementation |
| --- | --- |
| 1 | Full-width detail artwork uses a rectangular frame beneath the transparent status bar. Back/Settings consume safe insets over a dark upper fade; the ordinary detail app bar is absent in this mode. |
| 2 | Header layout changes keep the page visibility registration stable and use a separate caller-managed shared-element key. Both layout endpoints remain composed through the 460ms transition. |
| 3 | Catalog/search and details use `EviloPageTransition` with page-scoped shared bounds. A production shared-modifier scene regression was added. The unmatched/changed-URL fallback remains ordinary page motion. |
| 4, 17 | Authors and source use labeled compact metadata surfaces; localized Author/Source prefixes remain. |
| 5 | Every typography role preserves centered, untrimmed leading with minimum line height. Font inspection found a ChillRoundM `g` outline below the font's OS/2 typo descent. This is not proof of a Compose defect. |
| 6 | Cover preview supports shared enlargement, zoom/pan and supported explicit original-byte Save/Share. Dismissal retains its outgoing endpoint from the first frame until the shared return completes. No entry-time export is performed. |
| 7 | The scope row in detail display settings uses Tune rather than a redundant gear. No Done button is present. All seven modal sheets already use the shared translucent appearance, now configurable through `LocalEviloSheetStyle`. This does not implement backdrop blur. |
| 8 | One loading slot spans transfer and decoding. Only a centered positive measured percentage is shown. No received-byte text, false elapsed percentage, or reset to 0%; larger rings use 4dp strokes and Coil retains image reveal behavior. |
| 9 | Images settings activate only through the Switch. The shared switch row is not toggleable/clickable. |
| 10 | A single live-browser `ReaderPlatformLease` replaces per-chapter leases. Chapter transitions/theme input suspension do not restore/reapply native orientation. Existing manifest rotation/size handling remains; configuration callbacks do not replace Compose content. |
| 11, 20 | History keeps text-sized Close glyphs, 4dp padding and actual 4dp visible gaps without unused horizontal slots. Independent actions keep 48dp hit height with content-sized widths and no overlapping horizontal expansion. One section-opacity animation replaces independent chip-placement, insertion and parent-height animations. |
| 12–14 | Short entry names and canonical Settings - Appearance - Theme/Fonts paths replace verbose titles and keyword descriptions. Search destinations do not append the submitted term. |
| 15 | Held text tooltips have centered text, no Close button, retained show/hide animation and release dismissal. The floating catalog page hint uses this tooltip instead of the notification popup. Accessibility-opened tooltips have separate reading-time and keyboard dismissal behavior. |
| 16, 18 | Details retain transparent top/bottom list fades, no duplicate Chapters heading, and dynamic group choices. Generic chapter extensions keep original indices/order; previous/next and displayed chapter position stay within the current group. |
| 19 | Installed-plugin/settings search result-count rows were already absent and remain absent. |

## Source findings and limits

- `MediaBrowserScreen.kt` had one excess closing brace around the preview/page
  composition. The editor's unsolicited Kotlin diagnostic reported an unexpected
  closing brace; that brace was removed. No compiler was run.
- Preview cleanup previously checked only `!open && !isRunning`. The first close
  frame can still have `currentState == true` before `isRunning` becomes true;
  current/target visibility now retain the endpoint for that frame.
- Header layout changes previously changed the page-bound shared registration's
  visibility scope. Separate page/header/preview registrations avoid rebuilding
  that bounds state during a layout change.
- The committed Android manifest lacked rotation `configChanges`; the starting
  working tree already had them. Activity recreation disposes App's remembered
  environment and its sessions. This explains older builds but does not establish
  the installed APK's current manifest or prove a device recreation occurred.
- ChillRoundM uses 1000 units/em, OS/2 typo ascent/descent 880/-120, and a `g`
  lower bound -207. `USE_TYPO_METRICS` is set; hhea/Windows descent 288 contains
  the outline. Preserving leading is an app-side change, not a font-byte repair
  or a native TextView comparison. The actual selected downloadable revision and
  device pixels have not been inspected.
- Local Cutmangax source renders provider-defined group names/IDs, not a fixed
  Full color/Other/Translation whitelist. CopyManga's direct portable plugin
  retains group metadata. The legacy SDK `Chapter` model discards extensions,
  so legacy releases remain flat; the host does not infer groups from titles.
- Group metadata accepts portable `chapter.group.id/name`, otherwise one
  unambiguous namespaced `group_path_word/group_name` pair. Unknown or excessive
  metadata stays reachable without sorting or changing source indices.
- Save/Share remain capability-dependent explicit operations. Browser activation,
  iOS/Android share UI, real image loading and gesture timing are unverified.

## Added or extended regression sources

- `MediaCoverTransitionSceneTest`: production page/header shared modifiers and preview enter/return.
- `MediaRouteStateTest`: distinct transition keys and first-close retention.
- `ReaderPresentationLifecycleSceneTest`: browser lease across chapter/presentation changes.
- `ChapterGroupsTest`: portable/namespaced grouping and group-aware adjacency.
- `EviloImagePresentationTest` / `EviloImageRevealTest`: progress retention and Coil reveal.
- `EviloSheetAppearanceTest`: configurable opacity roles.
- `EviloTypographyTest` / `EviloTypographySceneTest` / `MediaCatalogMetadataSceneTest`:
  untrimmed leading and actual catalog text implementation.
- `EviloTooltipSceneTest`: retained popup exit.

All are source-only and **not run**.

## Manual commands

Choose operations explicitly; one command does not authorize the others:

- `./gradlew :evilo-core:jvmTest`
- `./gradlew :evilo-app:jvmTest`
- `./gradlew :evilo-android:assembleDebug`

App compilation needs the existing external official public key and configured
JDK/Android SDK. Do not generate signing keys as a build prerequisite. Device
installation and screenshots are separate operations.
