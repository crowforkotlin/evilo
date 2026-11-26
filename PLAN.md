# Evilo UX, Reader, Search, and Plugin Filter Plan

## Context

The requested changes address font-download rejection, missing visible navigation/shared-cover effects, catalogue/search state loss, reader interaction gaps, descriptive rather than functional image settings, and inconsistent thin icons. The goal is to implement the requested behavior in the existing Kotlin Multiplatform host, using the supplied repositories as interaction references rather than copying platform-specific implementations.

Planning date: 2026-11-24. This plan is based on current working-tree source, including uncommitted changes, not only the latest commit. User-reported device behavior has not been reproduced. Existing source is not proof that an animation, keyboard interaction, download, or generated resource works on a device.

### Deliverable and authorization

Implementation was separately requested on 2026-11-24 with “按 PLAN.md 开始实现，完成所有阶段”. The later explicit request authorized Gitee font HTTP investigation, SDK publication and compilation-blocker fixes. The phase-by-phase source record and observed results are maintained in `docs/plan-implementation-2026-11-24.md`. SDK 2.0.1 release CI succeeded, including portable tests, staging, signing and Central upload; root POM/module and Android/JVM target metadata are confirmed publicly available with HTTP 200. The historical baseline below describes source at planning time, not the current implementation. Host builds/tests, app launches and device acceptance were not run.

- The initial request authorized planning and documentation only; the later goal authorizes implementation source changes, not validation or publication.
- Once plan mode permits document export, write this document to `/home/crowf/develop/github/evilo/PLAN.md` and `/home/crowf/Downloads/PLAN.md` with identical content. Neither destination existed during initial inspection. Inspect an existing target before any later overwrite.
- Approval of this planning step means exporting these two documents only. Execute the implementation phases below only under a separate implementation request. Validation and release/publication require their own explicit authorization.
- Repository documentation is English, as required by `.agents/skills/evilo/SKILL.md`; user-facing discussion remains Chinese.

## Existing implementation to retain

| Area | Source evidence | Planning implication |
| --- | --- | --- |
| Ordinary page motion | `evilo-app/.../ui/EviloMotion.kt`: `EviloPageTransition`, `eviloOrdinaryPageTransform` already implement 20dp / 460ms slide-and-fade, retain outgoing pages, and suppress their input | Diagnose route ownership, keys, scope, and disposal; do not add another animation system |
| Home and settings transitions | `feature/browse/PluginHomeScreen.kt` contains one `SharedTransitionLayout`, `homeTransitionKey`, and page-keyed saved state | Extend typed destinations and preserve existing page/session owners |
| Font downloads | `evilo-core/.../network/ktor/BoundedHttpTransport.kt:82` throws `Font download URL is not approved.`; both font catalogue synchronization and file downloads use this method | Distinguish manifest, lock, signature, initial file URL, and redirect rejection; the failing URL/hop is unknown |
| Font verification | `font/FontCatalog.kt`, `font/FontSettingsStore.kt` validate signed manifest/lock, exact size/hash, font header and platform decoding; keep downloaded/applied revisions separate | Repair URL policy without disabling integrity checks or changing plugin permissions |
| Icons | `ui/EviloIcons.kt` uses `fill = null`, 2.2-unit strokes; theme carousel/fullscreen icons define separate 2.8/2.0 strokes | Adopt a genuinely fuller icon family, including local vectors, not a blanket stroke-width change |
| Appearance | `SettingsScreen.kt` embeds theming controls and a Fonts link; `AppearanceSettingsSection.kt` opens `AppearanceThemeGrid` through a root fullscreen overlay | Add an Appearance landing page and a separate color/theme/mode page; replace the theme overlay with a sheet |
| Open-source libraries | `AppAboutScreen` opens `AboutLibrariesDialog`; `evilo-app/build.gradle.kts` configures generated `files/aboutlibraries.json` | Reuse generated local metadata in a normal destination, not a replacement handwritten dependency list |
| Settings search | `SettingsSearch.kt` replaces categories while typing; `SettingsSearchIndex.kt` and `SettingsSearchTarget.kt` already implement indexed targets, scrolling and highlighting | Move search to its own route while retaining indexed navigation behavior |
| Image settings | `SettingsScreen.kt` IMAGES renders explanatory `EviloSettingContent` rows; `app/EviloImages.kt` fixes memory cache at 32 MiB and disables disk cache | Add controls that change actual loader/reader behavior; do not label absent disk cache as available |
| Home content type | `EviloPreferences.kt` field 2 defaults to MANGA; `EviloPreferencesRepository.selectKind`, repository restore, and `PluginHomeStore.selectKind` already save/restore with failure rollback | Remove the duplicate settings entry, preserve the existing preference, add restart/failure coverage rather than a new setting |
| Preference compatibility | `EviloPreferences.kt` already allocates field numbers 1–22, including independently appended font fields | Append new field numbers after reviewing current source; do not renumber or reuse existing numbers |

`...` in source paths denotes the existing `src/commonMain/kotlin/crow/evilo/` prefix of that module. New filenames below are proposals, not claims that those files already exist.

## Repository responsibilities and limits

- `/home/crowf/develop/github/evilo`: shared Compose UI in `evilo-app`, non-Compose controllers/transport/storage in `evilo-core`, native integrations in app platform source sets. Launchers do not receive duplicated feature pages.
- `/home/crowf/develop/github/evilo-library`: the separate published portable SDK, not a missing module to create inside evilo. Evilo currently consumes `io.github.crowforkotlin.evilo:evilo-library` through the version catalogue.
- `evilo-plugin-template`, `evilo-local-source`, `evilo-plugin-copymanga`, `evilo-plugin-hotmanga`: adapt their own provider models and releases after the SDK contract is settled. Keep provider implementations outside evilo and outside the provider-neutral template.
- Reuse typed MVI state/intent stores, isolated Koin, app-owned Ktor, approved Coil request models, Protobuf DataStore and existing Room storage. Preserve cancellation, source-qualified installation keys, publisher-qualified plugin storage, signed loading and existing network restrictions.
- No supplied repository has a root `.codegraph/` index; ordinary source inspection is appropriate. Do not create indexes as part of this task.
- Preserve all unrelated working-tree changes. Reference repositories remain read-only.

## Product decisions used by this plan

