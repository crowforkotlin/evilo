import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router.js'
import './styles.css'
import './plugins.css'
import './reading.css'

const app = createApp(App).use(router)
router.isReady().then(() => app.mount('#app'))
