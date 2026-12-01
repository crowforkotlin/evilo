# Evilo H5 prototype

A standalone Vue 3 prototype for reviewing the navigation and page behavior before implementing them in Compose Multiplatform. It does not replace `evilo-web` or use the Kotlin modules, real plugins, or Room3.

## Open locally

Use Node.js 22.13 or later and pnpm 11.18.0. From the repository root:

```sh
pnpm --dir design-h5 install --frozen-lockfile
pnpm --dir design-h5 run dev
```

Open the local URL printed by Vite. To preview from a phone on the same trusted network, start the server with `pnpm --dir design-h5 run dev --host 0.0.0.0` and open the Network URL. Use `--port 5174` if you want to specify that port. Do not expose the development server to the public internet.

To review the static output, run `pnpm --dir design-h5 run build` and then `pnpm --dir design-h5 run preview`. The build goes to `design-h5/dist/`. Hash routes work on a static HTTP server without URL rewrites.

Covers, comic panels, novel text, plugins, and works are local examples. The preview does not fetch external assets or source catalogs, execute plugins, verify signatures, or launch a player. Source additions, refreshes, installation records, reader settings and positions, favorites, list state, and appearance are kept in memory; reloading restores the example data. The URL still identifies the page and its Browse type, when applicable.

## Behavior to carry into Compose

| Surface | Behavior |
| --- | --- |
| 浏览 (Browse) | Start at 漫画. The type picker lives in the Browse top bar and filters installed plugins and their catalogs. Each type keeps its Browse query. There is no FAB or second picker in More. |
| 历史 (History) | Start at 全部. Filter reading history independently. Sort by the most recent reading action, including works that are not favorites. Tap the work for details or 继续阅读 to resume it. |
| 收藏 (Favorites) | Start at 全部 with its own filter. 书架 (Bookshelf) is a separate route that shows only favorited manga and novels, regardless of the Favorites filter. Both views use the same favorites; removing a favorite does not clear reading progress. |
| 更多 (More) | Settings, plugin sources, and About. There is no separate installed-plugin page. Appearance defaults to the system scheme and can be previewed in light or dark mode. |
| Plugin sources | In a source catalog, use 已安装 to find its installed copies, including copies from a disabled source. Open plugin details to change versions or uninstall. In Browse, the row opens works and Info opens the plugin details. |
| Works catalog | Change between two columns, three columns, and a list. Search has its own route so returning restores the catalog position. 纸月漫画 also exposes tag filters and a sorting action. |
| Work details and reader | Work details use a full-width or compact cover. An unavailable plugin leaves the work, its favorite status, and its reading position visible, but blocks reading and external playback. A reader opened from a detail page returns there; one opened directly from History returns to History. |

`src/navigation.js` defines the current order and placement of primary destinations. The four entries are the current defaults, not four required slots. A media type, plugin state, or empty list does not change them. Move a still-supported destination to `placement: 'more'` to keep it reachable from More; add the route when introducing a new destination. The compact bar shares width among the visible entries. At 600 CSS px the same list becomes a 96px rail. Narrow secondary pages use Back instead of the bottom bar, and connected works catalogs, work details, and reading hide both forms of navigation.

## Manual review

1. In 浏览, switch from 漫画 to 影视剧. Open 光帧片库: it should show 十一点的雨, not the same plugin's anime. The tabs retain their order. Switch to 历史 and find the manga 月台以外; returning to 浏览 keeps 影视剧.
2. In 收藏, use the 影视剧 filter and open 书架 without resetting it. The shelf shows saved manga and novels only. Remove 海风档案 from favorites through its detail page; the entry disappears from the shelf, while its reading history remains. Return to the video-filtered favorites list.
3. In 浏览, open 纸月漫画 from its row, then return and use its Info button. The row opens works, and Info opens versions. Select v1.3.0 and confirm the simulated update. In the works catalog, choose 悬疑 in the source filters and check that 月台以外 remains. Open Search, submit 夏日, and return to the previous filtered catalog.
4. In 更多 → 插件源 → 视频示例源, select 周日放映室. Choose a version, check the consent in the simulated installation sheet, and confirm. Use the source catalog's 已安装 filter to find it. Disable 视频示例源: its copies disappear from Browse but remain accessible in the source catalog. From 收藏, open 十一点的雨 and use 来源设置 to re-enable the source. Back returns to the work.
5. In 历史, resume 夏日回路 and move to the next page. Tap the content to hide the controls, then use the floating Tune button to show them. Back returns to History with the updated position. Remove 月台以外 from History, then open it from Favorites: 继续阅读 still points to its saved position. Reading again creates a new History entry. Try the toolbar's clear action while a filter is active; it clears all History, not the current filter only.
6. Resume 海风档案; change the font size and reading mode, then check that the current section is retained. Open 十一点的雨 from 收藏 with its source enabled and choose 在外部打开: expect a local notice and no new History entry.
7. At 320px and 390px, go to the last row and check for bottom-bar overlap. At 599px and 600px, compare the layouts. Try dark mode and enlarged text. To review a three-entry layout, temporarily move History to `placement: 'more'` in `src/navigation.js`. The bar and rail no longer show History, but it opens from More and Back returns to More.
8. With a picker or settings sheet open, use browser Back to dismiss it. In the type picker, select a new type and use Back to return to the previous type without reopening the picker. Open `/#/favorites/work/late-rain` directly and check that the page's Back button takes you to Favorites.