1. “Chapter page” means work details plus its chapter list. Manga reader controls and text reader behavior share navigation/storage conventions but have different rendering and position models.
2. “Preview without clicking progress” means a thumbnail strip visible whenever manga reader chrome is expanded, with a current-page marker and direct page selection. Dragging the progress control can retain its existing single-thumb preview. It does not mean permanently covering content when chrome is hidden.
3. The reader has exactly one previous-chapter arrow on the left and one next-chapter arrow on the right of progress. Page navigation remains available through gestures, tap zones, keyboard and thumbnails; no second previous/next-page arrow pair is added there. In RTL, preserve explicit previous/next chapter meaning and document the chosen visual convention.
4. Cover-to-title and title-to-author spacing starts at 4dp; grid horizontal/vertical gaps start at 8dp in both two- and three-column modes. These values satisfy the requested 2.5–5dp / 7.5–10dp ranges without introducing arbitrary per-card values.
5. Use filled or optically heavy rounded icons, with thick rounded arrows and close glyphs. Preserve useful interior openings and recognizable shapes; some complex glyphs may use a heavy outline rather than a solid silhouette. All use the shared family and 48dp minimum touch targets.
6. Plugin-provided UI is a bounded declarative schema rendered by app components. It is not arbitrary Compose code, JavaScript, HTML, or plugin-controlled navigation. The host keeps Apply/Reset/Cancel, accessibility, network approval and credential handling.
7. The requested glass image-info modal means the existing portable tinted rounded surface/highlight treatment. Do not claim background blur or platform liquid glass unless separately implemented and verified. Theme-list sheet cards are explicitly opaque.
8. The first novel-reader increment handles the SDK's text/image chapter units. EPUB/HTML import, TTS, dictionary, annotations, cloud sync and a complete download manager are not silently included.

## Implementation order

1. Diagnose font rejection and establish the shared icon/layout rules.
2. Repair navigation/shared-cover behavior and create independent search/settings/library destinations.
3. Implement catalogue cards, history chips and expandable work descriptions.
4. Define and adapt the optional SDK filter/access contract.
5. Implement manga reader controls, onboarding, image loading, zoom and image actions.
6. Implement true text pagination and reading-position storage.
7. Add functional image settings and selected remaining reader capabilities; update documentation and compatibility coverage.

Each phase must include its own observable acceptance criteria and regression sources. A phase is not marked runtime-verified until explicitly requested validation supplies that evidence.

## Phase 1 — Font download diagnosis and shared visual components

### 1A. Repair the specific font URL rejection (requirement 1)

Owners: `evilo-core/.../font/FontCatalog.kt`, `FontSettingsStore.kt`, `network/ktor/BoundedHttpTransport.kt`; `evilo-app/.../feature/settings/FontSettingsSection.kt` for presentation.

- Trace both call paths: `syncCatalog()` → `download(..., approvesManifestUrl)` and `startDownload()` → `download(..., approvesDownloadUrl(font, ...))`.
- Classify rejection by operation, redirect hop, origin and policy rule. User-visible diagnostics must omit credentials, signed query values and raw exception URLs. Do not treat the shared error string as proof that font-file downloading failed rather than catalogue synchronization.
- Compare the actual selected file and redirect path to current Gitee release/attachment, raw catalogue and CDN rules. Add only the exact supported host/path/query rules justified by the reported chain. A signed manifest alone must not authorize arbitrary destinations.
- Keep HTTPS, allowed ports, credential/fragment rejection, at most three redirects, response limits, deadlines, mirror fallback, detached signatures and file digest/size/header/decoder checks. Ordinary plugin/catalogue/image redirects stay rejected.
- Keep previous catalogue/applied font usable after failure; expose a localized actionable error and retry. Do not auto-apply downloaded replacements.

Acceptance: approved catalogue documents and selected font redirects reach their final verified bytes; unsupported origin/path/query, credential-bearing URLs, excess redirects, hash/size failure and cancellation remain rejected. No HTTP request is authorized by this plan; if the actual failing chain is unavailable, report the remaining evidence needed rather than claiming a root cause.

### 1B. Full rounded icon family and catalogue spacing (requirements 5, 7, 22)

Owners: `ui/EviloIcons.kt`, `EviloLayout.kt`, `feature/settings/AppearanceThemeCarousel.kt`, `AppearanceThemePreview.kt`, shared search/history/reader components, `docs/design-system.md`.

- Replace thin custom outlined glyphs with a coherent filled/heavy rounded family. Add explicit PreviousChapter, NextChapter, Save, Share, Zoom, Text/Font, Search, Close and Info glyphs as needed; reuse them in all pages.
- Move carousel arrows/fullscreen local vectors into the shared family. Use one rounded single-arrow shape for theme navigation and chapter navigation, with distinct content descriptions and actions.
- Retain 24dp action and suitable inline icon sizes, minimum 48dp interaction bounds, dark/light/disabled roles, RTL behavior and localized semantics. Do not enlarge drawings beyond their viewport to simulate weight.
- Add catalogue-specific `4dp` metadata spacing and `8dp` grid-gap tokens. These do not change plugin/settings group spacing globally.
- Update the design-system rules that currently prescribe outlined icons, whole-work cards, small/no cover indicators and fullscreen theme selection.

Acceptance: no thin local arrow/fullscreen/search/delete icon contradicts the shared family; selected and unselected controls remain legible, and bold arrows/close controls do not overlap their touch targets or labels.

## Phase 2 — Navigation, independent search, appearance and libraries

### 2A. Repair visible page and shared-cover transitions (requirement 2)

Owners: `ui/EviloMotion.kt`, `EviloTransitionPayload.kt`, `EviloPredictiveBack.kt`, `feature/browse/PluginHomeScreen.kt`, `feature/reader/MediaBrowserScreen.kt` and its cover modifiers.

- Enumerate transitions: installed plugin → works; works → work details/chapters; details → reader; reader → details; details → originating works/search; browser → home; settings → search/category; About → libraries.
- Check stable route identity separately from data payload updates, nested animated visibility scopes, shared layout placement, outgoing snapshot lifetime, image-session disposal and loading-to-ready updates. A data/status update must not restart navigation or replace a mounted transition owner.
- Keep the existing 20dp/460ms forward/reverse transition and reduced-motion handling. Normal Back, toolbar Back and Escape dispatch one return. Canceled platform Back dispatches none; do not reintroduce gesture-driven page previews.
- Shared cover keys must match the same session/source-qualified media identity and cover URL at both mounted endpoints. Apply rounding only to the cover, now separate from text. Missing/offscreen/changed counterparts use ordinary page motion rather than fake shared elements.
- Work-detail ↔ reader motion is a page transition; there is no assumed shared cover endpoint inside the full-page reader. Add shared elements only where both endpoints actually render the same object.
- Preserve controller/session resources until their owning outgoing page finishes; inactive copies must not receive search, keyboard, pointer or Back actions.

