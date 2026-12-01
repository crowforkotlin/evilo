<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './components/AppIcon.vue'
import { browseLocation, catalogLocation, originLocation, sourcesLocation, workLocation } from './locations.js'
import { kindById, kinds, pluginById, workById } from './mock-data.js'
import { destinationById, destinationLocation, primaryDestinations } from './navigation.js'
import { providePreview } from './prototype.js'
import { usePageSheet } from './usePageSheet.js'

const route = useRoute()
const router = useRouter()
const { browseKind, theme, workHeader, installations, sources, sourceFor, checkSources, isAvailable, historyVisits } =
  providePreview({ goBack, notify })
const hasHistory = computed(() => Object.keys(historyVisits).length > 0)
const { sheet, openSheet, closeSheet } = usePageSheet()
const systemScheme = window.matchMedia('(prefers-color-scheme: dark)')
const systemDark = ref(systemScheme.matches)
const resolvedTheme = computed(() => theme.value === 'system' ? (systemDark.value ? 'dark' : 'light') : theme.value)
const screen = computed(() => route.meta.screen)
const activeKind = computed(() => kindById(browseKind.value))
const currentDestination = computed(() => destinationById(route.meta.tab))
const destinationPage = computed(() => screen.value === route.meta.tab)
const rootScreen = computed(() => destinationPage.value && currentDestination.value?.placement === 'primary')
const activeDestination = computed(() => currentDestination.value?.placement === 'primary' ? currentDestination.value.id : 'more')
const showRail = computed(() => !['catalog', 'catalog-search', 'work', 'reader'].includes(screen.value))
const showHeader = computed(() => screen.value !== 'reader' && (screen.value !== 'work' || workHeader.value === 'compact'))
const pickerOpen = computed(() => screen.value === 'browse' && route.query.types === '1')
const source = computed(() => sourceFor(route.params.sourceId))
const plugin = computed(() => pluginById(route.params.pluginId))
const catalogScreen = computed(() => screen.value === 'catalog' || screen.value === 'catalog-search')
const titles = {
  shelf: '书架', sources: '插件源', 'source-add': '添加插件源', 'source-settings': '来源设置',
  settings: '设置', about: '关于',
}
const title = computed(() => {
  switch (screen.value) {
    case 'catalog':
    case 'plugin': return plugin.value.name
    case 'catalog-search': return '搜索'
    case 'source-catalog': return source.value?.name ?? '插件源'
    case 'work':
    case 'reader': return workById(route.params.workId).title
    default: return destinationPage.value ? currentDestination.value?.label : titles[screen.value]
  }
})

const frame = ref(null)
const scroller = ref(null)
const pageTitle = ref(null)
const picker = ref(null)
const pickerTrigger = ref(null)
const notice = ref('')
const noticeId = ref(0)
let noticeTimer
const snapshots = new Map()
let lastActivation = null
let currentPosition = router.options.history.state.position
let pickerClosing = false

function notify(message) {
  window.clearTimeout(noticeTimer)
  notice.value = message
  noticeId.value++
  noticeTimer = window.setTimeout(() => { notice.value = '' }, 2800)
}

function rememberActivation(event) {
  const key = event.target instanceof Element ? event.target.closest('[data-return-focus]')?.dataset.returnFocus : null
  lastActivation = !event.metaKey && !event.ctrlKey && !event.shiftKey && !event.altKey && key
    ? { path: route.path, key }
    : null
}

const stopSaving = router.beforeEach((to, from) => {
  if (to.path === from.path) return
  const focused = document.activeElement?.closest('[data-return-focus]')?.dataset.returnFocus
  snapshots.set(from.path, {
    scrollTop: scroller.value?.scrollTop ?? 0,
    focus: from.meta.screen === 'browse' && from.query.types === '1'
      ? 'type-picker'
      : lastActivation?.path === from.path ? lastActivation.key : focused,
  })
  lastActivation = null
})

function syncPicker(open) {
  if (open && !picker.value.open) {
    picker.value.showModal()
    picker.value.querySelector('[aria-current="true"]')?.focus()
  } else if (!open && picker.value.open) {
    picker.value.close()
  }
}

function focusPage(key) {
  const target = key && frame.value?.querySelector(`[data-return-focus="${CSS.escape(key)}"]`)
  if (target) {
    target.focus({ preventScroll: true })
    target.scrollIntoView({ block: 'nearest' })
  } else {
    const initial = scroller.value?.querySelector('[data-entry-focus]')
    const heading = pageTitle.value ?? scroller.value?.querySelector('[data-page-title]')
    const focus = initial ?? heading
    focus?.focus({ preventScroll: true })
  }
}

