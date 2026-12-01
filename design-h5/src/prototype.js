import { computed, inject, provide, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { defaultKind, initialFavorites, initialProgress, isReadable, kindById, kinds, pluginById, readingPosition, workById } from './mock-data.js'
import { workLocation } from './locations.js'
import { createPluginPreview } from './plugin-preview.js'

const previewKey = Symbol('evilo-h5-preview')

export function providePreview(actions) {
  const route = useRoute()
  const router = useRouter()
  const initialKind = route.meta.tab === 'browse' ? kindById(route.params.kind) : null
  const browseKind = ref(initialKind?.id ?? defaultKind)
  const browseQueries = reactive(Object.fromEntries(kinds.map(({ id }) => [id, ''])))
  const historyFilter = ref('all')
  const favoritesFilter = ref('all')
  const theme = ref('system')
  const favoriteIds = ref([...initialFavorites])
  const progress = reactive({ ...initialProgress })
  const historyVisits = reactive(Object.fromEntries(
    Object.entries(initialProgress).map(([id, { updatedAt }]) => [id, updatedAt]),
  ))
  const pluginPreview = createPluginPreview()
  const workHeader = ref('hero')
  const workGroups = reactive({})
  const readerOptions = reactive({
    manga: { mode: 'paged', direction: 'rtl', fit: 'page', palette: 'system', indicator: true },
    novel: { mode: 'scroll', direction: 'ltr', size: 19, spacing: 1.9, margin: 24, palette: 'system', indicator: true },
  })
  const favorites = computed(() => favoriteIds.value.map(workById))

  watch([() => route.meta.screen, () => route.params.kind], ([screen, kind]) => {
    if (screen === 'browse' && kindById(kind)) browseKind.value = kind
  })

  function isFavorite(work) {
    return favoriteIds.value.includes(work.id)
  }

  function toggleFavorite(work) {
    if (isFavorite(work)) favoriteIds.value = favoriteIds.value.filter((id) => id !== work.id)
    else favoriteIds.value = [work.id, ...favoriteIds.value]
  }

  let readerStart = null

  function recordReading(work, cursor) {
    if (!isReadable(work) || !Number.isInteger(cursor)) return
    const { limit } = readingPosition(work, 0)
    const updatedAt = Date.now()
    progress[work.id] = { cursor: Math.max(0, Math.min(limit - 1, cursor)), updatedAt }
    historyVisits[work.id] = updatedAt
  }

  function removeHistory(id) {
    delete historyVisits[id]
  }

  function clearHistory() {
    for (const id of Object.keys(historyVisits)) removeHistory(id)
  }

  async function startReading(work, cursor = progress[work.id]?.cursor ?? 0) {
    if (!isReadable(work)) return
    const unavailable = pluginPreview.pluginUnavailableReason(pluginById(work.plugin))
    if (unavailable) {
      actions.notify(unavailable)
      return
    }
    const target = workLocation(route.meta.origin, work, true)
    const request = { path: router.resolve(target).path, cursor }
    readerStart = request
    try {
      await router.push(target)
    } finally {
      if (readerStart === request && route.path !== request.path) readerStart = null
    }
  }

  function takeReadingCursor(work) {
    const request = readerStart
    readerStart = null
    return request?.path === route.path ? request.cursor : progress[work.id]?.cursor ?? 0
  }

  const preview = {
    ...pluginPreview, ...actions,
    browseKind, browseQueries, historyFilter, favoritesFilter, theme,
    favorites, isFavorite, toggleFavorite, progress, historyVisits, removeHistory, clearHistory,
    recordReading, startReading, takeReadingCursor,
    workHeader, workGroups, readerOptions,
  }
  provide(previewKey, preview)
  return preview
}

export const usePreview = () => inject(previewKey)
