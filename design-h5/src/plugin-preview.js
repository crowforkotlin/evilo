import { reactive, ref } from 'vue'
import { initialInstallations, initialSources, plugins } from './mock-data.js'

export function createPluginPreview() {
  const sources = ref(initialSources.map((source) => ({ ...source })))
  const installations = reactive({ ...initialInstallations })
  const pluginOptions = reactive({})
  const sourceLists = reactive({})
  const catalogLists = reactive({})
  const browseSources = reactive({})
  let newSourceId = 0

  const sourceFor = (id) => sources.value.find((source) => source.id === id)

  function pluginUnavailableReason(plugin) {
    if (!plugin) return '找不到原插件'
    const source = sourceFor(plugin.source)
    if (!source) return '插件源已移除'
    if (!source.enabled) return '插件源已停用'
    if (!installations[plugin.id]) return '插件未安装'
    return ''
  }

  const isAvailable = (plugin) => !pluginUnavailableReason(plugin)

  function addSource(name, value, allowHttp) {
    let url
    try { url = new URL(value.trim()) } catch { return { error: '请输入有效的插件源地址。' } }
    if (!['https:', 'http:'].includes(url.protocol) || url.username || url.password || url.hash) {
      return { error: '请输入不含登录信息或片段的 HTTP(S) 地址。' }
    }
    if (url.protocol === 'http:' && !allowHttp) return { error: '请先允许 HTTP，或使用 HTTPS 地址。' }
    if (sources.value.some((source) => source.url === url.href)) return { error: '这个地址已经添加。' }
    const id = `local-${++newSourceId}`
    sources.value.push({ id, name: name.trim() || url.hostname, url: url.href, enabled: true, allowHttp })
    return { id }
  }

  function clearSourceFilters(id) {
    for (const kind of Object.keys(browseSources)) {
      if (browseSources[kind] === id) delete browseSources[kind]
    }
  }

  function setSourceEnabled(source, enabled) {
    source.enabled = enabled
    if (!enabled) clearSourceFilters(source.id)
  }

  function removeSource(id) {
    sources.value = sources.value.filter((source) => source.id !== id)
    clearSourceFilters(id)
    for (const plugin of plugins) {
      if (plugin.source === id) delete installations[plugin.id]
    }
  }

  function install(plugin, version) {
    if (!sourceFor(plugin.source)?.enabled || !plugin.releases.includes(version)) return false
    installations[plugin.id] = version
    return true
  }

  function uninstall(plugin) {
    delete installations[plugin.id]
  }

  function checkSources(id) {
    const checked = sources.value.filter((source) => source.enabled && (!id || source.id === id))
    const now = Date.now()
    for (const source of checked) source.checkedAt = now
    return checked.length
  }

  function sourceList(id, kind = 'all') {
    const key = `${id}:${kind}`
    sourceLists[key] ??= { query: '', filter: 'all' }
    return sourceLists[key]
  }

  function catalogList(kind, pluginId, page) {
    const key = `${kind}:${pluginId}:${page}`
    catalogLists[key] ??= { query: '', submitted: '', tags: [], recent: [] }
    return catalogLists[key]
  }

  function pluginSettings(id) {
    pluginOptions[id] ??= { layout: 'two', order: 'source' }
    return pluginOptions[id]
  }

  return { sources, installations, browseSources, sourceFor, isAvailable, pluginUnavailableReason, addSource, setSourceEnabled,
    removeSource, checkSources, install, uninstall, sourceList, catalogList, pluginSettings }
}