Acceptance: each listed route pair animates once on enter and return; rapid Back during enter does not double-pop; canceled Back leaves the page intact; list/scroll/filter state is restored; matching catalogue/detail covers animate bounds without duplicate image requests or a blank frame.

### 2B. Independent work-search route (requirements 12, 13, partly 14)

Owners: `evilo-core/.../feature/reader/MediaBrowserController.kt`; `evilo-app/.../feature/reader/MediaBrowserScreen.kt`, `MediaCatalogScreen.kt`, `MediaCatalogControls.kt`; shared search UI. Proposed `MediaSearchScreen.kt`.

- Create separate catalogue and search destinations with independent query, result list, pagination/error state, filters, and saveable scroll state. Both use the existing approved plugin session; do not create a second connection for search.
- Opening search pushes the search page and focuses its actual text field. Search submission changes only search-owned state. Back restores catalogue items, source-page position and exact item/offset without refresh or a repeat remote request.
- Define search → details → reader returns so detail Back returns to the originating search result and its position, not always the catalogue.
- Keep draft and submitted queries separate. Reconfirming the same normalized query must not clear results or trigger a duplicate loading cycle. An explicit Retry/Refresh remains a separate action.
- Keep one clickable in-field Search icon and one Close action. Remove the extra external Search button. Keyboard IME Search/Done submits the same normalized query exactly once; Close clears focus/hides IME and returns to the originating page as appropriate.
- Paint the search-page background through status insets using the intended app-bar/search surface. Keep one existing IME-padding owner, no extra keyboard gap, and focus only the active page after mounting.

Acceptance: search receives IME on entry; toolbar/status backgrounds agree; icon and IME submission behave identically; identical resubmission leaves results in place; search/detail/reader Back preserves both search and catalogue positions; obsolete callbacks cannot update a different query/session.

### 2C. Independent settings-search route (requirement 21)

Owners: `PluginHomeState.kt`, `PluginHomeStore.kt`, `PluginHomeScreen.kt`, `SettingsScreen.kt`, `SettingsSearch.kt`, `SettingsSearchIndex.kt`, `SettingsSearchTarget.kt`. Proposed `SettingsSearchScreen.kt`.

- Add a typed settings-search destination, rather than replacing the settings grid when root-page text becomes nonblank. An explicit search entrance opens/focuses the new page; the existing root field, if retained, dispatches submission into that page without filtering the root.
- Reuse indexed IDs, matching, history, shared target bounds, `rememberSettingsListState` and `SettingsSearchAnchor` highlighting.
- Preserve root/category scroll and query state independently. Returning from an indexed category returns to search results; closing search returns to the unchanged settings page.
- Update indexed destinations for the new appearance subpage, libraries page and functional image settings. Remove the deleted `browse.kind` index entry.

Acceptance: typing/submitting search does not replace or reposition settings categories; results open the exact setting; Back returns result → search → original settings page in the expected order.

### 2D. Appearance landing page and theme-list sheet (requirements 19, 20)

Owners: `SettingsSection`, `SettingsScreen.kt`, `AppearanceSettingsSection.kt`, `AppearanceThemeGrid.kt`, `AppearanceThemeCarousel.kt`, settings search/index. Proposed `AppearanceHomeScreen.kt` / `AppearanceThemeSheet.kt`.

- Appearance landing contains exactly two current entries: Color, theme and light/dark mode; Fonts. The first opens a separate page containing existing mode/preset/custom-color controls. Keep fonts on their existing dedicated page.
- “View all color schemes” opens a Material modal bottom sheet with opaque, consistently rendered scheme previews, title, selected indicator and drag handle. No fullscreen overlay or floating Back button.
- Do not reuse carousel focus opacity in the sheet; explicitly render every theme card at alpha 1. Preserve selected outlines/checks without tinting/transparentizing all other entries.
- Await actual sheet hide before applying a selected scheme and triggering the existing circular theme reveal. Handle Cancel/Back/outside click, saving failure, reduced motion, short windows and expanded widths. Remove only theme-specific fullscreen plumbing if no longer used.

Acceptance: Appearance exposes two navigation items; both return correctly; the sheet lists all supported schemes opaquely, closes through standard sheet actions and applies one selection after dismissal; existing theme/font preferences remain decodable.

### 2E. Open-source libraries destination (requirement 3)

Owners: `HomePage`, `PluginHomeStore.kt`, `PluginHomeScreen.kt`, `SettingsScreen.kt`, `AboutLibrariesDialog.kt`; existing build export. Proposed `AboutLibrariesScreen.kt`.

- Replace `librariesOpen`/AlertDialog with a normal returnable library-list route from About. Reuse the generated local AboutLibraries definitions and existing licence rows.
- Provide app-bar Back, bounded lazy rows, expandable/selectable licence text and actual loading/empty/error states. A library detail may expand or navigate without turning the full list back into a modal.
- Preserve list scroll/expanded rows on return. Do not fetch dependency metadata at runtime or invent missing licences.

Acceptance: tapping Open-source libraries opens a page, not a dialog; Back returns to About; generated names/versions/licences appear when packaged data is available, and missing generated data has an explicit error.

## Phase 3 — Catalogue presentation, histories and work description

### 3A. Cover-only rounded cards (requirements 6, 22)

Owners: `feature/reader/MediaCatalogCard.kt`, `MediaCatalogScreen.kt`, `MediaCatalogCoverPreload.kt`, shared `EviloAsyncImage.kt`, `EviloImages.kt`, `EviloLayout.kt`.

- Make only the cover a rounded clipped card. Title and author sit outside on the page background, not inside the glass/Surface wrapper. Keep the work's combined click/accessibility behavior and a single detail-navigation action.
- Apply 4dp cover/title and title/author spacing and 8dp item gaps for two-/three-column grids; use matching metadata treatment in compact list mode. Retain bounded title/author lines, ellipsis and full-text access without clipping large-font glyphs.
- Cover Loading combines a weak shimmer and centered expressive/heavy indicator within fixed cover geometry. Stop shimmer for offscreen/inactive items and reduced motion.
- Expose real received/total-byte progress through host image loading where available. With unknown total, show indeterminate progress; never generate percentages from elapsed time. Separate request-complete and decode-complete states.
- Preserve approved requests, session cache isolation, retry/error handling, bounded lookahead and one loaded-image fade. Cache hits should not replay loading motion.

Acceptance: there is no enclosing cover-plus-metadata card; both column modes obey the requested spacing; placeholders never change cover dimensions; real progress is monotonic per attempt; failures retain individual retry; successful images replace placeholders without replaying on ordinary scroll.

### 3B. Search history chips (requirement 13)

