<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import EmptyState from '../components/EmptyState.vue'
import WorkCover from '../components/WorkCover.vue'
import { allKinds, isReadable, kindById, kinds, readingKinds, readingPosition, workById } from '../mock-data.js'
import { workLocation } from '../locations.js'
import { usePreview } from '../prototype.js'

const route = useRoute()
const { favorites, favoritesFilter, historyFilter, progress, startReading } = usePreview()
const inHistory = computed(() => route.meta.screen === 'history')
const onShelf = computed(() => route.meta.screen === 'shelf')
const shelf = computed(() => favorites.value.filter(isReadable))
const filteredFavorites = computed(() => favorites.value.filter((work) => matches(work, favoritesFilter.value)))
const history = computed(() => Object.entries(progress)
  .map(([id, record]) => ({ work: workById(id), ...record }))
  .filter(({ work }) => work && isReadable(work))
  .sort((a, b) => b.updatedAt - a.updatedAt))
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
        <li v-for="{ work, cursor, updatedAt } in entries" :key="work.id" class="history-card">
          <RouterLink class="history-work" :to="workLocation('history', work)" :data-return-focus="`history-work-${work.id}`">
            <WorkCover :work="work" />
            <div class="row-copy">
              <span class="entry-eyebrow">{{ kindById(work.kind).label }} <span aria-hidden="true">·</span> <time :datetime="new Date(updatedAt).toISOString()">{{ time.format(updatedAt) }}</time></span>
              <strong>{{ work.title }}</strong>
              <span>{{ readingPosition(work, cursor).label }}</span>
            </div>
          </RouterLink>
          <button type="button" class="button soft continue-button" :aria-label="`继续阅读：${work.title}`"
            :data-return-focus="`continue-${work.id}`" @click="startReading(work)">继续阅读</button>
        </li>
      </ul>
    </section>
    <EmptyState v-if="!history.length" icon="history" title="还没有阅读历史" description="开始阅读后，就可以从这里继续。" />
    <EmptyState v-else-if="!historyGroups.length" icon="history" title="此类型暂无阅读记录" description="可以切回全部，查看其他类型的记录。">
      <button type="button" class="button outline" @click="historyFilter = 'all'">查看全部</button>
    </EmptyState>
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
      <EmptyState v-else-if="!favorites.length" icon="bookmark" title="收藏为空" description="在作品详情收藏后，就可以从这里找回。" />
      <EmptyState v-else icon="bookmark" title="此类型暂无收藏" description="切回全部可以查看其他类型的收藏。">
        <button type="button" class="button outline" @click="favoritesFilter = 'all'">查看全部</button>
      </EmptyState>
    </section>
  </template>
</template>
