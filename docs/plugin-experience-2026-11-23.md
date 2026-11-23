# Plugin experience changes — 2026-11-23

Implementation record for the requested source management, plugin information,
motion, system-bar, and font updates. This is not a test or device-validation
record. No new build, test, APK install, device command, image inspection, or
publication is authorized by this implementation record.

## Source installation and identity

`PluginCatalogRepository.releaseBlock()` previously rejected any installed
same-ID plugin whose publisher data namespace differed, even in another source.
Historical generated public catalogues and the current ten-plugin catalogue
contain the same `com.example.plugin001` ID with different publisher fingerprints.
This is consistent with the reported refusal; the installed device records were
not inspected for this change.

Install/update policy now belongs to the source-qualified installation key:

- Different sources may independently install the same ID, including different
  publishers, after separate exact-version publisher approval.
- A publisher change inside one installed source still requires uninstall and
  explicit reapproval. It reports `PUBLISHER_CHANGED`, not a generic metadata error.
- Manifest signature, pinned bytes, signed descriptor, same-version replacement,
  and source-specific minimum version checks remain enforced.
- Plugin KV is shared only by the same publisher and ID. Cleanup checks the last
  owner of that namespace, not the last installation with the same global ID.
- Identical subscription URLs are rejected, including normalized host/default-port
  spelling. Different entry URLs remain distinct. Equal source names display an
  address so users can distinguish them.
- Display merging is still optional and does not authorize installation/data
  sharing. The installed default is explicit or the oldest recorded choice.

## Presentation

- Only Chinese UI shows the overseas badge; domestic/other-language region badges
  are absent. Installed status uses a labeled green badge.
- Browse now uses one Installed plugins heading and a flat adaptive plugin list
  with source captions and a source filter. It supersedes the initial collapsible
  source-header design; source management retains rounded initial avatars.
- Plugin details have identity/description/installation cards, selectable metadata,
  compact types/languages, and explicit copy-management/default-source actions.
- Source-code links, archive/revision/hash metadata, the repeated selected-version
  block, and the safety essay are not ordinary plugin-detail/install-dialog content.
  Approval retains publisher fingerprint/version consent and required HTTP warnings.
- Source settings are not linked from plugin details; the redundant All Plugins
  shortcut is removed from source settings.
- Browse/uninstall are fixed bottom actions. Source checks use a local expressive
  indicator with at least 600ms presentation, including very fast clicked requests;
  no checking-text flash or app-bar progress line. Actual request results are not
  delayed and failures remain visible. Source-check request IDs survive completion
  so conflated fast results still trigger the indicator; empty catalogues show only
  the indicator, not a checking-text card.
- Home/reader app bars use a 3dp elevation.

## Motion and Android

ImageToolbox informed the portable replacement behavior; its Android navigation
frameworks were not copied. `EviloAnimatedIcon` / `EviloAnimatedText` encapsulate
bounded fade/scale/slide replacement over 320ms. Pages, shared bounds, and directional
Browse/More transitions use 460ms; sheet open/close/scrim use a scoped 400ms scheme.
Predictive commit/cancel settling uses 320ms and retains capture/cancellation ownership.
Sheet selection still waits for actual hide completion before changing the FAB.

Android uses transparent bars and disables extra contrast scrims on supported
versions. API 24–25 retains a dark navigation surface when dark navigation icons
are unavailable. Existing `adjustResize` and common IME insets remain; edge-to-edge
system bars and keyboard avoidance are separate concerns. OEM sheet/system-bar
appearance has not been observed for this change.

## Downloaded fonts

- SYSTEM DEFAULT is the initial selection and uses `FontFamily.Default`; startup
  does not preload or download the historical bundled face.
- Appearance -> Fonts opens a dedicated page with MD3 cards, descriptions,
  attribution, previews, download progress/cancel, and separate Apply actions for ChillRoundM,
  ChillRoundF, and LXGW WenKai Lite Medium from the supplied Gitee v1.0.0 release.
- `FontSettingsStore` owns one download at a time and does not apply it automatically.
  Protobuf fields 7/8 retain the selected ID and downloaded-file digests without
  renumbering existing settings. Restore verifies files, size, digest, font header,
  and real platform decoding; damaged/missing files fall back to SYSTEM DEFAULT
  with an error rather than silently downloading replacements.
- Downloads allow at most three redirects through approved HTTPS release/attachment
  paths on Gitee and its attachment CDN, with no forwarded credentials. The byte
  limit is 16 MiB and the whole operation has a 120-second deadline. Existing plugin,
  catalogue, and image redirect rejection remains unchanged.
- Android decodes a native Typeface from a temporary file. JVM/iOS/JS/Wasm JS decode
  outlines through Skia. The decoded cache and Skia aliases include the byte digest;
  superseded faces remain owned until environment disposal.
- Native files publish via a temporary file and atomic move; browser files use OPFS.
  File publication precedes digest persistence. Browser CORS, storage quotas, and
  eviction still apply. The supplied release does not publish checksums/license text;
  a recorded digest detects later local changes, not publisher identity.

## Follow-up interaction, appearance, and reader changes

- Available versions are full-width rounded selection cards with selected outlines,
  dates, and status badges. The heading's refresh icon is removed; Check updates is
  a text-only outlined action. Fixed bottom uninstall remains.
- Android target IME visibility hides/restores app bars and compact navigation via
  the shared bar transition. One home `imePadding` owns keyboard avoidance; common
  helpers keep Android-only IME visibility/nested-scroll APIs out of portable code.
- The selector awaits real sheet hide, then starts replacement without waiting on
  window focus or a DataStore write. `pendingKind` uses prepared per-kind Browse
  projections immediately; a failed preference commit restores persisted selection.