function updateSystemScheme(event) {
  systemDark.value = event.matches
}

onMounted(() => {
  systemScheme.addEventListener('change', updateSystemScheme)
  document.title = `${title.value} · evilo`
  syncPicker(pickerOpen.value)
  if (!pickerOpen.value && !sheet.value) scroller.value?.querySelector('[data-entry-focus]')?.focus({ preventScroll: true })
})
onUnmounted(() => {
  systemScheme.removeEventListener('change', updateSystemScheme)
  window.clearTimeout(noticeTimer)
  stopSaving()
})

watch([() => route.path, pickerOpen, sheet, () => route.fullPath], ([path, open, panel], [previousPath, wasOpen, previousPanel]) => {
  const changed = path !== previousPath
  const position = router.options.history.state.position
  const returning = changed && position < currentPosition
  const snapshot = snapshots.get(path)
  currentPosition = position
  if (changed) {
    scroller.value.scrollTop = snapshot?.scrollTop ?? 0
    document.title = `${title.value} · evilo`
  }

  syncPicker(open)
  if (open) return
  pickerClosing = false
  if (wasOpen && screen.value === 'browse') pickerTrigger.value?.focus({ preventScroll: true })
  else if (changed && !panel) focusPage(returning ? snapshot?.focus : null)
  else if (previousPanel && !panel && !frame.value?.contains(document.activeElement)) focusPage()
}, { flush: 'post' })

function sourceLocation(page = 'sources', params = {}) {
  return sourcesLocation(route.meta.tab, route.params.kind, page, params)
}

function parentLocation() {
  const { kind, pluginId, sourceId, workId } = route.params
  switch (screen.value) {
    case 'catalog': return destinationLocation('browse', browseKind.value)
    case 'catalog-search': return catalogLocation(kind, pluginId)
    case 'sources': return destinationLocation(route.meta.tab, kind ?? browseKind.value)
    case 'source-add':
    case 'source-catalog':
    case 'source-settings': return sourceLocation()
    case 'settings':
    case 'about': return destinationLocation('more')
    case 'plugin':
      if (sourceId && source.value) return sourceLocation('source-catalog', { sourceId })
      return kind && !sourceId ? browseLocation(kind) : sourceLocation()
    case 'shelf': return destinationLocation('favorites')
    case 'work': return originLocation(route)
    case 'reader': return workLocation(route.meta.origin, workById(workId))
    default: return destinationPage.value && !rootScreen.value ? destinationLocation('more') : null
  }
}

function goBack() {
  if (sheet.value) { closeSheet(); return }
  const parent = parentLocation()
  if (!parent) return
  const back = router.options.history.state.back
  const previous = back ? router.resolve(back) : null
  const previousPlugin = screen.value === 'catalog' && previous?.meta.screen === 'plugin' &&
    previous.params.pluginId === route.params.pluginId
  const previousSource = screen.value === 'source-settings' && source.value &&
    previous?.meta.screen === 'source-catalog' && previous.params.sourceId === source.value.id
  const resumedFromList = screen.value === 'reader' && back === router.resolve(originLocation(route)).fullPath
  const returningFromRecovery = previous?.meta.screen === 'work' && router.options.history.state.returnToWork === back
  if (back === router.resolve(parent).fullPath || previousPlugin || previousSource || resumedFromList || returningFromRecovery) router.back()
  else router.replace(parent)
}

function openPicker() {
  router.push({ ...browseLocation(browseKind.value), query: { ...route.query, types: '1' } })
}

function closePicker(kind = browseKind.value) {
  if (!pickerOpen.value || pickerClosing) return
  pickerClosing = true
  const { types: _types, ...query } = route.query
  const target = { ...browseLocation(kind), query }
  if (kind === browseKind.value && router.options.history.state.back === router.resolve(target).fullPath) {
    router.back()
  } else {
    router.replace(target).finally(() => { pickerClosing = false })
  }
}

function check(id) {
  if (checkSources(id)) notify('示例检查已完成')
}
</script>