Owner: `ui/EviloSearchHistoryChips.kt`, shared search editor/transfer components and scoped history store.

- Put a bold rounded Close button inside the right side of each history chip. Text selects/submits the term; Close deletes only that scoped term and must not submit it.
- Remove “long press to delete” instructional text and the need for long-press deletion. Keep explicit accessibility delete actions and minimum interaction bounds for adjacent pick/delete regions.
- Animate history section expand/collapse, chip insertion/removal/reflow and empty transitions using existing non-overshooting motion. Stable keys prevent all chips replaying their entrance after one deletion.
- Use a small deterministic set of theme container roles for chip colors, with readable content/outline roles and explicit interaction states. Do not use arbitrary saturated random colors or color as the only state cue.
- Reuse scoped histories; remove unrelated term-transfer effects only if they conflict with direct search-route submission. No stale delayed pick may overwrite fresh input.

Acceptance: deleting a chip does not search, focus-jump or instantly move the whole page; chip history scopes stay separate; reduced motion applies changes immediately; chosen text is submitted exactly once.

### 3C. Animated description expansion (requirement 4)

Owners: work detail/chapter UI in `MediaBrowserScreen.kt`; proposed `ExpandableMediaDescription.kt`.

- Reference Mihon's measured collapsed/full-height description, bottom fade and rotating caret. Start at three readable lines and offer expand/collapse only for overflowing descriptions.
- Animate height and fade/caret together with existing Evilo motion; do not swap full text abruptly or change the entire screen key. Retain selectable expanded text and bounded link handling.
- Save expanded state per source-qualified work. Preserve nearby chapter-list position, using controlled scroll adjustment only when collapse would otherwise leave an invalid viewport.

Acceptance: short descriptions have no unnecessary toggle; long descriptions expand/collapse without clipping or abrupt chapter-list jumps; returning from reader retains description state.

## Phase 4 — Plugin-declared filters and access configuration (requirement 14)

### Source-backed starting point

- SDK `src/commonMain/kotlin/crow/evilo/plugin/api/PluginProtocol.kt` currently declares protocol 1.0, SEARCH/DETAILS/CHAPTERS/CONTENT, fixed synchronous `describe/start/resume`, and string extension maps. No typed filter schema exists.
- `MediaCatalogFilterSheet` in app `MediaCatalogControls.kt` is host-defined. `mediaCatalogProjection()` filters/sorts loaded data. Its current callbacks change values before the Apply button closes the sheet; implement a genuine draft/commit boundary.
- `MediaItem.tags` and returned `theme/free_type/is_login` metadata are not a provider-filter or login API.
- Actual `PluginRelease` and runtime loader sources do not yet enforce the protocol/capability negotiation described in some existing documentation. `minimumHostVersionCode` already exists and can block feature-required releases on older hosts.
- Actual `PluginNetworkPolicy.kt` validates request syntax/headers but does not restrict destination origins, and permits Authorization headers. Origin-specific host credential grants must therefore be added before advertising host-managed account tokens; do not assume they already exist.

### 4A. Add the portable non-secret form contract

Owners: standalone SDK `PluginProtocol.kt`, `PluginCompatibility.kt`, `model/Media.kt`; proposed `PluginConfiguration.kt`. Host `PluginCatalog.kt`, `CatalogJson.kt`, `CatalogParser.kt`, `WasmlinePluginLoader.kt`, browser controller and a shared `PluginFilterSheet.kt` renderer.

- Define distinct categories: host local filters; provider query filters; account/access requirements. An application `MediaKind` choice is not a provider category, and login status is not automatically a remotely searchable filter.
- Introduce bounded typed schema for groups, headings/help text, single/multiple choice chips or lists, switches, numeric ranges, constrained text fields, defaults and dependency/visibility conditions. Every field has a stable ID, localized/fallback labels, explicit scope and validated values. The plugin chooses supported component types, grouping/order and conditional content; the app controls typography, icons, colors, accessibility, sheet dimensions and footer actions.
- Define limits for schema size, nesting, groups/options, label length, payload bytes and conditional evaluation. No expression interpreter, arbitrary scripts, app resource IDs or credential fields disguised as ordinary text filters.
- Put the initial schema in typed defaulted descriptor metadata and immutable selected-value snapshots in operations. If dynamic option/action requests are needed, use a separately negotiated configuration service with fixed synchronous JSON request/resume signatures, rather than changing legacy service signatures or adding unknown operation enum values. Confirm Wasmline support before finalizing a new service.
- Add required/optional protocol/capability declarations, enforce them in catalog release eligibility, signed descriptor checks and loader negotiation, and include an existing minimum-host-version restriction for required new features. Unknown optional controls have a defined omit/fallback policy; unknown required features block before operation execution.
- Advertise host capabilities only after the implementation exists. Choose the SDK artifact version according to `evilo-library/README.md` version policy; keep artifact version, protocol version, app version and provider release version separate.
- Keep old SDK defaults and the legacy manga adapter/service behavior unchanged. Do not repurpose free-form extension keys as an unvalidated secret channel.

Acceptance: old providers remain usable; required unsupported features are refused; malicious/oversized schemas are rejected without executing code; unsupported optional controls have an explicit result; typed values round-trip and cannot contain out-of-schema option IDs.

### 4B. Host rendering and filter state

- Render provider sections alongside clearly labeled app-local sections in the filter sheet. Providers without a schema see the built-in local controls only.
- Opening creates a draft snapshot; Cancel/outside/Back discard it; Reset restores schema defaults; Apply validates and commits once. Disabled/dependent controls explain why they are unavailable.
- Local sorting/filtering changes only loaded-item projection. Provider filtering triggers a new request for the owning catalogue/search destination only. Query identity includes filter revision, media kind and session/source context, not query text alone.
- Retain committed selections and separate catalogue/search scroll states. Schema/version changes prune invalid non-secret values; they do not reuse old tokens or silently broaden an approved network destination.
- Cancel obsolete search/append jobs and reject their later callbacks. Preserve the old results while a replacement fails when appropriate, with explicit error/retry rather than an empty-success presentation.

Acceptance: canceled edits do not change results; Apply executes once; local changes do not masquerade as provider queries; a stale append cannot overwrite a new filter revision; empty/error/reset behavior is distinct.

### 4C. Account, token and user-completed verification support

Owners: SDK typed access/action models; host session/controller/network policy and proposed `PluginCredentialStore` with platform implementations.

