<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { destinationLocation, moreDestinations } from '../navigation.js'
import { usePreview } from '../prototype.js'

const route = useRoute()
const { browseKind, theme, sources } = usePreview()
const themeModes = [
  { id: 'system', label: '跟随系统' },
  { id: 'light', label: '浅色' },
  { id: 'dark', label: '深色' },
]
const links = computed(() => [
  ...moreDestinations,
  { id: 'settings', icon: 'settings', label: '设置', text: '外观' },
  { id: 'more-sources', icon: 'link', label: '插件源', text: `${sources.value.filter(({ enabled }) => enabled).length} 个已启用` },
  { id: 'about', icon: 'info', label: '关于' },
])
</script>

<template>
  <ul v-if="route.meta.screen === 'more'" class="menu-list">
    <li v-for="item in links" :key="item.id">
      <RouterLink class="menu-card" :to="destinationLocation(item.id, browseKind)" :data-return-focus="item.id">
        <AppIcon :name="item.icon" />
        <span class="row-copy"><strong>{{ item.label }}</strong><span v-if="item.text">{{ item.text }}</span></span>
        <AppIcon class="arrow-icon" name="chevron" />
      </RouterLink>
    </li>
  </ul>

  <fieldset v-else-if="route.meta.screen === 'settings'" class="theme-options">
    <legend>主题模式</legend>
    <label v-for="mode in themeModes" :key="mode.id" class="theme-option">
      <span>{{ mode.label }}</span>
      <input v-model="theme" type="radio" name="theme" :value="mode.id" />
    </label>
  </fieldset>

  <section v-else class="about-panel">
    <h2 class="about-wordmark">evilo</h2>
    <p class="subtle">H5 交互原型 · 本地示例数据</p>
  </section>
</template>
