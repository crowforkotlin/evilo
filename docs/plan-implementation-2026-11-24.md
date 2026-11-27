# PLAN implementation record — 2026-11-24

This records source changes requested by “按 PLAN.md 开始实现，完成所有阶段” and the later explicit request to repair Gitee font downloads, publish the SDK and fix compilation blockers. Existing uncommitted host/provider changes were preserved. Reference repositories were not modified and reference behavior was implemented independently. Source implementation, authorized HTTP observations and SDK publication results are distinguished below. The user subsequently supplied an Android build log on 2026-11-25: SDK resolution and core compilation completed, but app compilation failed. The assistant has not run host builds or device acceptance.

## Phase status

| Phase | Source implementation | Remaining evidence or restriction |
| --- | --- | --- |
| 1A — font rejection | Fixed redirect resolution so old signed query values are not inherited; generic `evilo` user agent; exact selected Gitee release/attachment/CDN rules; duplicate/empty signed-query rejection; typed redacted diagnostics and previous catalog/applied revision retained | Authorized live HTTP inspection obtained all four fonts with exact locked sizes/SHA-256. The observed current redirects already pass the inspected policy. The installed-app rejection is not reproduced or attributed to that policy; app revision/typed failure remains unknown. Browser CDN responses lack CORS approval |
| 1B — visual rules | Shared fuller rounded icons, single chapter/theme arrows, cover/title and title/author 4dp, grid 8dp | Rendered legibility and all device theme states unverified |
| 2 — routes | Typed settings-search/Libraries/THEMING routes; catalogue/search list snapshots and stable keys; matching cover endpoints; work-qualified reader save keys; opaque theme sheet with hide-before-selection | Focus, system bars, shared motion, rapid/canceled Back and platform composition behavior unverified |
| 3 — catalogue/history/description | Rounded cover only; metadata outside; real transfer state plus weak shimmer/central loading; independent internal history Close and retained reflow; measured selectable three-line description expansion | No screenshots or runtime observations |
| 4 — SDK/configuration/access | Protocol 1.1 additive typed schema, bounded values/dependencies, explicit LOCAL metadata binding, draft/Reset/Cancel/Apply, provider query identity, capability/host-floor negotiation, session-only exact-destination credential grants and requirement-specific clearing | SDK 2.0.1 release CI succeeded: portable tests, staging and automatic Central upload. Root POM/module and Android/JVM target modules now return HTTP 200 from Maven Central, with version 2.0.1 and the expected target variants. Real provider login/challenge/dynamic options and persistent secure storage are unavailable, not advertised |
| 5 — manga/images/help | Lazy pages, virtualized chrome-visible thumbnails, one chapter-arrow pair, bounded Off/2/4 lookahead, request-revision retries, pinch/double-tap/bounded pan, original-byte actions and redacted glass-style Info, versioned guide/Help | Bounded bitmap zoom is not tiled/subsampled decoding. Platform export/gesture behavior unverified |
| 6 — novel/resume | Actual viewport text measurement with cancellable 8192 UTF-16 windows, source limits, continuous/paged text, logical-character anchors, chapter picker, qualified bounded durable resume and errors | SDK order remains text → streams → images, no inline-image anchors. No EPUB/HTML/TTS/dictionary/complete bookshelf. Actual restart/repagination behavior unverified |
| 7 — settings/effects | Real cache/preview/fade/lookahead controls; old selected-kind field/default retained and duplicate UI removed; work-local mode/direction/fit, wide image spreads, reversible crop/spacing and capability-gated native effects | Native restore/wake-lock/volume/brightness and historical preference decoding tests were not executed |

## Main code owners