- Describe access requirements separately from categories: login needed, a named token needed, user-completed challenge needed, expired access, or unsupported access. Render the appropriate account/action section and locked-work explanation.
- Use opaque host credential references bound to verified publisher, plugin, account and allowed API origins/method/path rules. Keep secrets out of plugin descriptor/filter preferences, search histories, continuation text, diagnostics and normal plugin KV; current KV is not encrypted credential storage.
- Add exact destination grants before host insertion of credentials. API credentials must not be copied to covers, thumbnails, mirrors or external players by default. A signed package does not authorize all credential destinations.
- Native persistent credentials require an actual platform secure-storage adapter. Where unavailable, provide explicit session-only handling or mark the action unsupported; do not advertise secure persistence universally.
- User-completed provider login/challenge support must follow the provider's real contract. Do not add CAPTCHA bypass, automatic challenge circumvention, shared cookies, unrestricted embedded remote UI, or a proxy to hide browser CORS limitations.
- Keep package signature/digest verification separate from provider account verification. Clearing account data must not erase unrelated plugin settings or another publisher/account's credentials.

Acceptance: missing/expired access produces a named recoverable action; canceled/failed login changes no committed secret; logout erases only the selected account; requests to an unapproved origin cannot receive the token; diagnostics, shares and saved image info contain no credentials.

### 4D. Adapt the related repositories

1. `evilo-plugin-template`: add provider-neutral typed-schema/default/filter examples in `evilo-plugin-core/.../template/TemplateContent.kt` and optional account-action examples only when their host support exists. Keep sample credentials non-secret and fictional.
2. `evilo-local-source`: update `fixtures/FixtureContent.kt` and `generate.py` template adapters. Include deterministic valid/invalid forms, empty/dynamic choices, canceled drafts, required/optional capabilities, legacy plugins and mock access states without contacting an account service.
3. `evilo-plugin-copymanga`: inspect actual supported query parameters in `CopyMangaRequests.kt` and parser metadata. Its hardcoded `free_type`, ordering and `q_type` values do not prove a full category/auth API. Expose only supported values and preserve request signing/continuation snapshots.
4. `evilo-plugin-hotmanga`: adapt `HotMangaRequests.kt` and its own parser/query contract independently. Do not copy CopyManga signing or category assumptions.
5. Keep the app on the published SDK normally; the existing `evilo.useLocalSdk` switch is for explicitly requested local integration. Do not silently substitute stale Maven Local artifacts.
6. SDK publication, provider builds, signing, release export and catalogue publication are later explicitly requested operations. Source adaptation does not make installed old plugin binaries support filters.

Acceptance: fixture and legacy plugins have defined behavior; each real provider filters using evidence-backed parameters; provider metadata/signing/minimum host versions describe actual exported releases rather than invented hashes or versions.

## Phase 5 — Manga reader interaction and image loading (requirements 5, 8, 9, 11)

### Existing reader baseline

- `ReaderScreen.kt` already offers lazy continuous/paged vertical/horizontal modes, direction/fit, keyboard controls, four chapter/page arrows and saveable route position.
- `ReaderProgressScrubber.kt` previews only while dragging, commits at drag completion and uses bounded 384×576 thumbnails. Preserve completion/cancellation behavior.
- `ReaderSettings.kt` / `ReaderSettingsStore.kt` already persist mode, direction, fit, background, indicator and text controls.
- `EviloImages.kt` has approved session requests, one shared 32 MiB memory cache, no disk cache and no reader-image crossfade. Error retry/details exist; successful-image long-press actions, zoom and explicit reader lookahead do not.

### 5A. Page loading and thumbnail state

Owners: core `MediaBrowserController.kt`, `MediaBrowserState.kt`, session image APIs and transport; app `EviloImages.kt`, `EviloAsyncImage.kt`, reader components. Proposed `ReaderPageLoadCoordinator.kt` / `ReaderPageLoadState.kt`.

- Give each page immutable session/chapter/page/request-revision identity and separate queued/downloading/decoding/ready/error states. App owns decoded image readiness; core does not expose Compose objects.
- Deduplicate in-flight approved image transfers across full page, visible thumbnail and optional lookahead when their original-byte request identity is identical. Decode thumbnails separately at their bounded size. Do not retain every original page byte array alongside every decoded bitmap.
- Add explicit Off/2/4 page lookahead with Off as the conservative existing-installation default, at most one speculative transfer and foreground priority. Visible page demand must not wait behind speculative work. Cancel speculative work outside the new window, on page/session replacement and disposal.
- Request only visible thumbnail cells plus bounded lookahead; a filmstrip must not download/decode the whole chapter to populate itself. Foreground error retry bypasses the affected cache read and updates its thumbnail/request revision.
- Expose real received bytes and optional total from the host path. Unknown totals stay indeterminate. Keep placeholders until drawable readiness, not merely network completion, and preserve fixed image geometry where dimensions are known.
- Add a single per-image success fade using existing component motion, no second chapter-wide fade or repeat fade on memory hits/recomposition. Honor reduced motion and request replacement.
- Keep compressed-byte/dimension/pixel/decode limits. Zoom must not turn every composed page into an original-resolution decode. Very long images require a bounded/tiled decoding design before increasing current safety limits.

Acceptance: lookahead Off makes no explicit speculative request; all active transfer/decode queues and caches remain bounded; visible demand wins; stale/canceled loads cannot change a replacement page; individual retry is recoverable; image-arrival fade does not replay on ordinary scrolling.

### 5B. Persistent preview and single chapter arrows

Owners: `ReaderScreen.kt:ReaderControls`, `ReaderProgressScrubber.kt`; proposed `ReaderPageThumbnails.kt`.

- Show a virtualized thumbnail strip above progress while reader chrome is visible, following Cutmangax's `ReaderPageThumbnails` interaction. Highlight and keep the current page visible; selecting a thumbnail jumps directly without chapter refetch.
- Preserve source page numbering/order. Apply RTL presentation/movement once, not by reversing both models and UI. Mixed text/video units show labeled placeholders rather than bogus image requests.
- Render exactly one rounded bold Previous chapter arrow and one Next chapter arrow at the progress row's sides. Remove the separate page-arrow pair from this row. Disable unavailable chapter actions at boundaries and while a conflicting chapter request is active.
- Keep slider commit-on-release and canceled-drag semantics. Existing drag preview may remain as a focused seek aid, but is no longer the only preview.

Acceptance: preview is available without touching the slider; current thumbnail tracks page scrolling; one-page chapters and first/last chapters remain usable; chapter arrows cannot accidentally jump a page or trigger duplicate chapter requests; chrome-hidden reading is unobstructed.

### 5C. Zoom and gesture ownership

Owners: `ReaderScreen.kt` image page content; proposed `ReaderZoomState.kt` / `ReaderImageGestureSurface.kt`.

