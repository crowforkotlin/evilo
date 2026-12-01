<script setup>
import { onBeforeUnmount, onMounted, ref, useId } from 'vue'
import AppIcon from './AppIcon.vue'

defineProps({ title: { type: String, required: true }, translucent: Boolean, hideTitle: Boolean, fullscreen: Boolean })
const emit = defineEmits(['dismiss'])
const dialog = ref(null)
const titleId = useId()

onMounted(() => {
  dialog.value.showModal()
  dialog.value.querySelector('[data-sheet-focus]')?.focus()
})
onBeforeUnmount(() => {
  if (dialog.value?.open) dialog.value.close()
})
</script>

<template>
  <dialog ref="dialog" class="type-dialog app-sheet" :class="{ 'translucent-sheet': translucent, 'fullscreen-sheet': fullscreen }"
    :aria-labelledby="titleId" @cancel.prevent="emit('dismiss')" @click.self="emit('dismiss')">
    <div class="sheet-body">
      <div class="sheet-handle" aria-hidden="true"></div>
      <header class="sheet-heading" :class="{ 'visually-hidden': hideTitle }">
        <h2 :id="titleId">{{ title }}</h2>
        <button v-if="!hideTitle" type="button" class="icon-button" aria-label="关闭" @click="emit('dismiss')"><AppIcon name="close" /></button>
      </header>
      <slot />
    </div>
  </dialog>
</template>
