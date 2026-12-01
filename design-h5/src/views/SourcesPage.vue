<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import ChoiceGroup from '../components/ChoiceGroup.vue'
import EmptyState from '../components/EmptyState.vue'
import PluginRow from '../components/PluginRow.vue'
import SearchField from '../components/SearchField.vue'
import Sheet from '../components/Sheet.vue'
import { installedPluginLocation, sourcePluginLocation, sourcesLocation } from '../locations.js'
import { kindById, plugins } from '../mock-data.js'
import { usePreview } from '../prototype.js'
import { usePageSheet } from '../usePageSheet.js'

const route = useRoute()
const router = useRouter()
const { sources, sourceFor, sourceList, installations, installedQuery, addSource, setSourceEnabled, removeSource, checkSources, notify, goBack } = usePreview()
const { sheet, openSheet, closeSheet } = usePageSheet()
const { screen, tab } = route.meta
const { sourceId, kind: kindId } = route.params
const source = computed(() => sourceFor(sourceId))
const list = computed(() => source.value && sourceList(source.value.id, kindId))
const kind = kindById(kindId)
const listFilters = [{ id: 'all', label: '全部插件' }, { id: 'installed', label: '已安装' }]
const dateTime = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const name = ref('')
const address = ref('')
const allowHttp = ref(false)
const formError = ref('')
const checkedAt = computed(() => source.value?.checkedAt ? dateTime.format(source.value.checkedAt) : '尚未检查')

function location(page = 'sources', id) {
  return sourcesLocation(tab, kindId, page, id ? { sourceId: id } : {})
}

function sourcePlugins(id) {
  return plugins.filter((plugin) => plugin.source === id)
}

const sourceRows = computed(() => sources.value.map((item) => {
  const entries = sourcePlugins(item.id)
  return { item, host: new URL(item.url).host, count: entries.length, installed: entries.filter((plugin) => installations[plugin.id]).length }
}))
const availablePlugins = computed(() => source.value
  ? sourcePlugins(source.value.id).filter((plugin) => !kind || plugin.kinds.includes(kind.id))
  : [])

function matches(plugin, query) {
  return `${plugin.name} ${plugin.publisher} ${plugin.kinds.map((id) => kindById(id).label).join(' ')}`
    .toLocaleLowerCase('zh-CN').includes(query.trim().toLocaleLowerCase('zh-CN'))
}

const filteredSource = computed(() => list.value ? availablePlugins.value.filter((plugin) =>
  (list.value.filter !== 'installed' || installations[plugin.id]) && matches(plugin, list.value.query)) : [])
const installedGroups = computed(() => sourceRows.value.map(({ item }) => ({
  item, entries: sourcePlugins(item.id).filter((plugin) => installations[plugin.id] && matches(plugin, installedQuery.value)),
})).filter(({ entries }) => entries.length))

function status(plugin) {
  return installations[plugin.id] && installations[plugin.id] !== plugin.releases[0] ? '有更新' : undefined
}

async function subscribe() {
  const result = addSource(name.value, address.value, allowHttp.value)
  formError.value = result.error ?? ''
  if (result.error) return
  await router.replace(location('source-catalog', result.id))
  notify('已添加示例源')
}

async function confirmRemoval() {
  removeSource(source.value.id)
  await router.replace(location())
  notify('已移除插件源')
}
</script>

