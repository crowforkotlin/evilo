<script setup>
import AppIcon from './AppIcon.vue'

defineProps({
  icon: { type: String, required: true },
  title: { type: String, required: true },
  description: String,
})
</script>

<template>
  <div class="empty-state">
    <span class="empty-icon"><AppIcon :name="icon" /></span>
    <h2>{{ title }}</h2>
    <p v-if="description">{{ description }}</p>
    <slot />
  </div>
</template>
