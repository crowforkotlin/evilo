<script setup>
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import ChoiceGroup from '../components/ChoiceGroup.vue'
import Sheet from '../components/Sheet.vue'
import WorkCover from '../components/WorkCover.vue'
import { sourcePluginLocation, sourcesLocation } from '../locations.js'
import { chapterGroups, isReadable, kindById, pluginById, readingPosition, workById, workTags } from '../mock-data.js'
import { usePreview } from '../prototype.js'
import { usePageSheet } from '../usePageSheet.js'

const route = useRoute()
const { goBack, notify, isFavorite, toggleFavorite, progress, startReading, workHeader, workGroups, sourceFor, pluginUnavailableReason } = usePreview()
const { sheet, openSheet, closeSheet } = usePageSheet()
const work = workById(route.params.workId)
const kind = kindById(work.kind)
const plugin = pluginById(work.plugin)
const readable = isReadable(work)
const unavailable = computed(() => pluginUnavailableReason(plugin))
const recovery = computed(() => {
  const source = sourceFor(plugin.source)
  const state = { returnToWork: route.fullPath }
  if (!source) return { to: { ...sourcesLocation('more'), state }, label: '查看插件源' }
  if (!source.enabled) return {
    to: { ...sourcesLocation('more', undefined, 'source-settings', { sourceId: source.id }), state }, label: '来源设置',
  }
  return { to: { ...sourcePluginLocation('more', undefined, plugin), state }, label: '插件详情' }
})
const current = computed(() => progress[work.id])
const position = computed(() => readable && current.value ? readingPosition(work, current.value.cursor) : null)
const saved = computed(() => isFavorite(work))
const groups = chapterGroups(work)
const groupChoices = groups.map(({ label, chapters }, id) => ({ id, label: `${label} · ${chapters.length}` }))
const activeGroup = computed({ get: () => workGroups[work.id] ?? 0, set: (group) => { workGroups[work.id] = group } })
const count = readable ? `${work.chapters.length} 章` : work.kind === 'anime' ? `${work.chapters.length} 集` : `${work.chapters.length} 部正片`
const layouts = [{ id: 'hero', label: '全宽封面' }, { id: 'compact', label: '紧凑封面' }]
const zoomed = ref(false)

function setFavorite() {
  toggleFavorite(work)
  notify(saved.value ? '已加入收藏' : '已移出收藏')
}

function openCover() {
  zoomed.value = false
  openSheet('cover')
}

function openChapter(index) {
  if (readable) startReading(work, index * kind.units)
  else notify('这是原型，未启动外部播放器。')
}
</script>

<template>
  <article class="work-detail" :data-header="workHeader">
    <header v-if="workHeader === 'hero'" class="detail-hero">
      <button class="detail-hero-cover" type="button" :aria-label="`查看${work.title}的封面`" aria-haspopup="dialog" @click="openCover">
        <WorkCover :work="work" crop />
      </button>
      <div class="detail-hero-bar">
        <button class="icon-button" type="button" aria-label="返回" @click="goBack"><AppIcon name="back" /></button>
        <button class="icon-button" type="button" aria-label="详情显示设置" aria-haspopup="dialog" @click="openSheet('work-display')"><AppIcon name="settings" /></button>
      </div>
      <div class="detail-hero-title"><h1 tabindex="-1" data-page-title>{{ work.title }}</h1></div>
    </header>

    <div class="detail-content">
      <div class="work-metadata">
        <button v-if="workHeader === 'compact'" class="compact-cover" :class="{ 'compact-video-cover': !readable }"
          type="button" :aria-label="`查看${work.title}的封面`" aria-haspopup="dialog" @click="openCover">
          <WorkCover :work="work" :crop="readable" />
        </button>
        <div class="metadata-copy">
          <div class="work-byline">
            <span v-if="work.author">{{ readable ? '作者' : '主创' }}：{{ work.author }}</span>
            <span>来源：{{ plugin.name }}</span>
          </div>
          <ul class="tag-row" aria-label="作品信息">
            <li class="media-label"><AppIcon :name="kind.icon" />{{ kind.label }}</li>
            <li class="media-label">{{ count }}</li>
            <li v-for="tag in workTags(work)" :key="tag" class="media-label">{{ tag }}</li>
          </ul>
          <p class="work-description">{{ work.description }}</p>
        </div>
      </div>

      <div v-if="unavailable" class="inline-state work-availability">
        <AppIcon name="info" />
        <div class="row-copy"><strong>{{ unavailable }}</strong><span v-if="position">上次读到：{{ position.label }}</span></div>
        <RouterLink class="button outline" :to="recovery.to" data-return-focus="work-recovery">{{ recovery.label }}</RouterLink>
      </div>
      <div class="work-actions">
        <button v-if="!unavailable && position" type="button" class="button outline resume-button" data-return-focus="start-reading" @click="startReading(work)">
          <AppIcon name="book" /><span>继续阅读</span><span class="subtle">{{ position.label }}</span>
        </button>
        <button v-else-if="!unavailable && !readable" type="button" class="button primary" @click="openChapter(0)"><AppIcon name="external" />在外部打开</button>
        <button type="button" class="button soft" :aria-pressed="saved" @click="setFavorite">
          <AppIcon :name="saved ? 'check' : 'bookmark'" />{{ saved ? '已收藏' : '收藏' }}
        </button>
      </div>

      <section v-if="!unavailable" class="chapter-section" :aria-label="readable ? '章节' : work.kind === 'anime' ? '剧集' : '正片'">
        <ChoiceGroup v-if="groups.length > 1" v-model="activeGroup" :choices="groupChoices" title="章节分组" hide-title />
        <ol class="chapter-list">
          <li v-for="({ title, index }, ordinal) in groups[activeGroup].chapters" :key="index">
            <button type="button" class="chapter-row" :data-return-focus="readable ? `chapter-${index}` : undefined" @click="openChapter(index)">
              <span class="chapter-number">{{ String(ordinal + 1).padStart(2, '0') }}</span>
              <span>{{ title }}</span><AppIcon :name="readable ? 'chevron' : 'external'" class="arrow-icon" />
            </button>
          </li>
        </ol>
      </section>
    </div>
  </article>

  <Sheet v-if="sheet === 'work-display'" title="详情显示" translucent @dismiss="closeSheet">
    <ChoiceGroup v-model="workHeader" :choices="layouts" title="封面布局" hide-title />
  </Sheet>
  <Sheet v-else-if="sheet === 'cover'" :title="`${work.title}的封面`" fullscreen hide-title @dismiss="closeSheet">
    <div class="cover-preview-bar">
      <button type="button" class="icon-button" aria-label="关闭封面" data-sheet-focus @click="closeSheet"><AppIcon name="back" /></button>
      <button type="button" class="button soft" :aria-pressed="zoomed" @click="zoomed = !zoomed"><AppIcon name="fullscreen" />{{ zoomed ? '适应屏幕' : '放大' }}</button>
    </div>
    <div class="cover-preview-canvas" :data-zoom="zoomed">
      <WorkCover :work="work" />
    </div>
  </Sheet>
</template>
