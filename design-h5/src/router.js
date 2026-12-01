import { createRouter, createWebHashHistory } from 'vue-router'
import BrowsePage from './views/BrowsePage.vue'
import CatalogPage from './views/CatalogPage.vue'
import CollectionPage from './views/CollectionPage.vue'
import MorePage from './views/MorePage.vue'
import PluginPage from './views/PluginPage.vue'
import ReaderPage from './views/ReaderPage.vue'
import SourcesPage from './views/SourcesPage.vue'
import WorkPage from './views/WorkPage.vue'
import { browseLocation, originLocation, sourcesLocation } from './locations.js'
import { defaultKind, isReadable, kindById, pluginById, workById } from './mock-data.js'

const route = (path, name, component, tab, screen, origin = tab) => ({
  path, name, component, meta: { tab, screen, origin },
})
const catalogPath = '/browse/:kind/plugin/:pluginId'
const origins = [
  [catalogPath, 'browse', 'browse'],
  [`${catalogPath}/search`, 'browse', 'search'],
  ['/history', 'history', 'history'],
  ['/favorites', 'favorites', 'favorites'],
  ['/favorites/shelf', 'favorites', 'shelf'],
]

function sourceRoutes(prefix, tab) {
  const base = `${prefix}/sources`
  return [
    route(base, `${tab}-sources`, SourcesPage, tab, 'sources'),
    route(`${base}/add`, `${tab}-source-add`, SourcesPage, tab, 'source-add'),
    route(`${base}/:sourceId`, `${tab}-source-catalog`, SourcesPage, tab, 'source-catalog'),
    route(`${base}/:sourceId/settings`, `${tab}-source-settings`, SourcesPage, tab, 'source-settings'),
    route(`${base}/:sourceId/plugin/:pluginId`, `${tab}-source-plugin`, PluginPage, tab, 'plugin'),
  ]
}

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: browseLocation(defaultKind) },
    route('/browse/:kind', 'browse', BrowsePage, 'browse', 'browse'),
    ...sourceRoutes('/browse/:kind', 'browse'),
    route(catalogPath, 'catalog', CatalogPage, 'browse', 'catalog'),
    route(`${catalogPath}/search`, 'catalog-search', CatalogPage, 'browse', 'catalog-search', 'search'),
    route(`${catalogPath}/info`, 'browse-plugin', PluginPage, 'browse', 'plugin'),
    route('/history', 'history', CollectionPage, 'history', 'history'),
    route('/favorites', 'favorites', CollectionPage, 'favorites', 'favorites'),
    route('/favorites/shelf', 'shelf', CollectionPage, 'favorites', 'shelf', 'shelf'),
    route('/more', 'more', MorePage, 'more', 'more'),
    route('/more/settings', 'settings', MorePage, 'more', 'settings'),
    ...sourceRoutes('/more', 'more'),
    route('/more/plugins', 'more-installed', SourcesPage, 'more', 'installed'),
    route('/more/plugins/:pluginId', 'more-installed-plugin', PluginPage, 'more', 'plugin'),
    route('/more/about', 'about', MorePage, 'more', 'about'),
    ...origins.flatMap(([base, tab, origin]) => [
      route(`${base}/work/:workId`, `${origin}-work`, WorkPage, tab, 'work', origin),
      route(`${base}/work/:workId/read`, `${origin}-reader`, ReaderPage, tab, 'reader', origin),
    ]),
    { path: '/:pathMatch(.*)*', redirect: browseLocation(defaultKind) },
  ],
})

router.beforeEach((to) => {
  const { kind, sourceId, pluginId, workId } = to.params
  const { tab, origin, screen } = to.meta
  if (kind !== undefined && !kindById(kind)) return { ...browseLocation(defaultKind), replace: true }
  if (pluginId !== undefined) {
    const plugin = pluginById(pluginId)
    if (!plugin || (kind && !plugin.kinds.includes(kind)) || (sourceId && plugin.source !== sourceId)) {
      if (sourceId) return { ...sourcesLocation(tab, kind, 'source-catalog', { sourceId }), replace: true }
      if (kind) return { ...browseLocation(kind), replace: true }
      return { name: 'more-installed', replace: true }
    }
  }
  if (workId === undefined) return
  const work = workById(workId)
  if (!work || (pluginId && (work.kind !== kind || work.plugin !== pluginId)) ||
    ((origin === 'history' || origin === 'shelf' || screen === 'reader') && !isReadable(work))) {
    return { ...originLocation(to), replace: true }
  }
})