- Implement focal-point pinch zoom, double-tap zoom/reset and bounded pan. Define limits and initial scale for fit/width modes; reconcile or reset state on page, viewport, reading mode and fit changes.
- Resolve single-tap chrome toggle versus double tap, long press versus drag, and image pan versus pager/list scrolling. While zoomed, image pan owns movement until an explicitly defined edge handoff; do not switch chapters from incidental panning.
- Add configurable tap zones only after defining actual page navigation behavior. Keep hardware keys and accessibility next/previous-page actions working; tall width-fit images retain vertical exploration.
- Start with safe bounded decoded images; document quality limitations rather than claiming subsampling from the reference Android view has been ported.

Acceptance: pinch does not toggle chrome or seek; double tap does not also execute single tap; long press targets the touched image; zoomed pan stays within defined image bounds; RTL/tall-image behavior has no double reversal or conflicting scroll consumption.

### 5D. Image long-press menu and glass information modal

Owners: app shared reader/action UI, approved image-byte APIs and platform source sets; proposed `ReaderImageActionsSheet.kt`, `ReaderImageInfoDialog.kt`, `ImageExportService`.

- Long press opens Save, Reload, Share and Info for the image under the pointer, not an arbitrary first-visible page. Show meaningful loading/readiness/capability availability and keep errors visible.
- Reload only that original approved image request, invalidate/bypass its stale cache read and update its preview; do not reload the whole chapter.
- Save/share validated original image bytes, never the filmstrip thumbnail or screenshot of the rendered page. Reuse available validated bytes, or perform one bounded approved export fetch if necessary. Use safe filenames and correct MIME type; do not include token-bearing URLs, headers or private file paths.
- Info opens the existing-style portable glass-like modal with page/chapter identity, verified format, original dimensions, byte size when known, load state and redacted diagnostic/source-origin information. Do not invent missing metadata or expose EXIF location/account data by default. Info remains available for failed pages with known fields and error details.
- Android: scoped MediaStore/user-selected destination and a FileProvider content URI with temporary read permission for system share; no broad storage permission as a default.
- iOS: save/export/share through actual platform capabilities and Photos permission only if saving to Photos; no success report after denied/canceled permission.
- Desktop: explicit save destination, capability-aware system sharing or an explicit save alternative.
- Web: download fallback and capability detection for file sharing, transient user-activation handling, bounded Blob/object URL lifetime and cleanup. If preparing bytes loses share activation, offer a second explicit Share action once ready rather than claiming the share succeeded.
- No automatic export or external publication. A user's Save/Share tap starts that one action; menu/info entry alone does not transmit anything.

Acceptance: canceled/failed/unsupported save/share has no false success; exported bytes match the original verified image, not the thumbnail; Info contains no secrets; session replacement cancels work and releases temporary files/URLs.

### 5E. Reading-mode onboarding and help

Owners: existing reader settings store plus host-owned onboarding preferences; proposed `ReaderGuideOverlay.kt` / guide sheet.

- Add first-use guide after reader settings restore and the reader is active. Show the available continuous/paged and direction modes, a small mode-aware gesture diagram, thumbnail seek, chapter arrows, zoom and long-press actions.
- Offer explicit Continue/Dismiss and a reader Help entrance that reopens the guide. Persist completion/version separately from plugin KV and saved reading position. Consider explaining a newly introduced gesture when guide version changes rather than replaying the entire guide every entry.
- Diagram and labels use the real selected mode/direction. Do not blindly copy Cutmangax's two-second auto-dismiss when it prevents users reading the guidance or using accessibility.

Acceptance: first eligible entry displays it once; Help reliably reopens it; dismissed completion survives restart; persistence failure is reported; the guide never blocks chapter recovery or describes gestures that are not implemented.

## Phase 6 — Lightweight novel reader and durable resume (requirements 15, selected part of 11)

Owners: SDK text/image content model as needed; core chapter preparation/position persistence; app text measurement/rendering. Proposed `NovelReaderScreen.kt`, `NovelPageLayout.kt`, `NovelReadingPosition` / `ReadingProgressRepository`.

- Extract manga/image and novel/text rendering from the large shared reader screen without creating new feature Gradle modules. Reuse shared chrome, chapter navigation, theme/fonts, settings, errors and route lifetime.
- Start with existing portable text/image chapter units. Normalize paragraph structure and preserve source order/inline image positions. If providers supply HTML, EPUB, ruby or unsupported structured content, design and validate an explicit portable model/import contract first; do not render arbitrary provider HTML/JavaScript or import Hoshi's Android WebView into commonMain.
- Implement real viewport-sized text pagination using actual Compose text measurement, font revision/weight/size, line height, paragraph spacing, margins, safe content dimensions and inline-image geometry. Core owns content/anchors; app owns layout measurements. Do not keep scrollable arbitrary text chunks and label them true pages.
- Cache pagination by content revision plus layout/font inputs. Cancel obsolete calculations, bound chapter/layout memory and avoid blocking interaction by measuring an entire book. Font/image/viewport changes repaginate only affected content while preserving the logical reading anchor.
- Preserve position as qualified work/chapter plus text-block/character anchor and, for manga, page identity/offset. Do not persist only a layout-dependent page number or raw query-bearing image URL. Save resume state through a small host-owned repository with bounded retention, commit/error behavior and explicit scope; this implements resume only, not a bookshelf/history/download system.
- Provide continuous and paged text, chapter table of contents, page/chapter progress, go-to position, readable paragraph/font settings and text selection/copy where supported. Keep image pages in novels readable with their existing image actions.
- Reuse Hoshi's distinction between load position and displayed position and its layout-dependent page measurement approach as design references, but implement portable Compose behavior independently.

Acceptance: paged text fits the viewport without internal chunk scrolling; font/size/line-height/rotation/window changes preserve the logical sentence position; blank/very long paragraphs and inline images do not disappear or split incorrectly; restart resumes the correct qualified work/chapter; missing/changed chapters recover explicitly; storage failure does not claim progress was saved.

## Phase 7 — Functional image settings, home filtering and additional reader effects

### 7A. Functional Images settings (requirement 18)

Owners: `SettingsScreen.kt`, image loader/session/coordinator, reader settings/search index, typed preferences and platform capability adapters.

