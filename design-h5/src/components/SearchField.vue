<script setup>
import { ref } from 'vue'
import AppIcon from './AppIcon.vue'

const value = defineModel({ type: String, required: true })
defineProps({ label: { type: String, required: true }, submit: Boolean, focusOnEntry: Boolean })
const emit = defineEmits(['search'])
const input = ref(null)

function clear() {
  value.value = ''
  emit('search', '')
  input.value?.focus()
}
</script>

<template>
  <form class="search-field" role="search" @submit.prevent="emit('search', value)">
    <AppIcon v-if="!submit" name="search" />
    <input ref="input" v-model="value" type="search" autocomplete="off" :placeholder="label" :aria-label="label"
      :data-entry-focus="focusOnEntry ? '' : undefined" />
    <button v-if="value" type="button" class="icon-button" aria-label="清除搜索" @click="clear"><AppIcon name="close" /></button>
    <button v-if="submit" type="submit" class="icon-button" aria-label="搜索"><AppIcon name="search" /></button>
  </form>
</template>
