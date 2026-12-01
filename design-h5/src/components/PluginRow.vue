<script setup>
import AppIcon from './AppIcon.vue'

defineProps({
  plugin: { type: Object, required: true },
  to: { type: Object, required: true },
  details: Object,
  caption: String,
  status: String,
  installed: Boolean,
})
</script>

<template>
  <li class="plugin-card">
    <RouterLink class="plugin-card-main" :to="to" :data-return-focus="`plugin-${plugin.id}`">
      <span class="plugin-mark" :data-tone="plugin.tone" aria-hidden="true">{{ plugin.mark }}</span>
      <div class="row-copy">
        <span class="plugin-row-title">
          <strong>{{ plugin.name }}</strong>
          <span v-if="installed" class="plugin-badge installed-badge">已安装</span>
          <span v-if="status" class="plugin-badge">{{ status }}</span>
        </span>
        <span v-if="caption" class="plugin-source">{{ caption }}</span>
      </div>
      <AppIcon v-if="!details" name="chevron" class="arrow-icon" />
    </RouterLink>
    <RouterLink v-if="details" class="icon-button" :to="details" :aria-label="`${plugin.name}：插件详情`" :data-return-focus="`info-${plugin.id}`">
      <AppIcon name="info" />
    </RouterLink>
  </li>
</template>