<template>
  <template v-if="screen === 'sources'">
    <ul v-if="sourceRows.length" class="source-list">
      <li v-for="{ item, host, count, installed } in sourceRows" :key="item.id" class="source-card">
        <RouterLink class="source-card-main" :to="location('source-catalog', item.id)" :data-return-focus="`source-${item.id}`">
          <span class="entry-icon" aria-hidden="true"><AppIcon name="link" /></span>
          <span class="row-copy">
            <strong>{{ item.name }}</strong>
            <span>{{ host }}</span>
            <span>{{ count }} 个插件 · {{ installed }} 个已安装</span>
          </span>
        </RouterLink>
        <label class="switch-control">
          <input type="checkbox" role="switch" :checked="item.enabled" :aria-label="`启用${item.name}`"
            @change="setSourceEnabled(item, $event.target.checked)" />
          <span class="switch-track" aria-hidden="true"></span>
        </label>
        <RouterLink class="icon-button" :to="location('source-settings', item.id)" :aria-label="`${item.name}设置`"
          :data-return-focus="`source-settings-${item.id}`"><AppIcon name="settings" /></RouterLink>
      </li>
    </ul>
    <EmptyState v-else icon="link" title="还没有插件源">
      <RouterLink class="button outline" :to="location('source-add', null)">添加插件源</RouterLink>
    </EmptyState>
  </template>

  <form v-else-if="screen === 'source-add'" class="form-card" @submit.prevent="subscribe">
    <label class="field-label"><span>名称 <span class="subtle">（选填）</span></span>
      <input v-model="name" autocomplete="off" maxlength="48" />
    </label>
    <label class="field-label">插件源地址
      <input v-model="address" type="url" inputmode="url" required autocomplete="off" autocapitalize="none" spellcheck="false"
        placeholder="https://example.org/plugins.json" :aria-invalid="Boolean(formError)" @input="formError = ''" />
    </label>
    <label class="check-row"><input v-model="allowHttp" type="checkbox" />允许 HTTP</label>
    <p v-if="allowHttp" class="field-warning">HTTP 不加密。实际订阅时应优先使用 HTTPS。</p>
    <p v-if="formError" class="field-warning" role="alert">{{ formError }}</p>
    <div class="form-actions"><button class="button primary" type="submit">添加示例源</button></div>
  </form>

  <template v-else-if="screen === 'installed'">
    <SearchField v-model="installedQuery" label="搜索已安装插件" />
    <section v-for="{ item, entries } in installedGroups" :key="item.id" class="plugin-list-section">
      <h2 class="list-label">{{ item.name }}<span v-if="!item.enabled" class="plugin-badge">已停用</span></h2>
      <ul class="plugin-grid">
        <PluginRow v-for="plugin in entries" :key="plugin.id" :plugin="plugin" installed
          :to="installedPluginLocation(plugin.id)" :caption="`v${installations[plugin.id]}`" :status="status(plugin)" />
      </ul>
    </section>
    <EmptyState v-if="!installedGroups.length" class="list-empty" icon="browse"
      :title="installedQuery ? '没有匹配的插件' : '还没有已安装插件'">
      <button v-if="installedQuery" type="button" class="button outline" @click="installedQuery = ''">清除搜索</button>
      <RouterLink v-else class="button outline" :to="sourcesLocation('more')">查看插件源</RouterLink>
    </EmptyState>
  </template>

  <template v-else-if="source && screen === 'source-catalog'">
    <div v-if="!source.enabled" class="inline-state"><AppIcon name="info" />已停用，只能查看已有的插件信息。</div>
    <SearchField v-model="list.query" label="搜索此来源的插件" />
    <ChoiceGroup v-model="list.filter" :choices="listFilters" title="筛选插件" hide-title />
    <ul v-if="filteredSource.length" class="plugin-grid">
      <PluginRow v-for="plugin in filteredSource" :key="plugin.id" :plugin="plugin"
        :to="sourcePluginLocation(tab, kindId, plugin)" :installed="Boolean(installations[plugin.id])"
        :caption="plugin.kinds.map((id) => kindById(id).label).join(' · ')" :status="status(plugin)" />
    </ul>
    <EmptyState v-else icon="browse" :title="availablePlugins.length ? '没有符合条件的插件' : kind ? `此来源没有${kind.label}插件` : '此来源暂无插件'" />
  </template>

  <template v-else-if="source && screen === 'source-settings'">
    <section class="form-card" aria-label="来源设置">
      <label class="setting-line">
        <span class="row-copy"><strong>启用插件源</strong><span>{{ source.name }}</span></span>
        <span class="switch-control">
          <input type="checkbox" role="switch" :aria-label="`启用${source.name}`" :checked="source.enabled" @change="setSourceEnabled(source, $event.target.checked)" />
          <span class="switch-track" aria-hidden="true"></span>
        </span>
      </label>
      <label class="field-label">插件源地址<input :value="source.url" readonly @focus="$event.target.select()" /></label>
      <div class="setting-line">
        <span class="row-copy"><strong>上次示例检查</strong><span>{{ checkedAt }}</span></span>
        <button type="button" class="button outline" :disabled="!source.enabled"
          @click="checkSources(source.id); notify('示例检查已完成')"><AppIcon name="refresh" />检查</button>
      </div>
      <div class="form-actions">
        <button class="button outline danger" type="button" aria-haspopup="dialog" @click="openSheet('remove-source')"><AppIcon name="delete" />移除插件源</button>
      </div>
    </section>
    <Sheet v-if="sheet === 'remove-source'" title="移除插件源" @dismiss="closeSheet">
      <p class="sheet-copy">移除「{{ source.name }}」及其安装记录？收藏和阅读进度会保留。</p>
      <div class="form-actions"><button type="button" class="button outline" data-sheet-focus @click="closeSheet">取消</button>
        <button type="button" class="button danger-fill" @click="confirmRemoval">移除</button></div>
    </Sheet>
  </template>

  <EmptyState v-else icon="link" title="这个插件源已不存在">
    <button type="button" class="button outline" @click="goBack">返回</button>
  </EmptyState>
</template>
