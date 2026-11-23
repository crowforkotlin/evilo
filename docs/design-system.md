# Evilo Design System

## Scope and direction

Evilo uses one restrained Material Design 3 design system for Android, desktop,
web, and iOS. Page implementations stay in `evilo-app`; platform launchers do not
duplicate them. Teal identifies selection and primary actions, neutral surfaces
separate groups, and content supplies most of the visual detail. Do not mix
glass blur, neumorphic shadows, promotional gradients, and Material cards.
The theme grid's floating Back control is a limited exception: a translucent
rounded surface with a restrained highlight, without background blur.

The references inform structure, not copied implementation:

- [Material Design 3](https://m3.material.io/): color roles, navigation, shapes,
  interaction states, and accessible controls.
- [Mihon](https://github.com/mihonapp/mihon): content-led pages, compact app bars,
  bottom navigation on phones, and a rail on wider windows.
- [RikkaHub](https://github.com/rikkahub/rikkahub): rounded settings groups and
  readable separation between titles, descriptions, and actions.
- [UI Resource Hub](https://siinxu.github.io/ui-resource-hub/mobile/): mobile
  layout references. It does not introduce a second component library.

Implementation owners:

| File | Responsibility |
| --- | --- |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloTheme.kt` | Light/dark colors, typography, Material shapes |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloLayout.kt` | Spacing, radii, elevation, component dimensions, breakpoints |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloIcons.kt` | Shared outlined icons |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloMotion.kt` | Motion durations/easing, Material motion scheme, page/content transitions |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloToast.kt` | Single floating notification, timeout, dismissal, optional action |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloComponents.kt` | Search fields, section headings, empty states, settings rows |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloAsyncImage.kt` | Shared Coil loading, retry, errors, and natural-ratio rendering |
| `evilo-app/src/commonMain/kotlin/crow/evilo/ui/EviloImageError.kt` | Localized, redacted image diagnostics and copy/retry actions |
| `evilo-app/src/commonMain/kotlin/crow/evilo/feature/browse/PluginNavigation.kt` | Bottom navigation, navigation rail, content-type selector |
| `evilo-web/src/webMain/resources/styles.css` | The HTML loading screen before shared Compose content is ready |

## Colors

Use `MaterialTheme.colorScheme` roles in pages, not literal colors. The tables below
record the default teal schemes. Appearance offers teal, Green Apple, Lavender,
Midnight Dusk, Monochrome, dynamic color, and three custom RGB accents. Android 12+
dynamic color reads system colors; other platforms and older Android use teal.
Portable presets retain neutral/error surfaces and adjust accents for contrast.

| Role | Light | Dark |
| --- | --- | --- |
| `primary` | `#006A6B` | `#78D6CF` |
| `onPrimary` | `#FFFFFF` | `#003735` |
| `primaryContainer` | `#B5F0EC` | `#00514E` |
| `onPrimaryContainer` | `#003E3F` | `#A4F0E9` |
| `secondary` | `#4B6462` | `#B4CDC4` |
| `onSecondary` | `#FFFFFF` | `#20352E` |
| `secondaryContainer` | `#D6E7E3` | `#374B43` |
| `onSecondaryContainer` | `#233B37` | `#D6E7E3` |
| `tertiary` | `#795A30` | `#E8C188` |
| `onTertiary` | `#FFFFFF` | `#432C0B` |
| `tertiaryContainer` | `#F7DEB2` | `#5D431F` |
| `onTertiaryContainer` | `#48330F` | `#F7DEB2` |
| `background` | `#F7FAF9` | `#101716` |
| `surface` | `#FFFFFF` | `#131B19` |
| `onSurface` / `onBackground` | `#192522` | `#E1ECE7` |
| `onSurfaceVariant` | `#51625C` | `#B6C8BF` |
| `outline` | `#74847D` | `#7F9288` |
| `outlineVariant` | `#D6DFD9` | `#344A40` |
| `error` | `#BA1A1A` | `#FFB4AB` |
| `errorContainer` | `#FFDAD6` | `#93000A` |
| `onErrorContainer` | `#410002` | `#FFDAD6` |

Surface levels provide hierarchy without stacking shadows:

| Role | Light | Dark | Use |
| --- | --- | --- | --- |
| `surfaceContainerLowest` | `#FFFFFF` | `#0C1210` | Lowest neutral level |
| `surfaceContainerLow` | `#F0F5F3` | `#19231F` | Search fields, settings details, rail |
| `surfaceContainer` | `#E9F0EE` | `#1E2924` | Bottom navigation, neutral badges |
| `surfaceContainerHigh` | `#E2EAE7` | `#28342E` | Higher neutral level |
| `surfaceContainerHighest` | `#DCE4E1` | `#334039` | Image placeholders |

Use primary roles for selection and enabled primary actions. Use
`onSurfaceVariant` for authors, dates, counts, and descriptions. Use error roles
for failures, HTTP warnings, NSFW warnings, and destructive actions. Installed
badges use dedicated green status surfaces (`EviloStatusColors`), with a visible installed label. Tertiary is reserved for
occasional emphasis, not a different accent for every media type.

`App()` draws a subtle vertical gradient from `surfaceContainerLow` to
`background`. Text-bearing cards use opaque surfaces. Dark mode uses the same
structure and shapes, with its own text, outline, container, and error colors.
`EviloTheme()` defaults to the system preference. Settings -> Appearance persists
System, Light, or Dark mode, a preset, and custom primary/secondary/tertiary RGB
accents. The mode control is segmented; a centered snapping pager shows theme
previews, lower neighboring cards, page indicators, and previous/next controls.
The preview's rounded corner contains the full-screen action. It opens a root
scrim with a scrollable two-column grid of every preset and a floating Back control.
The overlay finishes closing before applying a selected theme. Custom colors use
labeled swatches and hue/saturation/brightness sliders with a live preview and an
explicit Apply action, not hexadecimal input fields. Android system-bar and sheet
icon appearance uses the resolved mode.

Explicit appearance changes reveal the committed theme through a circular mask
starting at the selected control. The radius covers the farthest window corner in
560ms. One in-memory old-theme frame overlays a single live app composition; it is
never exported to a file or external service. Failed saves release that frame without
changing the theme. Zero motion scale, unavailable capture, or windows above eight
million pixels apply directly. Resize/disposal releases the frame. Theme-reveal
progress changes drawing, not a second page/session tree.

## Typography

The default is **SYSTEM DEFAULT**, represented by Compose `FontFamily.Default`.
It does not request the historical bundled ChillRoundM resource. Settings ->
Appearance -> Fonts opens a dedicated returnable page with separate Download and
Apply controls for ChillRoundM, ChillRoundF, and LXGW WenKai Lite Medium, plus a
SYSTEM DEFAULT action that retains downloaded files. Sizes use decimal MB for
files at least 1,000,000 bytes and binary KiB for smaller files.
Downloads do not apply a font automatically.

Every standard and emphasized Material typography role uses the selected family,
its declared single-face weight (400 or 500), zero letter spacing, and
`FontSynthesis.None`. There are no local serif or monospace overrides, including
revision hashes and chapter numbers. Hierarchy comes from size, line height,
spacing, and color, not fake bold or italic. Font sizes and line heights are in
`sp` and follow font scaling.

| Role | Size | Line height |
| --- | --- | --- |
| `displayLarge` | 40 | 48 |
| `displayMedium` | 34 | 42 |
| `displaySmall` | 30 | 38 |
| `headlineLarge` | 28 | 36 |
| `headlineMedium` | 24 | 32 |
| `headlineSmall` | 22 | 30 |
| `titleLarge` | 20 | 28 |
| `titleMedium` | 16 | 24 |
| `titleSmall` | 14 | 20 |
| `bodyLarge` | 16 | 26 |
| `bodyMedium` | 14 | 22 |
| `bodySmall` | 12 | 18 |
| `labelLarge` | 14 | 20 |
| `labelMedium` | 12 | 16 |
| `labelSmall` | 11 | 16 |

Emphasized variants retain the corresponding size and line height. App-bar
titles use `titleLarge`, section/card titles use `titleMedium` or `titleSmall`,
descriptions use `bodyMedium`, and long-form reading uses `bodyLarge`. Do not use
display typography as an oversized catalog banner. Source URLs and revisions
remain readable and can wrap; card titles and navigation labels may
ellipsize where space is limited.

Missing characters and emoji may still use platform fallback fonts. Android
creates a native `Typeface` from actual font bytes in a temporary file. JVM, iOS,
JS, and Wasm JS parse actual bytes through Skia `FontMgr.makeFromData`, then wrap
the decoded face for Compose. Native typefaces are cached by font ID and byte
digest and released with the app environment. iOS registration is Compose-local,
not an installation for UIKit or other applications. Browser SYSTEM DEFAULT is
Compose/Skia's platform fallback, not the HTML page's CSS font preference.

Download provenance is the supplied
[Gitee v1.0.0 release](https://gitee.com/natsuki486/fonts/releases/tag/v1.0.0).
Descriptions and author names follow the read-only MangaX font catalog. The
release supplies no checksums or license text. Downloads require an exact declared
size, a valid font header, and successful platform decoding. A SHA-256 stored in
Protobuf detects later local file changes; it is not a publisher signature.
Native files use private/app-data/Application Support storage; JS/Wasm use OPFS.
Browsers still require CORS access and are subject to quotas and eviction.

The historical bundled ChillRoundM face and its SIL OFL 1.1 attribution remain in
resources but are not the default or the downloadable asset. Its provenance is
[ChillRound](https://github.com/Warren2060/ChillRound), based on
[Zen Maru Gothic](https://github.com/googlefonts/zen-marugothic); the historical
license is `evilo-app/src/commonMain/composeResources/files/ChillRound-OFL.txt`.

## Spacing, shapes, and elevation

All dimensions below are in `dp`, except the HTML loading screen's equivalent
CSS pixel values. Use the shared constants instead of introducing page-specific
spacing scales.

| Rule | Values / use |
| --- | --- |
| Spacing scale | 4, 8, 12, 16, 24, 32 |
| Page padding | 16; 24 when the content region is at least 840 wide |
| Grid/card gaps | 12 between plugin rows, 16 between columns; section gaps 24 or 32 |
| Plugin row padding | 16 |
| Settings row padding | 16 |
| Radius scale | 8, 12, 16, 24, 28 |
| Medium shape, 16 | Media cards, chapter rows, settings groups, source input |
| Large shape, 24 | Plugin cards, grouped settings, empty states, selector choices |
| Extra-large shape, 28 | Material dialogs and sheet top corners |
| Pill/circle | Search fields and standard Material buttons; content selector uses a bounded four-to-six-lobed morph |
| Outline | 1, using `outlineVariant`; selected choices use `primary` |
| Elevation | Flat cards at 0; app bars at 3; content-selector FAB at 6 |
| Icons | 24 viewport/action size, 18 inline size; 2.2 stroke, rounded caps/joins, curved arrow and angular-icon corners; selector has no secondary chevron |
| Plugin avatar | 48 with medium rounded shape |
| Plugin row action | One 48-touch-target Info action in a 16-radius container; no separate trailing chevron |
| Minimum touch target | 48; use Material controls and adequately padded rows |

Do not give every card a shadow. Borders and surface levels separate content;
floating controls and Material modal scrims communicate elevation. Never encode
selection or a warning only through color: retain labels, checks, or state
semantics.

## Startup

- Android uses AndroidX Core SplashScreen for cold launch; iOS uses a static launch
  storyboard. Both show the evilo wordmark on adaptive light/dark theme colors.
- Android permission resolution shows the common startup surface without opening
  application storage or starting source requests. The permission decision still
  precedes `App()` initialization.
- Android, iOS, desktop, JS, and Wasm JS share `AppStartupSurface`: wordmark,
  expressive loading indicator, and localized loading label. Startup errors use
  a scrollable centered retry state. Desktop does not create a separate fake OS
  splash window.
- Web's initial HTML shell uses matching branding and honors reduced motion.
  Storage initialization and restoration/decoding of an explicitly selected
  downloaded font share the Compose startup surface; SYSTEM DEFAULT needs no font request.
- Once the environment and required font are ready, the splash fades away over
  220ms to reveal the app. There is no fixed startup delay and no closed environment
  retained solely for an outgoing animation.

## Navigation and responsive layout

- Below 600 wide, use Material `NavigationBarItem`s with Browse and More over a
  full-width, bottom-inset-painted surface. Reserve an 88-wide center slot for the
  64dp content-selector FAB, raised 24 above the bar. The bar has a transparent
  concave notch following the animated FAB contour, with 12dp rounded shoulders
  and at least 8dp clearance (plus conservative sampling slack). The background must not
  paint behind the button. The current media type sits below the notch at 80dp
  from the dock top. Each media type has a distinct four-to-six-lobed outline;
  changing the selection morphs directly to that outline over 320ms. The FAB and
  notch read the same animation value in outline/draw phases, not page models.
  There is no independent idle animation; inactive navigation snaps to the selected
  outline. Active navigation does not wait for a window-focus callback.
  Compose respects zero motion-duration scale.
  The centered icon replaces with a fade, bounded scale, and 6dp upward slide over
  320ms on a transparent background. Its label fades and slides 4dp over the same
  duration. Shared `EviloAnimatedIcon` and `EviloAnimatedText` components own these
  replacements; they expose only the current content to accessibility. Outline,
  icon, and label start together when the displayed selection changes, without a secondary
  arrow, icon rotation, or idle cycle. Keep the selector an action, not an
  indeterminate progress semantic. Scroll
  auto-hide is not implemented; existing keyboard/secondary-page hiding remains.
- At 600 or wider, use a 96-wide `NavigationRail` with the same destinations and
  selector. The rail can scroll in short windows.
- The selector opens one fully expanded bottom sheet, at most 640 wide, with a
  scrollable two-by-two set of manga, novel, anime, and film/TV choices. Each has
  an icon, visible installed-plugin count after source/NSFW filtering, and an explicit selected state.
  Selection disables repeated taps and waits for `SheetState.hide()` to finish
  before dispatching the selected kind. Keep the sheet composed during dismissal;
  do not remove the overlay early or add a fixed delay. A sheet-local Material
  motion scheme uses the same 400ms easing for opening, closing, drag settling,
  and scrim fading. While a selection is hiding the sheet, choices, drag,
  outside-click, and Back dismissal are disabled so they cannot interrupt the
  pending selection. After hide completes, `pendingKind` immediately changes the
  displayed selection and uses cached per-kind Browse rows while DataStore saves.
  Persistence remains authoritative; a failed write restores its previous selection.
  No extra focus wait or fixed post-dismiss delay is added.
- Main content is centered and capped at 1200. Reading and work details are
  capped at 900. Page padding is based on the remaining content width, not the
  platform name.
- Adaptive grids use minimum row widths of 300 for source-catalog and installed
  plugins, 152 for books, and 192 for video catalogs. Settings groups
  keep a 340 minimum and use one or two equal-width columns independently of the
  installed-plugin grid. Work details use a 104-wide cover. Narrow windows keep
  one plugin/settings column.
- Long metadata and button groups wrap. Do not assign fixed heights to titles
  or descriptions. Selector choice cards have a minimum, not fixed, height of 128.

The selector filters installed Browse entries by their installed release's kinds;
source catalogs use the same selected kind and offer their own selector action.
It is not a destination. Phone secondary pages hide the primary bottom bar and FAB;
wide secondary pages may retain the rail, while works/reading pages hide it.
Browse and More are the implemented tabs. Do not add disabled or inert Library,
History, Updates, or Downloads items merely to fill four navigation slots.
`LibraryScreen` remains an unconnected foundation, not an implemented bookshelf.

## Portable reader

- Continuous reading uses lazy vertical/horizontal lists; paged reading uses vertical
  or horizontal pagers with no extra beyond-viewport pages. RTL changes movement,
  not source page order. Text, external streams, and images retain their source order.
- Tap content to toggle toolbar and chapter/page controls. Keyboard arrows and
  Page Up/Down use the selected direction. Page jumps commit when slider dragging
  finishes, not on every pointer movement.
- A grouped rounded settings sheet configures layout, direction, page/width fit,
  theme/light/dark background, page indicator, and text size/line height/margins.
  It shares the 400ms sheet scheme. Fonts open from Appearance, not inside reader.
- Long text uses bounded blocks prepared off the UI dispatcher. Only composed pages
  request/decode images; decode dimensions are bounded, not `Size.ORIGINAL`. Width
  fit in paged/horizontal reading allows vertical scrolling inside a tall image.
  Settings persist independently of plugin data; reading progress is saveable only
  for the mounted page, not a persisted library/history feature. Video stays external.
  Paged text is a scrollable chunk rather than print-style pagination; double-page
  spread, zoom, and Android orientation/volume/brightness controls are not provided.
- This implementation has no measured frame-time or device verification for the
  current revision. Do not describe source-level allocation reductions as benchmarks.

## Component and interaction rules

- Keep app bars compact. Browse has one Plugin Sources action. Source management
  contains Add and an enabled-source check menu; each source catalog has refresh,
  media selection, and source settings. A connected plugin uses the reader app bar
  with back and close actions.
- Browse starts with a pill local-search field and a source-filter action, followed
  by one Installed plugins heading and a flat adaptive plugin list. Source names
  appear as captions on cards, not collapsible parents around them. Source management
  retains rounded initial avatars. Browse has no All/Installed switch or statistics banner.
- Available versions use independent full-width rounded selectable cards with
  date, status, a selected outline, and selection semantics. Installed badges have
  no checkmark and do not tint the entire card. Badge height follows the same
  typography line height and all badge text is vertically centered. Check updates
  is a labeled outlined action. Pull-to-refresh checks only the current enabled
  source and rejects repeated requests. Fixed bottom actions use equal widths and
  heights in a row, or equal full widths when the window or font scale requires a column.
- Compact `PluginRow` uses a 48 avatar, name, up to three compact labels, and one
  independent Info action. The rest of the row opens installed works directly or
  explains its blocking condition. Names can use two lines with enlarged fonts;
  row height is not fixed. Source catalogs and raw installation management reuse
  the row at higher density, with a short description and installation label.
- Search fields use contrasting surface levels, an outline, a small shadow, and
  space below the app bar. History chips sit below the full search/action row, not
  inside the field's weighted column. Settings, installed Browse, installation
  management, source catalogues, and connected works retain separate persistent
  history scopes. History expands/collapses with the shared non-overshooting tween;
  selecting a term submits that exact term, not a stale field value. Accepted
  history writes finish before normal store disposal.
- More lists Settings, Plugin Sources, Safety, and About; it does not repeat the
  installed-plugin list. Settings use rounded category cards and readable groups.
  Settings search covers the declared settings index, preserves history, shares
  bounds between history and the results summary, and opens the indexed page and
  row with a highlight. Lazy groups are positioned before the precise row is
  brought into view; inactive outgoing pages never scroll or receive new search actions.
  Simple content switches share a page; source catalogs, source settings, plugin
  details, and raw installation management have their own returnable pages.
- Use grouped settings with a heading, icon, title, description, and one trailing
  control. A switch row includes its text in the clickable/toggleable area.
- Empty states and recoverable page failures use centered content on the open page
  surface, not a bordered card. `EviloEmptyState` uses a primary-container icon;
  `EviloRetryState` uses an error-container retry emblem, centered title/hint, and
  a labeled Reload button. Keep content width at most 480dp and allow scrolling
  for short windows/large text. Distinguish no installations, sources added without
  installation, disabled sources, unsupported media kind, search/source misses,
  and NSFW-hidden entries without exposing names. Actual content/settings retain cards.
  Catalog failures also support pull-to-refresh with Material's expressive loading
  indicator; chapter/detail failures retain explicit reload and the saved failure
  detail. Chapter reload reuses already loaded work details rather than repeating
  a successful details request. No provider-specific API repair is inferred from
  this presentation change. Do not replace a failure
  with an empty successful result, or hide retry just because a toast disappears.
- Plugin details use separate rounded identity, introduction, and installation
  cards with inline icons and selectable metadata. Types/languages/installation
  states use badges. Only Chinese UI shows an overseas badge; domestic plugins
  have no region badge, and other UI languages show no region badge.
  Source copies appear only when multiple sources contain the ID, with explicit
  manage/install and installed-default selection actions. Each source updates its
  own installation. Do not show source settings/removal from plugin details.
  Source code links, revisions, archive URLs, manifest hashes, and a safety essay
  do not appear in ordinary details or installation approval. Approval still shows
  the exact version, publisher fingerprint/consent, and necessary request/HTTP
  warnings; signature and provenance verification remain mandatory.
  Browse and uninstall stay in the fixed bottom action area. Destructive confirmation
  names the exact source copy. Versions retain explicit review actions without
  repeating selected-version metadata. Source settings retain removal confirmation
  but do not contain an All Plugins shortcut.
  Source refresh uses a local expressive indicator with at least 600ms presentation,
  not transient checking text or an app-bar progress line; errors remain visible
  and detailed check dates are retained. This delay never delays the request itself.
- `PluginHomeStore` separates its `HomePage` return stack from one `HomeOverlay`.
  Only temporary selectors and approval/uninstall/source-removal confirmations
  are overlays; closing them retains the initiating page. Approval rechecks the
  exact reviewed release. Keep dialog body text scrollable and bottom actions separate.
- Approval/source panels use the same type, spacing, shapes, and semantic
  colors as normal pages. Keep signing and HTTP warnings explicit.
- Icon-only actions have localized content descriptions. The content-selector
  FAB exposes its current type; selector cards expose their selected state.
- App Bar Back, system Back, and Escape follow the same order: close a confirmation,
  Reader -> work details -> works catalog -> previous home page. Local query/filter
  state and saveable grid/list positions survive returning to their owning page.
- Missing icons use initials; missing covers use a neutral image outline and label.
  Loading covers retain their fixed 2:3 box without a large spinner. Newly loaded
  covers use Coil's `CrossfadePainter` for a 220ms fade; memory-cache hits stay
  opaque. Apply Compose's duration scale; zero disables the fade. Reader pages
  and icons do not inherit the cover fade.
  Catalog/detail covers share bounds over 460ms using the same image-scope,
  media-ID, and URL key. Both endpoints have 2:3 bounds with rounded clipping in
  the transition overlay; keep the image approved through the normal Coil path.
  Placeholder/error differences crossfade inside those bounds. Changed URLs or
  missing/offscreen counterparts fall back to ordinary page/image transitions.
  Details-to-catalog predictive Back seeks shared cover bounds directly with gesture
  progress. The page surfaces crossfade without a second scale/translation applied
  to the cover; release settles to the catalog and cancellation restores details.
  Other predictive destinations retain the complete-page gesture transform. Cover errors
  show a compact category and individual actions, with Details retaining retry
  when two 48 targets do not fit. Reader errors retain page numbers and separate
  retry/reopen actions. Original exception text never appears on covers.
- Image details are collapsed by default and copy only redacted category/status,
  origin, limits, and advice. Normal reader images use Fit without cropping text;
  extreme aspect ratios retain the existing 1:32..32:1 layout bound to avoid
  unbounded Compose constraints, while Fit still displays the entire image.
- Transient operation failures and installation notices use one non-modal popup,
  not a card or list item inserted into page content. Phone notifications sit at
  the bottom center of the content region, above primary navigation; wide layouts
  use its bottom end. Width is capped at 480. Notifications use a rounded MD3
  surface, floating elevation, a localized Close action, and optional Browse/Retry.
  Showing or dismissing a notification must not change page padding or list position.
- A notification starts closing after 5 seconds. New notifications replace the old
  one and receive a fresh timeout, including repeated identical messages. Dismissal
  is keyed to the displayed notification so an old timeout cannot close a new one.
  `DismissTransientError` clears only the matching action/connection error; it
  does not clear source-check diagnostics or a plugin-browser connection failure.
  Popup focus and Back/Escape interception stay disabled. Source-check errors,
  image failures, blocked installs, and empty-content Retry states remain persistent;
  hiding a notification must not turn a failed request into a successful empty result.
  Apply IME padding once around the home layout. Animate app bars and compact
  navigation out while the keyboard is visible, and restore them when it closes.
  Android visibility uses target IME visibility; nested scrolling uses the Android
  IME connection. Other platforms use their provided IME inset height. Notifications follow the resized content anchor without
  adding their own IME padding. Compact navigation paints its own system-bar inset;
  a sibling spacer preserves that inset when navigation is hidden.
  Android keeps `adjustResize` and AndroidX edge-to-edge window setup. Status bars
  are transparent from API 24; navigation bars are transparent from API 26 with
  light/dark icon appearance following the resolved appearance mode. API 24-25 retain a dark
  navigation surface in light mode because they cannot draw dark navigation icons.
  API 29+ platform status/navigation contrast scrims are disabled; shared Compose
  surfaces and their existing insets remain responsible for the background.
  App-bar Surface paints the complete status-bar area before applying control
  insets; inset padding must not sit outside its painted background. Home owns this
  area on ordinary pages; browser/reader routes own it themselves, without a parent
  top spacer. The app-bar shadow begins below the toolbar, not below the status bar.
  Platform launchers do not consume IME insets. Android registers its root-only
  first-Back callback before Compose; nested page handlers retain priority.
- `EviloMotion` defines 460 ms page/shared-spatial transitions, 220 ms
  component/effect transitions, 180 ms exit fades, 320 ms icon/text replacements,
  400 ms sheet transitions, and 560 ms slow Material spatial transitions.
  The shared cubic easing is `(0.4, 0, 0.2, 1)`, with no overshoot; gesture settling
  uses `(0.16, 0, 0.12, 1)`. `EviloTheme` supplies the ordinary Material scheme;
  the media selector scopes `EviloMotion.SheetScheme` to its sheet so a closing
  sheet does not use the much shorter ordinary component exit fade.
- Forward navigation brings a page in from 32dp while the previous page moves
  behind it by 8dp. Back reveals that previous page underneath and moves the
  outgoing page 32dp away with a fade. Page fades and movement share the spatial
  duration, and outgoing content stays mounted until the full transition finishes.
  Layout direction reverses the offsets. Appearance offers slide, fade, or the
  default slide-and-fade. The same choice applies to ordinary navigation and
  non-shared predictive Back; shared-cover seeking retains its own bounds transition.
  Same-depth page changes fade.
  Browse/More share a stable home-shell key; only their content slides 20dp and
  fades over 460 ms. Nondirectional content replacements retain the 220 ms fade.
  Preserve each tab's saveable key while the toolbar and navigation remain mounted.
  Animation maps use identity-hashed payload holders, not full page data. Same-route
  updates refresh the holder's observable content without restarting a transition;
  route changes retain the outgoing snapshot and its saveable page key.
  Outgoing pages must not receive pointer, keyboard, or Back actions. Clip slides
  to the content bounds. Keep the home focus target outside animated page copies;
  defer focus requests and keyboard changes until a predictive preview finishes.
- Predictive Back keeps the full outgoing page opaque during drag. Scale reaches
  0.94, horizontal movement is capped at 28dp, vertical movement at 20dp, and the
  corner radius reaches 24dp. The destination remains still beneath it. Commit
  continues toward the gesture's swipe edge and fades out over 320 ms, without
  enlarging the outgoing page again. Cancellation restores its geometry over
  320 ms. Only completion dispatches Back. Keep the preview mounted until the
  route observes the actual navigation change, then reuse the destination payload
  rather than replaying the ordinary slide/fade. A bounded wait prevents a blocked
  Back from leaving input disabled indefinitely. `EviloBackTransitionState` owns
  preview, not the MVI return stack. Disable page input during preview, preserve
  saveable page keys and active sessions, and reject stale gestures. Nested
  Reader/Details handlers take precedence; the catalog delegates to the home stack.
  Back received during an unfinished forward enter waits for its mounted transition
  to settle, then returns once; canceled gestures leave that enter intact.
  At root the first Back shows a localized exit prompt. A second within two seconds
  exits; Android leaves that second native Back to the OS back-to-home animation.
  Navigation, keyboard visibility, and foreground changes reset the prompt. Desktop
  closes its window; web/iOS explain that the host window must be closed instead.
  Overlays retain Material dismissal behavior. Older devices and instant Back/Escape
  use the same completed-return action without gesture progress. App bars and primary
  navigation retain hidden system-inset padding so system-bar areas stay reserved.
- Media-type/source-filter content, app-bar titles, selector icons, search-clear
  actions, progress visibility, selection colors, and changing footer
  sizes use shared component specs. Progress indicators overlay the content edge,
  rather than inserting a row that moves the page. A newly populated media grid
  fades in over 220ms; restored results and ordinary scrolling do not replay it.
  Media cards and chapter rows use keyed lazy-item appearance/placement animation
  for appended results. Reader content fades in once when its response arrives.
  Do not add staggered delays or decorative entrance motion to every badge.
  Installation keeps progress in the detail footer.
  Opening mounts the works route immediately with its title, version, Back/Close,
  and disabled search, while `EviloLoadingState` shows Material3 `LoadingIndicator`
  inside the content area with the stable localized label "Loading content…".
  Package phase details remain in diagnostics, not rapidly changing page text.
  Keep the same route/title when the session arrives;
  do not crossfade a separate loading page or animate another app-bar replacement.
  Initial catalog, chapter/details, and pagination loads use expressive indicators;
  preserve surrounding content. Each catalog operation chooses one presentation:
  center for an initial/search load, footer for pagination, or top for pull-refresh.
  The top pull indicator is mounted only during a gesture or pull-refresh, not
  alongside center/footer loading. An observed content request keeps its loading
  presentation for at least 400ms before showing success/failure; this is a UI-only
  delay, not extra network time or delayed cancellation. Retry/loading/error states
  crossfade; the indicator itself fades in. Navigation cancels obsolete presentation
  delays, and a completed error shows no indeterminate indicator.
  Suppress the global progress bar throughout the plugin-browser route, including
  package failures, even if an unrelated source refresh is also running.
  Compose specs respect a supplied motion-duration scale; the HTML loading spinner
  stops when the browser requests reduced motion.

These are implementation rules, not a claim that every platform has been built
or visually inspected. Changes to the design system do not implement library,
history, downloads, saved progress, or an in-app video player.