- `evilo-core/.../feature/reader/MediaBrowserController.kt` / `MediaBrowserState.kt`: separate catalogue/search snapshots, draft/submission identity, exact failed-page Retry, replacement result retention, late-operation cancellation, originating-list Back and retained failed chapter switches.
- `evilo-core/.../app/AppPluginController.kt`: reference-counted mounted-session views preserve ordinary outgoing pages until disposal; uninstall/source-disable/removal and shutdown force close. No fixed animation delay is used for ownership.
- `evilo-app/.../feature/reader/MediaBrowserScreen.kt`: active focus/Back ownership, stable list/work/chapter keys, settings and account recovery, source-qualified resume and matching cover transitions. The original session remains the registration identity; a retained closeable view serves browser operations/images and releases after controller disposal.
- `MediaCatalogScreen.kt`, `MediaCatalogControls.kt`, `PluginFilterSheet.kt`, `PluginAccessNotice.kt`: dedicated search editor, no redundant external Search, local/provider controls, credential approval labels and explicit revoke/Retry. Host acceptance of a session token is not provider login verification.
- `ReaderScreen.kt`, `ReaderImageLayout.kt`, `ReaderPageThumbnails.kt`, `ReaderImageGestureSurface.kt`, `ReaderProgressScrubber.kt`: source unit identity through spreads/seek, touched-page actions, finite focal zoom, canceled-drag handling, bounded thumbnails and reader requests.
- `NovelPageLayout.kt` / `NovelReaderContent.kt`: viewport text geometry and logical anchor retention. `ReaderReadingProgress.kt` / `ReaderExperienceStore.kt`: at most 100 qualified positions and work overrides, debounced committed persistence, shutdown drain and versioned guide.
- `ReaderSettingsSheet.kt` / platform `ReaderPlatformEffects` actuals: global controls separate from work-local values; only actual platform capabilities are shown. Apply/restore errors are localized.
- `EviloImages.kt`, `ImageTransfers.kt`, `EviloAsyncImage.kt`, `ReaderPageLookahead.kt`: approved requests, real received/optional-total bytes, shared original transfer leases, three foreground slots/one speculative slot, bounded admitted transfers/metadata/decode, cache budget and session cleanup. No disk cache or whole-chapter original-byte cache.
- `ImageExportService` actuals, `ReaderImageActionsSheet.kt` / `ReaderImageInfoDialog.kt`: menu entry does not fetch/export. A first explicit preparation tap validates original bytes; a second explicit action starts platform save/share. Info omits credentials/query/path/EXIF fields. Original export bytes retain their embedded metadata, disclosed to the user.
- `PluginHomeState.kt`, `PluginHomeStore.kt`, `PluginHomeScreen.kt`, settings search/appearance/libraries files: independent typed destinations and saved category occurrence keys; generated packaged dependency metadata, not runtime metadata fetching.
- `EviloPreferences.kt` / repository: new fields 23 image settings, 24 guide, 25 positions, 26 work overrides; fields 1–22 and selected kind field 2 preserved. Environment/DI initialize and close stores with actual persistence owners.

`...` denotes the module `src/commonMain/kotlin/crow/evilo` prefix. Platform adapters stay in existing source sets, not duplicated launcher feature pages.

## SDK and related repository source changes

- `evilo-library`: artifact input 2.0.1, protocol 1.1; existing synchronous service methods and operation enum cases unchanged. Optional unknown controls are omitted; required unsupported controls/features reject. Required configuration features declare host floor 2. Host version code is 2, version name unchanged.
- `evilo-plugin-template`: typed provider-neutral form plus explicitly bound local edition metadata; next source version 1.0.1/code 2.
- `evilo-plugin-copymanga`: supported existing page-size `limit` only, anonymous catalogue/search defaults unchanged; next source version 1.0.2/code 3.
- `evilo-plugin-hotmanga`: independent existing `limit` adaptation, anonymous flags/defaults unchanged; next source version 1.0.1/code 2.
- `evilo-local-source`: opt-in legacy/valid/empty/invalid/required-unsupported/mock-access configuration fixtures, explicit parity metadata and generator/test source changes.

No provider category/login API was invented from returned tags or anonymous flags. Installed old binaries do not acquire forms because source changed. No package, signature, digest, catalogue publication or successful account result was fabricated.

