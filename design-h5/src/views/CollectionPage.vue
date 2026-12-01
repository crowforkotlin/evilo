<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import EmptyState from '../components/EmptyState.vue'
import Sheet from '../components/Sheet.vue'
import WorkCover from '../components/WorkCover.vue'
import { allKinds, isReadable, isShelfWork, kindById, kinds, pluginById, readingKinds, readingPosition, workById } from '../mock-data.js'
import { browseLocation, workLocation } from '../locations.js'
import { usePreview } from '../prototype.js'
import { usePageSheet } from '../usePageSheet.js'

const route = useRoute()
const { browseKind, favorites, favoritesFilter, historyFilter, progress, historyVisits, removeHistory, clearHistory,
  startReading, pluginUnavailableReason, notify } = usePreview()
const { sheet, openSheet, closeSheet } = usePageSheet()
const inHistory = computed(() => route.meta.screen === 'history')
const onShelf = computed(() => route.meta.screen === 'shelf')
const shelf = computed(() => favorites.value.filter(isShelfWork))
const filteredFavorites = computed(() => favorites.value.filter((work) => matches(work, favoritesFilter.value)))
const history = computed(() => Object.entries(historyVisits)
  .map(([id, updatedAt]) => ({ work: workById(id), updatedAt, cursor: progress[id]?.cursor }))
  .filter(({ work, cursor }) => isReadable(work) && cursor !== undefined)
  .map((entry) => ({ ...entry, unavailable: pluginUnavailableReason(pluginById(entry.work.plugin)) }))
  .sort((a, b) => b.updatedAt - a.updatedAt || a.work.id.localeCompare(b.work.id)))
const removing = computed(() => history.value.find(({ work }) => sheet.value === `remove-history:${work.id}`)?.work)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'long' })
const time = new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const historyGroups = computed(() => {
  const groups = new Map()
  for (const entry of history.value) {
    if (!matches(entry.work, historyFilter.value)) continue
    const day = date.format(entry.updatedAt)
    if (!groups.has(day)) groups.set(day, [])
    groups.get(day).push(entry)
  }
  return [...groups.entries()]
})

function matches(work, filter) {
  return filter === 'all' || work.kind === filter
}

function confirmHistoryRemoval() {
  if (sheet.value === 'clear-history') {
    clearHistory()
    notify('已清空阅读历史')
  } else if (removing.value) {
    removeHistory(removing.value.id)
    notify('已从历史移除')
  }
  closeSheet()
}
</script>