<template>
  <div ref="frame" class="app-shell" :class="{ 'has-dock': rootScreen, 'has-rail': showRail }"
    :data-theme="resolvedTheme" :data-screen="screen" @click.capture="rememberActivation">
    <header v-if="showHeader" class="app-bar">
      <div class="app-bar-inner">
        <button v-if="!rootScreen" class="icon-button back-button" type="button" aria-label="返回" @click="goBack"><AppIcon name="back" /></button>
        <div class="app-bar-title-group">
          <div class="app-bar-identity">
            <h1 ref="pageTitle" class="app-bar-title" tabindex="-1">{{ title }}</h1>
            <span v-if="screen === 'catalog' && installations[plugin.id]" class="subtle">v{{ installations[plugin.id] }}</span>
          </div>
          <button v-if="screen === 'browse'" ref="pickerTrigger" class="type-trigger" type="button"
            aria-haspopup="dialog" aria-controls="browse-types" :aria-expanded="pickerOpen"
            :aria-label="`切换浏览类型，当前为${activeKind.label}`" data-return-focus="type-picker" @click="openPicker">
            <AppIcon :name="activeKind.icon" /><span>{{ activeKind.label }}</span><AppIcon name="down" />
          </button>
        </div>
        <div class="bar-actions">
          <RouterLink v-if="screen === 'browse'" class="source-button" :to="sourceLocation()" data-return-focus="sources">
            <AppIcon name="link" /><span>插件源</span>
          </RouterLink>
          <button v-else-if="screen === 'history' && hasHistory" class="icon-button" type="button"
            aria-label="清空阅读历史" aria-haspopup="dialog" @click="openSheet('clear-history')"><AppIcon name="delete" /></button>
          <template v-else-if="screen === 'sources'">
            <button class="icon-button" type="button" aria-label="检查已启用插件源" :disabled="!sources.some(({ enabled }) => enabled)" @click="check()">
              <AppIcon name="refresh" />
            </button>
            <RouterLink class="icon-button" :to="sourceLocation('source-add')" aria-label="添加插件源" data-return-focus="add-source"><AppIcon name="add" /></RouterLink>
          </template>
          <template v-else-if="screen === 'source-catalog' && source">
            <button class="icon-button" type="button" aria-label="检查此插件源" :disabled="!source.enabled" @click="check(source.id)"><AppIcon name="refresh" /></button>
            <RouterLink class="icon-button" :to="sourceLocation('source-settings', { sourceId: source.id })" aria-label="来源设置" data-return-focus="source-settings">
              <AppIcon name="settings" />
            </RouterLink>
          </template>
          <template v-else-if="catalogScreen && isAvailable(plugin)">
            <button v-if="screen === 'catalog'" class="icon-button" type="button" aria-label="目录显示设置" aria-haspopup="dialog" @click="openSheet('display')"><AppIcon name="settings" /></button>
            <button v-if="plugin.catalogAction" class="icon-button" type="button" aria-label="插件操作" aria-haspopup="dialog" @click="openSheet('actions')"><AppIcon name="more" /></button>
          </template>
          <button v-else-if="screen === 'work'" class="icon-button" type="button" aria-label="详情显示设置" aria-haspopup="dialog" @click="openSheet('work-display')"><AppIcon name="settings" /></button>
        </div>
      </div>
    </header>

    <main ref="scroller" class="app-content">
      <div class="page-body" :class="{ 'edge-page': screen === 'reader' || screen === 'work' }">
        <RouterView v-slot="{ Component, route: viewRoute }">
          <component :is="Component" :key="viewRoute.path" />
        </RouterView>
      </div>
    </main>

    <nav class="app-nav" aria-label="主导航">
      <span class="rail-wordmark" aria-hidden="true">evilo</span>
      <RouterLink v-for="destination in primaryDestinations" :key="destination.id"
        :to="destinationLocation(destination.id, browseKind)" custom v-slot="{ href, navigate }">
        <a :href="href" class="nav-link"
          :aria-current="destination.id === activeDestination ? (rootScreen ? 'page' : 'location') : undefined" @click="navigate">
          <span class="nav-indicator"><AppIcon :name="destination.icon" /></span><span>{{ destination.label }}</span>
        </a>
      </RouterLink>
    </nav>

    <dialog id="browse-types" ref="picker" class="type-dialog" aria-labelledby="type-title"
      @cancel.prevent="closePicker()" @click.self="closePicker()">
      <div class="sheet-body">
        <div class="sheet-handle" aria-hidden="true"></div>
        <header class="sheet-heading">
          <h2 id="type-title">切换浏览类型</h2>
          <button type="button" class="icon-button" aria-label="关闭类型选择" @click="closePicker()"><AppIcon name="close" /></button>
        </header>
        <ul class="type-options">
          <li v-for="kind in kinds" :key="kind.id">
            <button class="type-option" type="button" :aria-current="kind.id === browseKind ? 'true' : undefined" @click="closePicker(kind.id)">
              <span class="entry-icon"><AppIcon :name="kind.icon" /></span><span>{{ kind.label }}</span>
              <AppIcon v-if="kind.id === browseKind" name="check" class="type-check" />
            </button>
          </li>
        </ul>
      </div>
    </dialog>

    <div class="status-area" role="status"><p v-if="notice" :key="noticeId">{{ notice }}</p></div>
  </div>
</template>
