import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

export function usePageSheet() {
  const route = useRoute()
  const router = useRouter()
  const sheet = computed(() => route.query.panel)
  let closing = false
  watch(() => route.fullPath, () => { closing = false })

  function openSheet(panel) {
    if (sheet.value === panel) return
    const target = { path: route.path, query: { ...route.query, panel } }
    if (sheet.value) router.replace(target)
    else router.push(target)
  }

  function closeSheet() {
    if (!sheet.value || closing) return
    closing = true
    const { panel: _panel, ...query } = route.query
    const target = { path: route.path, query }
    if (router.options.history.state.back === router.resolve(target).fullPath) router.back()
    else router.replace(target).finally(() => { closing = false })
  }

  return { sheet, openSheet, closeSheet }
}
