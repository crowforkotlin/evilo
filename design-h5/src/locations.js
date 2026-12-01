const kindParams = (kind) => kind ? { kind } : {}
export const browseLocation = (kind) => ({ name: 'browse', params: { kind } })
export const catalogLocation = (kind, pluginId, search = false) => ({
  name: search ? 'catalog-search' : 'catalog', params: { kind, pluginId },
})

export function sourcesLocation(tab, kind, page = 'sources', params = {}) {
  return { name: `${tab}-${page}`, params: { ...(tab === 'browse' ? kindParams(kind) : {}), ...params } }
}

export const browsePluginLocation = (kind, pluginId) => ({ name: 'browse-plugin', params: { kind, pluginId } })

export const installedPluginLocation = (pluginId) => ({ name: 'more-installed-plugin', params: { pluginId } })

export const sourcePluginLocation = (tab, kind, { id, source }) =>
  sourcesLocation(tab, kind, 'source-plugin', { sourceId: source, pluginId: id })

export function originLocation(route) {
  const { origin } = route.meta
  return origin === 'browse' || origin === 'search'
    ? catalogLocation(route.params.kind, route.params.pluginId, origin === 'search')
    : { name: origin }
}

export function workLocation(origin, work, reader = false) {
  return {
    name: `${origin}-${reader ? 'reader' : 'work'}`,
    params: origin === 'browse' || origin === 'search'
      ? { kind: work.kind, pluginId: work.plugin, workId: work.id }
      : { workId: work.id },
  }
}
