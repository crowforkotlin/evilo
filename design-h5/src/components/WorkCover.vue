<script setup>
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import { isReadable } from '../mock-data.js'

const props = defineProps({ work: { type: Object, required: true }, crop: Boolean })
const portrait = computed(() => isReadable(props.work))
const colors = computed(() => {
  const [background, highlight, midtone] = props.work.colors ?? []
  return { '--ink': background, '--light': highlight, '--mid': midtone }
})
</script>

<template>
  <span class="work-cover" :class="portrait ? 'cover-portrait' : 'cover-landscape'" :style="colors" aria-hidden="true">
    <svg v-if="work.art && portrait" viewBox="0 0 240 300" :preserveAspectRatio="crop ? 'xMidYMid slice' : undefined" focusable="false">
      <path fill="var(--ink)" d="M0 0h240v300H0z" />
      <g v-if="work.art === 'moon'">
        <circle cx="146" cy="106" r="65" fill="var(--light)" />
        <path d="M0 193 78 145l40 21 36-40 86 18v156H0Z" fill="var(--mid)" />
        <path d="M0 231 240 160v140H0Z" fill="var(--ink)" />
        <path d="M16 292 240 197M66 300l174-86M119 300l121-66" fill="none" stroke="var(--light)" stroke-width="2" />
        <path d="M29 110h36m-18-18v36m143 53h24" stroke="var(--light)" stroke-width="2" />
      </g>
      <g v-else-if="work.art === 'sea' || work.art === 'canal'">
        <circle cx="168" cy="88" r="44" fill="var(--light)" />
        <path d="M0 169c57-7 84-49 136-40 47 8 66-10 104-37v208H0Z" fill="var(--mid)" />
        <path d="M0 210c77-36 87 23 171-6l69-23v119H0Z" fill="var(--ink)" />
        <path d="M0 254c83-35 101 17 176-12l64-19M20 273c56-20 84 15 153-5" fill="none" stroke="var(--light)" stroke-width="3" />
        <path d="M35 170h63l-11 10H46zM78 122l-27 43h27z" fill="var(--light)" />
      </g>
      <g v-else-if="work.art === 'tower'">
        <path d="M0 199 58 136l41 37 43-62 98 98v91H0Z" fill="var(--mid)" />
        <circle cx="156" cy="75" r="32" fill="var(--light)" />
        <path d="M76 234v-73l38-43 35 43v73Zm-31 0 34-35 21 35Zm99 0 30-49 28 49Z" fill="var(--ink)" />
        <path d="M110 164h11v25h-11zM26 235h187v3H26z" fill="var(--light)" />
        <path d="M37 260h131m18 0h18M60 281h122" stroke="var(--light)" stroke-width="2" opacity=".55" />
      </g>
      <path d="M13 38V13h25m164 274h25v-25" fill="none" stroke="var(--light)" stroke-width="2" opacity=".7" />
    </svg>
    <svg v-else-if="work.art" viewBox="0 0 320 180" :preserveAspectRatio="crop ? 'xMidYMid slice' : undefined" focusable="false">
      <path fill="var(--ink)" d="M0 0h320v180H0z" />
      <g v-if="work.art === 'orbit'">
        <circle cx="194" cy="90" r="63" fill="var(--mid)" />
        <path d="M131 96a63 63 0 0 0 121 17c-51 20-93 15-121-17Z" fill="var(--light)" />
        <ellipse cx="193" cy="90" rx="103" ry="27" transform="rotate(-23 193 90)" fill="none" stroke="var(--light)" stroke-width="3" />
        <path d="M50 61h28M64 47v28m207 75h25m-12-12v24" stroke="var(--light)" stroke-width="2" />
        <path d="M20 126h80m-63 13h41" stroke="var(--mid)" stroke-width="2" />
      </g>
      <g v-else>
        <path fill="none" d="M12 45 42 10m7 62 43-51m13 19 23-26m32 54 40-46m17 13 25-29m-5 74 47-56m-8 89 37-39M25 124l28-33m33 6 33-39" stroke="var(--mid)" stroke-width="3" />
        <path d="M86 114a74 74 0 0 1 148 0q-18-11-37 0-18-11-37 0-18-11-37 0-19-11-37 0Z" fill="var(--light)" />
        <path d="M159 110v36q0 10 9 10 8 0 8-9M51 147h65m88 4h41m-1 12h57" fill="none" stroke="var(--mid)" stroke-width="3" />
      </g>
    </svg>
    <AppIcon v-else name="image" />
  </span>
</template>