- Replace explanatory-only rows with real controls for bounded reader image lookahead (Off/2/4), default image fit, page-load animation enabled/disabled, thumbnail-preview visibility, image memory-cache budget and Clear image memory cache. Initial cache budget is the existing 32 MiB; define conservative supported choices and update the actual loader, not just a label.
- Reuse existing catalogue cover lookahead/display settings separately; label catalogue covers and reader pages clearly so one control does not unexpectedly fetch remote catalogue pages.
- Keep retry explicit per image. If an automatic retry setting is later included, specify a finite count/backoff and exclusions for policy, auth, format and size errors; do not create infinite background retry loops.
- Show measured current memory-cache usage only if the loader exposes it. Clearing cache must release the relevant cache entries without clearing sources, installed plugins, accounts, font files or saved reading position.
- Existing compressed-byte/pixel/dimension/security limits stay enforced and informational; they are not unlimited user sliders. Formats, diagnostics and platform limits can remain concise explanations below the functional controls.
- Do not offer “clear image disk cache” while disk cache is disabled. Persistent disk caching requires a separately specified capacity/eviction/privacy design; it is not automatically introduced by an image-settings page.

Acceptance: each enabled control changes the named behavior and persists where promised; unsupported platform actions are absent or explicitly explained; cache clear changes actual cache state and preserves unrelated data; lookup/search reaches each new control.

### 7B. Remove duplicate kind selection; preserve remembered kind (requirements 16, 17)

- Remove the `browse.kind` setting row, search item and associated navigation copy. Keep the home selector and any intentional source-catalogue selector.
- Preserve `selectedKind` field 2, MANGA default, repository restore, optimistic `pendingKind` display and failed-save rollback.
- If the observed restart does not restore the chosen kind, trace startup/persistence against actual platform storage and ensure no later initialization resets it. Do not add a second “last kind” field.

Acceptance: a fresh installation defaults to manga; changing kind and restarting restores it; failed writes retain/restore the last committed kind; the deleted setting no longer appears in settings search.

### 7C. Selected Mihon-inspired remaining effects (requirement 11)

Implement only features with a concrete reader action and platform support, in this order after the earlier phases:

1. Chapter picker and explicit first/last-page chapter-boundary presentation, with nonduplicated next/previous loading and retained current content on failure.
2. Per-work reading mode/fit override and first-page-alone/double-page spread for sufficiently wide viewports. Keep original page identity/order and correct odd-page/RTL behavior; do not merge/export page bytes to simulate a spread.
3. Webtoon page spacing and optional edge crop, with reversible settings and no destructive modification of original images. Brightness/color-filter controls must be visually distinct from app theme mode and explain their scope.
4. Capability-gated keep-screen-on, Android orientation/volume-key page navigation and temporary reader brightness. Restore prior platform state on exit/disposal; avoid system-wide persistent brightness changes.

Persistent resume is included in Phase 6. Offline chapter downloads, complete library/history, synchronization, TTS/dictionary, GPU/WebGPU partial rendering and video playback remain separate work. Do not claim frame-rate improvements or subsampling support without implementation and requested measurement.

## Reference map and licence constraints

Reference paths are relative to the supplied sibling repositories. These point to inspected interaction sources, not permission to copy code or confirmation of runtime behavior.

| Repository | Reference files/symbols | Use |
| --- | --- | --- |
| `cutmangax-source` | `module_book/src/main/kotlin/com/crow/module_book/reader/chrome/ReaderBottomBar.kt`: `ReaderBottomBar`, `ReaderPageThumbnails` | Chrome-visible virtualized thumbnails, current-page tracking and RTL presentation |
| `cutmangax-source` | `ui/view/comic/reader/ReaderGestureTipsView.kt`; `ui/view/comic/reader/DoublePageImageView.kt`; `ui/adapter/comic/reader/ComicViewHolderMangaX.kt` under the same `module_book/.../com/crow/module_book/` prefix | Mode-aware help, focal pinch/double tap/bounded pan, real percentage/received-byte loading until drawable readiness |
| `mihon` | `app/src/main/java/eu/kanade/presentation/manga/components/MangaInfoHeader.kt`: `ExpandableMangaDescription`, `MangaSummary` | Measured description height, collapsed fade and animated caret |
| `mihon` | `app/src/main/java/eu/kanade/presentation/reader/components/ChapterNavigator.kt`; `ReaderPageActionsDialog.kt`; `eu/kanade/tachiyomi/ui/reader/loader/HttpPageLoader.kt` under `app/src/main/java/` | Separate chapter controls, readiness-gated save/share and foreground-first deduplicated page queues |
| `mihon` | `app/src/main/java/eu/kanade/tachiyomi/ui/reader/setting/ReaderSettingsViewModel.kt`; `viewer/ReaderPageImageView.kt` under the reader package | Persisted first-use navigation help and bounded zoom/readiness behavior |
| `Hoshi-Reader-Android` | `app/src/main/java/moe/antimony/hoshi/features/reader/ReaderPageMeasurer.kt`, `ReaderPageMeasurementScheduler.kt`, `ReaderPositionState.kt`, `ReaderContentStyles.kt` | Layout-dependent novel pagination, stale document-token rejection, load/display position distinction and text styling; its implementation is Android WebView, not portable Compose |
| `animeko` | `app/shared/ui-subject/src/commonMain/kotlin/ui/subject/details/components/SubjectDetailsHeader.kt`, `SubjectDetailsPage.kt` in the details package | Shared page/header composition and cover behavior as a comparison. Some title/shared-element snippets are commented out; do not cite them as functioning motion |
| `ImageToolbox` | `feature/settings/.../presentation/SettingsContent.kt`; `core/domain/.../image/model/ImageInfo.kt`; `core/data/.../image/AndroidShareProvider.kt` | Functional settings organization, actual image metadata and content-URI share handling rather than a descriptive settings list |

Licence files inspected: evilo MIT; Cutmangax, Mihon and ImageToolbox root Apache-2.0; Hoshi GPL-3.0; Animeko AGPL-3.0. Individual files/dependencies can have different notices. The recommended approach independently implements behavior in evilo. Do not copy GPL/AGPL implementation into the MIT host without a separately reviewed licensing decision. Any permitted Apache-derived code/assets must retain the applicable source/copyright/licence/NOTICE requirements and be represented in app licence metadata. No reference repository is modified by this plan.

## Requirement-to-phase checklist