<template>
  <template v-if="inHistory">
    <fieldset class="filter-bar">
      <legend class="visually-hidden">筛选阅读历史</legend>
      <label v-for="kind in [allKinds, ...readingKinds]" :key="kind.id" class="choice-chip">
        <input v-model="historyFilter" type="radio" name="history-kind" :value="kind.id" />
        <span>{{ kind.label }}</span>
      </label>
    </fieldset>
    <section v-for="[day, entries] in historyGroups" :key="day" class="history-section">
      <h2>{{ day }}</h2>
      <ul class="history-list">
        <li v-for="{ work, cursor, updatedAt, unavailable } in entries" :key="work.id" class="history-card">
          <RouterLink class="history-work" :to="workLocation('history', work)" :data-return-focus="`history-work-${work.id}`">
            <WorkCover :work="work" />
            <div class="row-copy">
              <span class="entry-eyebrow">{{ kindById(work.kind).label }} <span aria-hidden="true">·</span> <time :datetime="new Date(updatedAt).toISOString()">{{ time.format(updatedAt) }}</time></span>
              <strong>{{ work.title }}</strong>
              <span>{{ readingPosition(work, cursor).label }}</span>
              <span v-if="unavailable">{{ unavailable }}</span>
            </div>
          </RouterLink>
          <div class="history-actions">
            <button type="button" class="button soft continue-button" :aria-label="`继续阅读：${work.title}`"
              :disabled="Boolean(unavailable)" :data-return-focus="`continue-${work.id}`" @click="startReading(work)">继续阅读</button>
            <button type="button" class="icon-button" :aria-label="`从历史移除：${work.title}`" aria-haspopup="dialog"
              @click="openSheet(`remove-history:${work.id}`)"><AppIcon name="delete" /></button>
          </div>
        </li>
      </ul>
    </section>
    <EmptyState v-if="!history.length" icon="history" title="还没有阅读历史">
      <RouterLink class="button outline" :to="browseLocation(browseKind)">去浏览</RouterLink>
    </EmptyState>
    <EmptyState v-else-if="!historyGroups.length" icon="history" title="此类型暂无阅读记录">
      <button type="button" class="button outline" @click="historyFilter = 'all'">查看全部</button>
    </EmptyState>
    <Sheet v-if="(sheet === 'clear-history' && history.length) || removing"
      :title="removing ? '从历史移除' : '清空阅读历史'" @dismiss="closeSheet">
      <p class="sheet-copy">{{ removing ? `从历史移除「${removing.title}」？` : '清空所有类型的阅读历史？' }}收藏和上次阅读位置会保留。</p>
      <div class="form-actions">
        <button type="button" class="button outline" data-sheet-focus @click="closeSheet">取消</button>
        <button type="button" class="button danger-fill" @click="confirmHistoryRemoval">{{ removing ? '移除' : '清空' }}</button>
      </div>
    </Sheet>
  </template>

  <template v-else-if="onShelf">
    <ul v-if="shelf.length" class="work-grid">
      <li v-for="work in shelf" :key="work.id">
        <RouterLink class="work-tile" :to="workLocation('shelf', work)" :data-return-focus="`shelf-${work.id}`">
          <WorkCover :work="work" />
          <span class="tile-name">{{ work.title }}</span>
          <span class="tile-caption">{{ progress[work.id] ? readingPosition(work, progress[work.id].cursor).label : '尚未阅读' }}</span>
        </RouterLink>
      </li>
    </ul>
    <EmptyState v-else icon="shelf" title="书架还没有作品" description="收藏漫画或小说后，它就会出现在书架里。" />
  </template>

  <template v-else>
    <RouterLink class="shelf-link" :to="{ name: 'shelf' }" data-return-focus="shelf">
      <span class="entry-icon"><AppIcon name="shelf" /></span>
      <div class="row-copy"><strong>书架</strong><span>{{ shelf.length }} 部漫画和小说</span></div>
      <AppIcon name="chevron" class="arrow-icon" />
    </RouterLink>
    <section class="favorites-section" aria-label="已收藏作品">
      <fieldset class="filter-bar">
        <legend class="visually-hidden">筛选收藏</legend>
        <label v-for="kind in [allKinds, ...kinds]" :key="kind.id" class="choice-chip">
          <input v-model="favoritesFilter" type="radio" name="favorite-kind" :value="kind.id" />
          <span>{{ kind.label }}</span>
        </label>
      </fieldset>
      <ul v-if="filteredFavorites.length" class="favorite-grid">
        <li v-for="work in filteredFavorites" :key="work.id">
          <RouterLink class="favorite-card" :to="workLocation('favorites', work)" :data-return-focus="`favorite-${work.id}`">
            <div class="favorite-art"><WorkCover :work="work" /></div>
            <div class="row-copy">
              <span class="entry-eyebrow">{{ kindById(work.kind).label }}</span>
              <strong>{{ work.title }}</strong>
              <span v-if="work.author">{{ work.author }}</span>
            </div>
            <AppIcon name="chevron" class="arrow-icon" />
          </RouterLink>
        </li>
      </ul>
      <EmptyState v-else-if="!favorites.length" icon="bookmark" title="还没有收藏">
        <RouterLink class="button outline" :to="browseLocation(browseKind)">去浏览</RouterLink>
      </EmptyState>
      <EmptyState v-else icon="bookmark" title="此类型暂无收藏">
        <button type="button" class="button outline" @click="favoritesFilter = 'all'">查看全部</button>
      </EmptyState>
    </section>
  </template>
</template>