Consumers pin SDK 2.0.1. The later explicit publication request created SDK branch `release/sdk-2.0.1`, commit `1df882a` and tag `library-v2.0.1`. SDK `main` was not merged; host/provider changes were not committed. Existing publishing workflow run [45371675080](https://github.com/crowforkotlin/evilo-library/actions/runs/45371675080) completed successfully, including portable tests, staging and upload. Central deployment `da2e2b96-168e-4382-a26a-dfdff0d7b129` entered publishing. Public propagation initially returned 404; subsequently the root POM/module and Android/JVM target modules returned HTTP 200 at `repo.maven.apache.org`, declaring `io.github.crowforkotlin.evilo:evilo-library:2.0.1` and the expected target variants. SDK publication and public metadata availability are confirmed. The Android runtime AAR (289,513 bytes) and JVM runtime JAR (305,993 bytes) also returned HTTP 200. The user's subsequent 2026-11-25 Android log confirms SDK resolution and core compilation completed, followed by app compiler errors described below. The assistant has not rerun compilation; Maven Local substitution was not silently enabled.

## Platform export limits

- Android API 29+: scoped MediaStore Save and FileProvider Share. API 24–28: Save absent, Share available.
- Desktop: explicit file chooser Save; Share absent.
- iOS: Files/system chooser presentation; not a claimed Photos save or completion after presentation.
- Browser: download fallback and file-share feature detection; final explicit tap preserves activation, temporary object URLs cleaned. CORS/mixed-content limitations remain.

Presented/canceled/unsupported/failed outcomes are separate from completed. No automatic image export occurred. The SDK release was published only under the later explicit publication request; no provider package/catalogue publication occurred.

## Regression sources, not executed

New/extended source coverage includes SDK schema negotiation/bounds/local bindings; catalog/signed descriptor compatibility; credential origin/method/path isolation, expiration and redaction; independent search/retry/filter/late callback/Back state; chapter-switch retention; history/icon/4dp/8dp tokens; image progress/dedup/lookahead/cache/export filename limits; novel measured layout/logical anchors; durable guide/progress errors; kind restore and settings-search category returns; work-qualified reader keys/spreads/finite focal zoom.

Source integration additionally corrected all-up pointer centroid NaN, simultaneous pan/zoom focal math, work/chapter save-key collisions, delayed novel resume activation, disabled dependency drafts/range step values, filter-sheet dismissal races, native error reporting, and outgoing session lifetime. These are source corrections, not executed acceptance results.

Host tests/builds, type checks, linters, formatters, device commands, screenshots and application launches were not run. The later authorized SDK publishing workflow ran portable tests, staging, signing and Central upload successfully; it is not evidence that the host compiles. Authorized HTTP inspection downloaded the four Gitee fonts and compared locked byte sizes/SHA-256. Source inspection additionally fixed the `AppPluginController.disposeSession` Unit return type, missing required `EviloEmptyState.action` arguments in the initial search and empty libraries pages, and malformed embedded JavaScript wake-lock declarations in both JS/Wasm actuals. Cached Material3 1.12.0-alpha03 and Coil 3.6.3 sources confirm the indicator and crossfade API signatures used by the current UI. `Material3ExpressiveApi` is a library annotation without `RequiresOptIn`, so its unnecessary `@OptIn` and import were removed from `EviloAsyncImage`; it was not blindly renamed to the experimental annotation.

## User-supplied Android build — 2026-11-25

The user ran `./gradlew :evilo-android:assembleDebug` and supplied its output. This is user-provided build evidence, not an assistant-executed command.

- SDK 2.0.1 resolved; the previous missing-SDK/runtime-classpath failure did not recur.
- `:evilo-core:compileAndroidMain` completed with warnings.
- `:evilo-app:compileAndroidMain` failed with `ReaderImageActionsSheet.kt:52:63 No value passed for parameter 'url'` and `EviloAsyncImage.kt:133:201 Unresolved reference 'Zero'`.
- Overall result: `BUILD FAILED in 1m 57s`; `83 actionable tasks: 65 executed, 18 up-to-date`. The configuration-cache entry was stored.

Source corrections after that log:

- `ReaderImageActionsSheet.kt`: pass the approved request model's optional URL into `imageFailure`; the helper retains only a redacted origin, never a query or private path.
- `EviloAsyncImage.kt`: replace the nonexistent `Dp.Zero` with `0.dp` and import `dp`.
- `AppPluginController.kt`: remove the redundant `Unit` expression reported unused while keeping the explicit `disposeSession(...): Unit` return type.

No build was run after these corrections. Android compilation success and APK availability are not established. Remaining native-target, SDK XML and data-class copy warnings are not the two blocking app errors above.

## Search keyboard / rapid system Back — 2026-11-25

The user reported that system Back dismisses the search keyboard, but another Back before the app bar returns exits to the launcher instead of returning to the preceding page. They also requested stationary app bars during search.

Source inspection found that home page, browser root, nested media and native root callback enablement all depended on `!imeVisible`. The same value hid home/media app bars. When Android has dismissed IME but composition still observes its previous visibility, an owned page can have no enabled application Back callback; Android's unhandled-Back fallback can then leave the Activity. `EviloBackTransitionState.awaitIdle()` waits for ordinary page transitions, not app-bar animation. This explains a concrete callback-registration gap; no device reproduction or post-fix runtime result was obtained.

Source changes:

- `PluginHomeScreen.kt` and `MediaBrowserScreen.kt`: keep page/browser Back handlers and completed-return actions enabled according to active route and overlay ownership, independent of IME visibility. Android retains keyboard-first system dismissal; a subsequent Back can reach the page even before the hide/inset update. Toolbar Back/Close can return with IME open. Completed returns clear search focus and request keyboard hide; canceled predictive gestures do not dispatch those actions. Parent browser versus nested media ownership and route/session checks remain unchanged.
- Home and media browsing/search app bars retain normal height, position, status surface and elevation. Removed IME-controlled app-bar visibility animation, not page transition animation. Compact navigation and reader-specific chrome retain their existing IME visibility rules.
- `EviloRootBack.kt`: native root callback no longer unregisters because of IME visibility. Navigation/keyboard/foreground changes still reset the exit prompt; first-root-Back prompt and second native Back-to-home behavior remain.
- Added JVM scene sources for a completed search return while keyboard-hide visibility is stale and search entry is unfinished, toolbar search return, native root registration across IME changes, and non-root suppression of the native exit callback. These exercise shared Compose state, not Android IME priority or launcher behavior. Existing cancellation/duplicate/session-ownership sources remain.
- Updated design-system and architecture rules to describe stationary app bars and IME-independent Back registration.

Builds, tests and device acceptance were not run for this change. Manual Android acceptance remains: open work/settings/source search, dismiss IME with system Back, immediately Back again, verify the preceding app page is shown without waiting for a bar animation; repeat with toolbar Back, canceled gestures, an unfinished page enter and actual home root exit.

## User-requested UI and persistence corrections — 2026-11-25

The subsequent report requested non-modal reader-mode hints, toolbar settings search, borderless colorful history capsules, source-only filters, richer actual work metadata, working theme persistence, simpler plugin/source and font copy, matching footer/system-bar color, monochrome defaults, grouped font/image settings, rounded heavy outline gears, normal animated cover progress and automatic plus manual cover retry.

Implemented source changes:

- `ReaderSettings.kt` / `ReaderReadingProgress.kt`: added `@EncodeDefault(NEVER)` to nullable default brightness, image anchor and partial work layout/direction/fit fields. The existing Protobuf `encodeDefaults=true` attempted to encode optional null and could fail any preference write, including palette/guide changes. Non-null values, historical field numbers and historical default encoding remain intact. Regression sources use the production codec, not just an in-memory repository.
- `AppearanceSettings.kt`, `EviloPreferencesCodec.fresh()` and `AppStorage.kt`: fresh storage/preview defaults to Monochrome. Existing explicit theme selections and historical absent field 10 still decode unchanged; no destructive preference reset or silent conversion of a chosen Teal preset.
- `ReaderGuideOverlay.kt` / `ReaderScreen.kt`: first-use, reading layout/direction changes and Help use a transient non-modal reader-area Canvas, dismissed locally after three seconds. Browser-owned guide state survives chapter composition changes independently of failed persistence. It describes actual swipe/scroll and tap-for-controls gestures, not nonexistent configurable page-turn tap zones. Settings/access sheets defer the changed-mode hint until they close. No modal completion-error reopening.
- Settings root uses a standalone app-bar Search icon; the in-content entrance is removed. Search result/history ownership remains. Capsules use CircleShape, no border, six stable light/dark color pairs independent of monochrome theme accents, and separate pick/remove actions.
- Fonts and Images use shared opaque rounded settings groups. Font publishing/source/public-key/global-scope essays are removed from user UI; verification remains. Initial sync and pull-to-refresh replace a permanent refresh control. Trailing rounded Download/update/Retry/Cancel/Apply actions preserve the verified saved revision. Image controls continue changing the actual stores/cache. Plugins settings omit per-source check dates/names, counts/list summaries and the redundant installed-plugin-list shortcut; Sources and source refresh remain, and installed Browse functionality is unchanged.
- Catalogue removes unconditional local Filter buttons/floating Tune. Source filters appear only for supported declared provider fields; no-filter providers do not display a misleading control. Existing compatibility/local projection state remains.
- Shared covers explicitly use the media page visibility scope and session/source/work/URL/list-origin keys, avoiding catalog/search collisions. Matching visible endpoints still use real shared bounds; offscreen/changed artwork uses ordinary motion. Details render actual tags and allowlisted CopyManga/HotManga metadata names/values, excluding raw account/URL/opaque JSON data. Loaded chapter count is shown only when known; no provider total is invented. Description expand/collapse uses `indication=null`.
- Plugin detail app-bar actions are icons rather than Check updates/Cancel text buttons. Pull-to-refresh remains the source update mechanism. The full-width footer paints its own navigation inset; Browse is trailing/right where actions fit horizontally.
- `EviloIcons.kt` and project skill: all settings gears share one hollow heavy rounded Outline vector, no solid fill. Project instructions now require full uniform line weight, rounded joins/turns/endpoints and simple recognizable geometry.
- `EviloAsyncImage.kt`: normal round-ended circular indicators replace waves. Measured byte progress and displayed percentage animate to reported targets; unknown totals stay indeterminate. Narrow covers prioritize Retry over Info. Active covers automatically retry typed network or HTTP 408/5xx failures at most twice per mounted identity (750/1500ms), retain manual Retry, and do not automatically repeat policy/authentication/missing-resource/429/format/limit failures or reader image loads.

Source regressions cover nullable Protobuf round-trips (including zero/first-enum values), fresh versus historical themes, monochrome colors, hollow gears, bounded retry/classification, font-action choices, image usage labels, capsule color stability/readability, guide lifetime/mode changes and cover-origin/metadata cases. None were executed. No build, test, formatter, validator, device launch, screenshot or provider publication ran for this request. Runtime rendering, shared cover visibility, system bars and actual storage writes remain unverified.

## Follow-up presentation and download corrections — 2026-11-25

The next user report rejected the filled/oversized icon changes, requested matching settings cards, smaller cover loading, one black/white Default palette, a visible theme mask, live settings search, copied history text flights, shared clipped text replacements, cached reader previews, translucent reader sheets and configurable richer work headers.

- `EviloIcons.kt`: restored the original ordinary 2.2-unit rounded outlines, retained newly required action names, and replaced the generated eight-tooth gear with one hollow six-tooth 2.8-unit reference-based outline. Project skill and design rules now describe this revision.
- `ReaderScreen.kt` removes app-bar Help; first-use/mode/direction Canvas hints still auto-dismiss after three seconds. Hint copy no longer advertises the removed button. Reader settings/actions/chapter sheets use translucent surfaces and lighter scrims.
- `FontSettingsSection.kt` / `ImageSettingsSection.kt` use the same `EviloSettingsGroup` card border/surface/radius/heading as the appearance page. Font trailing actions remain; no pull instruction row or publishing essay is added. Cache usage and font status/progress use shared text replacement.
- `EviloAsyncImage.kt`: cover indicator is 24dp with a 2dp normal circular stroke, not 48dp; byte progress stays reported/animated and manual/finite retry is retained.
- Default replaces separate Black/White choices. Their historical serialized indices remain decodable and render/select as Default; other presets remain. App bars/status surfaces use `surface` (white in light Default) with the existing 3dp shadow. `EviloThemeRevealHost` requests an actual old draw before capture, alternates retained/live display lists and waits for the committed theme draw before its circular mask; failed readback can use the retained drawing rather than silently dropping the reveal. Runtime appearance remains unverified.
- `EviloAnimatedText.kt` centralizes String/AnnotatedString clip + 4dp slide + crossfade, current-value semantics, identity and reduced motion. Shared controls, cache/font values, reader progress and color-slider values reuse it. Editors, selectable full text and novel bodies remain direct. `EviloEllipsisText` / `EviloFullTextTooltip` replace long-press full-text dialogs with a selectable translucent floating popup.
- History label flights copy the measured text without hiding the source capsule; widths follow intrinsic text size, with independent 48dp Close targets. Settings search filters the current draft while typing and removes enter-then-search instructions.
- Both reader preview paths previously disabled memory caching. They now share a bounded 240x360 FIT-decoded center-crop cache variant keyed by retry revision. The approved loader can reuse a cached full-page bitmap only with the same session/URL/headers/retry generation and repeated approval/dimension checks. No original-byte retention or disk cache was added; evicted/uncached pages still fetch, and very tall-strip previews may be soft. Preview cards have no border/shadow and use a subtle lower gradient plus page labels.
- Work details default to a full-width 224–360dp cover/gradient/two-line title and optionally use a 104dp compact cover with vertically centered title/authors/source. Details gear opens the same grouped display settings; nested catalog field 4 persists header mode globally or by source-qualified installation. Actual aliases are parsed/deduplicated without splitting JSON-array title punctuation; safe date/popularity/status/chapter metadata uses uniform-color small capsules distinct from genre/type tags. Shared cover identity and ordinary returns are retained.
- Font source inspection found a timeout mismatch: store allowed 120 seconds per mirror, but transport/Ktor ended valid slow transfers after 30 seconds. Font-only deadlines now use 120 seconds total, 30 seconds connect and 60 seconds idle, separating total, connect and idle deadlines. HTTP status/timeout and decode/file/preference failure steps remain safely distinguishable. Explicit retry can verify/re-register saved bytes after an interrupted preference commit, without redownloading valid bytes. HTTPS/address/signature/hash/size restrictions are unchanged. This defect is fixed in source; the installed application's actual failure was not reproduced.

Regression sources were extended for approved full-page preview reuse/retry isolation, historical Black/White rendering, alias array deduplication and header-mode preference round-trip, plus font timeout and saved-file recovery. No builds, tests, formatters, checkers, network probes, device commands, screenshots, app launches, commits or publications ran for this follow-up. All rendering, runtime download success and post-fix compilation remain unverified.

## Completion assessment

All seven phases have source changes and regression sources recorded in the phase table. That is not an all-phases acceptance result. SDK publication/public artifacts are confirmed; direct Gitee font downloads are confirmed. The installed application's original font rejection remains unreproduced, Android compilation has no post-fix success log, and UI/device acceptance has not been executed. The original goal cannot yet be marked fully accepted on the available evidence. Stop-hook completion feedback does not authorize additional builds, tests, device actions or provider publication.

## Later explicit operations

Choose only an operation the user requests; each target requires separate execution authorization. See [the build guide](building.md#manual-commands) for prerequisites:

- SDK: `./gradlew :jvmTest` in `evilo-library`.
- Host: `./gradlew :evilo-core:jvmTest`.
- App: `./gradlew :evilo-app:jvmTest`.
- Android: after SDK metadata is publicly available, `./gradlew :evilo-android:assembleDebug --refresh-dependencies` reruns the user's failing target and clears cached missing-dependency results. This command has not been run here. The supplied failure was dependency resolution for SDK 2.0.1; its configuration-cache serialization error depended on that unresolved runtime classpath and is not evidence of a separate cache defect. Configuration cache remains enabled.
- Device, browser and iOS platform acceptance: see [the build guide](building.md#manual-commands). The existing official public key is required; do not generate signing authority or publish SDK/providers as an automatic validation prerequisite.

## Authorized Gitee font observations

The raw manifest returned 302 to `raw.giteeusercontent.com`, the same repository document path with a signed query, then 200. Release font URLs returned 302 to the repository attachment and then 302 to a filename-bound `foruda.gitee.com` asset with a token, followed by 200 `font/ttf`. Signed query values are not recorded here.

| File | Verified byte count | Lock SHA-256 comparison |
| --- | ---: | --- |
| ChillRoundM.ttf | 6,515,060 | Exact match |
| ChillRoundF.ttf | 9,611,828 | Exact match |
| LXGWWenKaiLite-Medium.ttf | 13,801,408 | Exact match |
| CangerJinKai01-W04.ttf | 18,830,960 | Exact match |

The current observed URLs already satisfy the inspected approval policy. The repaired redirect resolver prevents old signed query parameters from being appended to a new Location, which shipped Ktor source showed was possible with `URLBuilder(current).takeFrom(location)`. Unexecuted regression sources cover absolute/query-only/relative redirects, literal dot segments, malformed Location rejection and the observed three-hop font request. This concrete source repair and successful direct downloads do not reproduce or establish the cause of the installed app's generic rejection. No all-HTTPS permission, browser CORS proxy or signature/hash bypass was added. Source implementation remains distinct from runtime acceptance and public release availability.