| Original item | Planned deliverable |
| --- | --- |
| 1 | Diagnose and narrowly repair font catalogue/file URL policy, retaining verification — 1A |
| 2 | Enter/return motion and genuine shared cover endpoints — 2A |
| 3 | Full open-source library page — 2E |
| 4 | Mihon-style animated description expansion — 3C |
| 5 | Persistent chrome-visible manga previews and one bold rounded arrow per chapter direction — 1B, 5B |
| 6 | Cover-only rounded card, weak shimmer, centered loading and truthful transfer progress — 3A, 5A |
| 7 | Full app icon family with rounded heavy/filled shapes — 1B |
| 8 | Reading-mode/gesture onboarding and replayable help — 5E |
| 9 | Bounded page loading, zoom, image Save/Reload/Share/Info and per-image fade — 5A–5D |
| 11 | Source comparison plus chapter boundaries, per-work modes/spreads, crop/spacing and platform controls — 5, 6, 7C |
| 12 | Active text-field IME, matching status/search surface, in-field Search + Close and keyboard submit — 2B |
| 13 | Independent search state, idempotent submit, animated colorful scoped histories and per-chip Close — 2B, 3B |
| 14 | Portable host-rendered filter/access schema, host negotiation and SDK/template/fixture/provider adaptation — 4 |
| 15 | Portable novel reader with true text pagination and logical position — 6 |
| 16 | Remove duplicate content-kind setting — 7B |
| 17 | Preserve existing remembered kind and manga default; cover restart/failure paths — 7B |
| 18 | Functional image controls backed by loader/reader behavior — 7A |
| 19 | Opaque theme list in a bottom sheet, no floating Back — 2D |
| 20 | Appearance landing with theme/mode and fonts entrances — 2D |
| 21 | Independent settings-search destination and retained settings state — 2C |
| 22 | Cover/text spacing 4dp and two-/three-column grid gaps 8dp — 1B, 3A |

The original request has no item 10; this checklist intentionally preserves its numbering.

## Verification plan — not executed

### Regression sources to add or extend during implementation

- Core font policy/store tests: initial versus redirected manifest/file rejection, approved exact chains, unknown hosts/queries, mirror fallback, limits, cancellation, signed-cache retention and unchanged applied font.
- Route/state tests: catalogue/search independent results and scroll ownership, repeated same-query submit, filter revision, detail return origin, stale append/callback rejection, rapid/canceled Back and preserved sessions.
- SDK/fixture tests: schema bounds/defaults/dependencies, immutable apply/cancel/reset, required/optional negotiation, old plugins/legacy manga adapter, signed descriptor mismatch and origin/account credential isolation.
- Image/reader tests: bounded priority queues/deduplication/cancellation, real/unknown transfer totals, retry revision, preview virtualization, first/last chapters, RTL, zoom ownership and save/share capability/error behavior.
- Novel tests: viewport/font-sensitive pagination, logical-anchor preservation, mixed images, missing/changed chapters and resume persistence/failure.
- Existing app source coverage to extend: `EviloMotionTest`, `EviloTransitionPayloadTest`, `HomeTransitionKeyTest`, `EviloSearchEditorTest`, `MediaRouteStateTest`, image-loader/decoder tests and metadata/loading UI scenes. Add focus/IME/inset/history/palette-sheet/library-route semantics coverage without claiming headless tests establish Android system-bar rendering.
- Preference compatibility tests: decode historical fields unchanged; new IDs have bounded values; selected kind, existing fonts/appearance, catalogue display overrides and plugin KV remain intact.

### End-to-end acceptance after separately requested app/device execution

1. Open a plugin, work detail/chapter list, reader, search, settings category and libraries; return through toolbar/system/Escape where supported. Observe exactly one enter/return animation and unchanged originating scroll.
2. Open matching visible catalogue/detail cover endpoints, offscreen endpoint and changed cover URL; confirm shared bounds only where valid and ordinary motion otherwise. Repeat with reduced motion and rapid Back.
3. Open work and settings search; confirm active IME, consistent status/search background, one search submit, no catalogue/settings reset and correct results → detail → results Back. Delete history chips while layouts reflow.
4. Compare two-/three-column cards and large-font/short-window layouts; inspect cover-only geometry, 4dp text gaps, 8dp item gaps, shimmer/indicator and cache-hit behavior.
5. Enter manga reader, show idle thumbnails, jump/drag/cancel, switch chapters, change direction/fit, pinch/double tap/pan/long press, retry one image, inspect Info and explicitly save/share a test image. Exercise denied/canceled/unsupported export paths.
6. Enter novel reader, change font/size/margins and viewport, reopen work after restart, and confirm sentence-anchor resume rather than old layout-page number.
7. Exercise legacy, schema-enabled, required-unsupported and invalid fixture plugins; edit/cancel/reset/apply filters; simulate account states without real secrets; confirm unapproved origins cannot receive credentials.
8. Open theme-list sheet and libraries, use normal dismissal/Back, select a scheme and confirm all sheet entries are opaque. Clear only image memory cache, change real controls and restart with a remembered non-manga kind.
9. Validate Android/iOS/desktop/web-specific exports, insets, secure credentials and capabilities only on requested platforms. Browser CORS/mixed-content and platform permission limitations remain visible.

### Manual commands for later explicit authorization

These commands are suggestions from `README.md`, not commands run during planning. Select only the requested operation; one operation does not authorize the others.

```sh
# Standalone SDK protocol/model tests, from evilo-library
./gradlew :jvmTest

# Host controller/storage/runtime tests, from evilo
./gradlew :evilo-core:jvmTest

# App image/UI regression tests, from evilo
./gradlew :evilo-app:jvmTest

# Desktop runtime, only if requested
./gradlew :evilo-desktop:run

# Android APK, only if requested and SDK/JDK/public key are available
./gradlew :evilo-android:assembleDebug

# Browser targets, separately requested
./gradlew :evilo-web:wasmJsBrowserDistribution
./gradlew :evilo-web:jsBrowserDistribution

# iOS simulator framework, separately requested on macOS/Xcode
./gradlew :evilo-app:linkDebugFrameworkIosSimulatorArm64
```

App compilation requires the already provisioned official public key described in README. Do not generate a key as an automatic prerequisite. Provider build/export commands must be taken from each provider's own current README. Do not sign/publish packages, install APKs or launch additional targets as an indirect validation step.

## Completion conditions

- Planning deliverable: the English plan was exported to both requested `PLAN.md` destinations. Both include the same implementation-authorization note; phase source status and later evidence are recorded separately in `docs/plan-implementation-2026-11-24.md`. The later explicitly requested SDK 2.0.1 publication and public artifacts are confirmed. The user's 2026-11-25 Android build completed SDK resolution/core compilation but failed app compilation; its two blocking source calls were corrected without a post-fix build. Runtime acceptance is not claimed.
- Future implementation: every original requirement has a named code owner, committed-state behavior, error/cancel behavior and acceptance evidence. Existing implementation and newly added regression sources are recorded separately from executed tests/runtime observations.
- Release completion, if later requested: SDK/provider/app versions and exported metadata match actual artifacts; signatures, hashes and publishing results are observed rather than inferred from source changes.
