<script setup>
import { useId } from 'vue'

const selection = defineModel({ required: true })
defineProps({
  title: { type: String, required: true },
  choices: { type: Array, required: true },
  hideTitle: Boolean,
})
const groupName = useId()
</script>

<template>
  <fieldset class="filter-bar" :class="{ 'named-choices': !hideTitle }">
    <legend :class="{ 'visually-hidden': hideTitle }">{{ title }}</legend>
    <label v-for="{ id, label } in choices" :key="id" class="choice-chip">
      <input v-model="selection" type="radio" :name="groupName" :value="id" />
      <span>{{ label }}</span>
    </label>
  </fieldset>
</template>