- Catalogue preparations run on Default. Status-only emissions reuse entry maps
  and Browse projections; obsolete preparations are discarded. UI no longer copies
  entire catalogue state and recomputes projections during type transitions. These
  are source-level changes, not a measured frame-time improvement.
- Back during forward enter waits for the mounted transition to settle, including
  parent browser Close. Cancellation preserves entry and repeated requests do not
  duplicate navigation. Root Back shows a localized prompt before a second Back
  within two seconds exits. Android preserves OS second-Back exit animation;
  Desktop closes its window; web/iOS show host-window guidance. Native timeout
  rearming follows UI coroutine scheduling, not a background-thread deadline.
- Appearance persists System/Light/Dark mode, five portable presets, optional
  Android 12+ dynamic colors, and custom primary/secondary/tertiary RGB accents.
  Unsupported dynamic color falls back to teal. Custom/preset accents adjust
  contrast against retained neutral surfaces. Platform bars use resolved dark mode.
- Font sizes use decimal MB for files at least 1,000,000 bytes, binary KiB below
  that. Download/cache/apply rules remain unchanged on the dedicated font page.
- Reader supports lazy continuous/paged vertical/horizontal reading, explicit RTL,
  page/width image fit, background, page indicator, keyboard/page/chapter controls,
  and a grouped settings sheet. Text size/line height/margins persist in field 12;
  appearance occupies fields 9–11. No existing Protobuf field is renumbered.
- Long text is prepared as bounded blocks off the UI dispatcher. Only composed
  pages create approved image requests, with bounded decode sizes and the existing
  cache. No whole-chapter original-resolution decode or app-owned prefetch loop
  was added. Streams retain external-player actions; no persistent reading progress,
  library history, offline download system, or built-in video player is claimed.
  Paged text uses scrollable chunks, not print-style pagination. Double-page spread,
  image zoom, Android orientation/volume/brightness controls are not implemented.
- Read-only Mihon and MangaX sources informed interaction/settings structure. No
  reference repository was edited and no image was inspected or sent.

## App-bar and theme follow-up

- App-bar status insets previously belonged to an unpainted parent Box, while the
  toolbar Surface/shadow began below it. Home now paints one Surface around both
  status padding and controls. Browser/reader pages own their top inset instead of
  inheriting a parent spacer, so their background also extends behind status icons.
  Android transparency, older-device fallback, and single IME avoidance remain.
- Read-only Mihon theme mode/preference widgets informed a segmented mode selector
  and horizontally scrolling theme-preview cards with selected outlines/checks.
  Manual hexadecimal fields are removed. Custom accent swatches open an inline
  hue/saturation/brightness editor with live preview, Apply, and Cancel.
- Explicit theme mutations use an expanding circular mask from the triggering
  control, covering the farthest corner over 560ms. The old appearance is one local
  in-memory frame; the new theme has one live composition with the existing owners.
  No screenshot file, image inspection/export, duplicate plugin session, or external
  frame storage is used. Reduced motion skips capture/animation; large windows above
  eight million pixels and unavailable capture apply directly. Failed saves and
  cancellation release presentation state. Mutation revision is transient, not a
  new persisted Protobuf field. Automatic system-theme changes still apply directly.
- New regression sources cover reveal geometry, mutation completion revisions,
  and HSV/RGB conversion. They are not executed for this change.

## Search, theme pager, versions, and navigation follow-up

- Theme previews use a centered snapping pager with lower neighboring cards,
  indicators, and previous/next actions. The corner action opens a root overlay
  containing every preset in a scrollable two-column grid. The rounded Back
  control uses a translucent surface without background blur. The overlay owns
  keyboard focus and restores focus when it closes.
- Search fields have distinct surfaces, outlines, shadows, and app-bar spacing.
  Browse history is outside the search/filter row. Connected works submit the
  selected history term explicitly instead of invoking a callback with stale query
  state. History expansion uses the common non-overshooting animation; normal store
  shutdown drains accepted persistence operations.
- Appearance retains slide, fade, and default slide-and-fade preferences. Both
  ordinary navigation and non-shared predictive Back use that choice. A completed
  predictive return reuses its mounted destination rather than snapping an active
  subsequent transition; shared-cover seeking keeps its own bounds transition.
- Settings search covers the declared index, including font cards. History terms
  share bounds with the results summary, and result rows share bounds with indexed
  destination markers. Navigation publishes the page and search target together;
  lazy groups are positioned before bringing a precise item into view.
- Version rows are independent full-width neutral cards, with an outline and text
  for selection. Installed badges have no checkmark; badge height and text centering
  use one typography-based rule. Bottom actions are equal-width/equal-height rows
  or full-width columns. Pull-to-refresh checks the current enabled source; the
  store rejects duplicate refreshes before repository state is published.
- Chapter errors show the saved failure detail. Retry reuses successfully loaded
  work details and requests chapters again. No provider-specific interface change
  was made: no plugin ID, work ID, device error, or HTTP response was supplied or
  requested during this follow-up. The reported persistent API failure remains
  unconfirmed without that evidence.
- No app run, screenshot, interface request, build, test, or validation command was
  performed for this follow-up. Pager visuals, shared bounds, navigation timing,
  and provider responses are not runtime-verified.

## Validation

New/updated regression sources cover independent publisher installation, data
namespace cleanup, source URL collisions, source-copy choices, region visibility,
initials, minimum source-check presentation and retained request identities, motion
durations, font download/application/restore/cancellation, persistent font files,
native decoding rejection, redirect limits, font preference compatibility, pending
kind failure rollback, projection reuse, Fonts return navigation, appearance
persistence/contrast/fallback, queued/canceled Back, root exit timing, and reader
settings/text/order/direction/error handling. They have **not been run** for this change. Prior validation results apply to the prior revision,
not these new changes.
