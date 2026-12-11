import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/theme-chalk/dark/css-vars.css'
import './style.css'
import App from './App.vue'
import router from './router'
import i18n from './i18n'
import { applyStoredThemeColor } from '@/utils/theme'
import { installElementPlus } from '@/plugins/element-plus'

applyStoredThemeColor()

const app = createApp(App)

// Global Error Handler for debugging white screen issues
app.config.errorHandler = (err, instance, info) => {
    console.error('Global Error Handler:', err, info)
    const errorDiv = document.createElement('div')
    errorDiv.style.position = 'fixed'
    errorDiv.style.top = '0'
    errorDiv.style.left = '0'
    errorDiv.style.width = '100%'
    errorDiv.style.backgroundColor = '#fee2e2'
    errorDiv.style.color = '#991b1b'
    errorDiv.style.padding = '20px'
    errorDiv.style.zIndex = '9999'
    errorDiv.style.fontFamily = 'monospace'
    errorDiv.style.whiteSpace = 'pre-wrap'
    errorDiv.innerHTML = `<strong>Application Error:</strong><br>${err}<br><small>${info}</small>`
    document.body.appendChild(errorDiv)
    
    // Remove loading screen if error occurs
    const loading = document.getElementById('loading')
    if (loading) loading.remove()
}

app.use(createPinia())
app.use(router)
installElementPlus(app)
app.use(i18n)

app.mount('#app')

// Remove loading screen after mount
const loading = document.getElementById('loading')
if (loading) {
    loading.style.display = 'none'
}
