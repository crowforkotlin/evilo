<script setup>
import { computed, useId } from 'vue'
import { comicCaption } from '../reader-data.js'

const props = defineProps({
  work: { type: Object, required: true },
  chapter: { type: Number, required: true },
  unit: { type: Number, required: true },
  decorative: Boolean,
})
const id = useId()
const variant = computed(() => (props.chapter + props.unit) % 3)
const caption = computed(() => comicCaption(props.work, props.unit))
const colors = computed(() => {
  const [ink = '#34343c', , mid = '#b1b0b8'] = props.work.colors ?? []
  return { '--comic-ink': ink, '--comic-mid': mid }
})
</script>

<template>
  <svg class="comic-page" viewBox="0 0 480 680" :style="colors" focusable="false"
    :role="decorative ? undefined : 'img'" :aria-hidden="decorative || undefined"
    :aria-label="decorative ? undefined : `第 ${unit + 1} 页：${caption}`">
    <defs>
      <pattern :id="`${id}-dots`" width="6" height="6" patternUnits="userSpaceOnUse">
        <circle cx="1.5" cy="1.5" r="1" fill="var(--comic-ink)" opacity=".35" />
      </pattern>
      <symbol :id="`${id}-scene`" viewBox="0 0 440 240" preserveAspectRatio="xMidYMid slice">
        <path fill="#dfd9cd" d="M0 0h440v240H0z" />
        <circle :cx="unit % 2 ? 142 : 322" cy="57" r="37" fill="#faf5e7" />
        <path fill="var(--comic-mid)" d="M0 123 56 84l73 36 77-67 55 51 54-20 125 43v113H0z" />
        <path :fill="`url(#${id}-dots)`" d="M0 123 56 84l73 36 77-67 55 51 54-20 125 43v113H0z" />
        <path fill="var(--comic-ink)" d="M0 161 440 126v114H0z" />
        <path d="M0 186l440-50M0 224l440-74M94 240l346-82M237 240l203-76" stroke="#eee6d6" stroke-width="3" />
        <path d="M42 53h129m-90 14h41m228 43h41" stroke="var(--comic-ink)" stroke-width="2" opacity=".55" />
        <g :transform="`translate(${26 + unit * 10} 0)`" fill="var(--comic-ink)">
          <path d="M82 68h7v90h-7zM78 69h39v5H78zM112 73h12l4 8h-20z" />
          <path d="M218 131c-12 0-14 11-15 24l-7 36h12l9-29 8 29h11l-8-34c-1-17-2-26-10-26Z" />
          <circle cx="218" cy="121" r="10" />
          <path d="M227 153h15v17h-15z" fill="var(--comic-mid)" />
        </g>
      </symbol>
      <symbol :id="`${id}-close`" viewBox="0 0 240 200" preserveAspectRatio="xMidYMid slice">
        <path fill="var(--comic-mid)" d="M0 0h240v200H0z" />
        <path :fill="`url(#${id}-dots)`" d="M0 0h240v200H0z" />
        <path d="M-19 182 110 72l158 35v93H-19z" fill="var(--comic-ink)" />
        <g transform="rotate(-12 130 98)">
          <path d="M56 53h143v25a13 13 0 0 0 0 26v29H56v-29a13 13 0 0 0 0-26z" fill="#f6f0e2" stroke="var(--comic-ink)" stroke-width="3" />
          <path d="M76 75h81M76 92h50m-50 18h62m31 10V66" stroke="var(--comic-ink)" stroke-width="3" />
        </g>
      </symbol>
    </defs>
    <path fill="#f2eee4" d="M0 0h480v680H0z" />
    <g v-if="variant === 0">
      <use :href="`#${id}-scene`" x="20" y="23" width="440" height="249" />
      <use :href="`#${id}-close`" x="20" y="284" width="209" height="180" />
      <use :href="`#${id}-scene`" x="241" y="284" width="219" height="180" />
      <use :href="`#${id}-close`" x="20" y="476" width="440" height="158" />
      <path d="M20 23h440v249H20zM20 284h209v180H20zM241 284h219v180H241zM20 476h440v158H20z" class="comic-frames" />
    </g>
    <g v-else-if="variant === 1">
      <use :href="`#${id}-close`" x="20" y="23" width="440" height="152" />
      <use :href="`#${id}-scene`" x="20" y="187" width="440" height="447" />
      <path d="M20 23h440v152H20zM20 187h440v447H20z" class="comic-frames" />
    </g>
    <g v-else>
      <use :href="`#${id}-scene`" x="20" y="23" width="206" height="258" />
      <use :href="`#${id}-close`" x="238" y="23" width="222" height="258" />
      <use :href="`#${id}-scene`" x="20" y="293" width="440" height="341" />
      <path d="M20 23h206v258H20zM238 23h222v258H238zM20 293h440v341H20z" class="comic-frames" />
    </g>
    <rect x="188" y="545" width="244" height="53" rx="13" fill="#faf5e7" stroke="var(--comic-ink)" stroke-width="2.5" />
    <path d="m394 598 16 12-3-12" fill="#faf5e7" stroke="var(--comic-ink)" stroke-width="2.5" />
    <text x="310" y="579" text-anchor="middle" fill="var(--comic-ink)" font-size="17">{{ caption }}</text>
    <text x="240" y="659" text-anchor="middle" fill="var(--comic-ink)" font-size="12">{{ String(unit + 1).padStart(2, '0') }}</text>
  </svg>
</template>

<style scoped>
.comic-page { display: block; inline-size: 100%; block-size: auto; aspect-ratio: 12 / 17; }
.comic-frames { fill: none; stroke: var(--comic-ink); stroke-width: 3; }
</style>
