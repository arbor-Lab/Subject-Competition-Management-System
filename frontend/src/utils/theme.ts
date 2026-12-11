export const THEME_COLOR_STORAGE_KEY = 'scms-theme-color'
export const DEFAULT_THEME_COLOR = 'indigo'

export interface ThemePreset {
  id: string
  label: string
  labelEn: string
  primary: string
  strong: string
  soft: string
}

export const THEME_PRESETS: ThemePreset[] = [
  {
    id: 'indigo',
    label: '竞赛靛蓝',
    labelEn: 'Indigo',
    primary: '#5856e9',
    strong: '#4338ca',
    soft: '#e0e7ff'
  },
  {
    id: 'ocean',
    label: '深海蓝',
    labelEn: 'Ocean',
    primary: '#0f6cbd',
    strong: '#0a4f8c',
    soft: '#d7ecff'
  },
  {
    id: 'emerald',
    label: '成长绿',
    labelEn: 'Emerald',
    primary: '#0f9f6e',
    strong: '#0b7a55',
    soft: '#d8f6ea'
  },
  {
    id: 'sunset',
    label: '日曜橙',
    labelEn: 'Sunset',
    primary: '#ea580c',
    strong: '#c2410c',
    soft: '#ffedd5'
  },
  {
    id: 'rose',
    label: '学院玫红',
    labelEn: 'Rose',
    primary: '#e11d48',
    strong: '#be123c',
    soft: '#ffe4eb'
  }
]

const clamp = (value: number) => Math.max(0, Math.min(255, Math.round(value)))

const hexToRgb = (hex: string) => {
  const normalized = hex.replace('#', '')
  const value = normalized.length === 3
    ? normalized.split('').map(char => char + char).join('')
    : normalized

  const int = Number.parseInt(value, 16)

  return {
    r: (int >> 16) & 255,
    g: (int >> 8) & 255,
    b: int & 255
  }
}

const rgbToHex = ({ r, g, b }: { r: number; g: number; b: number }) => {
  return `#${[r, g, b].map(channel => clamp(channel).toString(16).padStart(2, '0')).join('')}`
}

const mixHex = (hex: string, target: string, ratio: number) => {
  const base = hexToRgb(hex)
  const targetRgb = hexToRgb(target)

  return rgbToHex({
    r: base.r + (targetRgb.r - base.r) * ratio,
    g: base.g + (targetRgb.g - base.g) * ratio,
    b: base.b + (targetRgb.b - base.b) * ratio
  })
}

const withAlpha = (hex: string, alpha: number) => {
  const { r, g, b } = hexToRgb(hex)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

export const getThemePreset = (id?: string | null) => {
  return THEME_PRESETS.find(item => item.id === id) || THEME_PRESETS[0]
}

export const getStoredThemeColor = () => {
  if (typeof window === 'undefined') return DEFAULT_THEME_COLOR
  return localStorage.getItem(THEME_COLOR_STORAGE_KEY) || DEFAULT_THEME_COLOR
}

export const persistThemeColor = (id: string) => {
  if (typeof window === 'undefined') return
  localStorage.setItem(THEME_COLOR_STORAGE_KEY, getThemePreset(id).id)
}

export const applyThemeColor = (id?: string | null) => {
  if (typeof document === 'undefined') return

  const preset = getThemePreset(id)
  const root = document.documentElement
  const primaryLight3 = mixHex(preset.primary, '#ffffff', 0.18)
  const primaryLight5 = mixHex(preset.primary, '#ffffff', 0.32)
  const primaryLight7 = mixHex(preset.primary, '#ffffff', 0.48)
  const primaryLight8 = mixHex(preset.primary, '#ffffff', 0.62)
  const primaryLight9 = mixHex(preset.primary, '#ffffff', 0.82)
  const primaryDark2 = mixHex(preset.primary, '#000000', 0.18)

  root.style.setProperty('--ui-primary', preset.primary)
  root.style.setProperty('--ui-primary-strong', preset.strong)
  root.style.setProperty('--ui-primary-soft', preset.soft)
  root.style.setProperty('--ui-primary-rgb', `${hexToRgb(preset.primary).r} ${hexToRgb(preset.primary).g} ${hexToRgb(preset.primary).b}`)
  root.style.setProperty('--ui-avatar-bg', preset.soft)
  root.style.setProperty('--ui-avatar-text', preset.strong)
  root.style.setProperty('--ui-primary-shadow', withAlpha(preset.primary, 0.26))

  root.style.setProperty('--el-color-primary', preset.primary)
  root.style.setProperty('--el-color-primary-dark-2', primaryDark2)
  root.style.setProperty('--el-color-primary-light-3', primaryLight3)
  root.style.setProperty('--el-color-primary-light-5', primaryLight5)
  root.style.setProperty('--el-color-primary-light-7', primaryLight7)
  root.style.setProperty('--el-color-primary-light-8', primaryLight8)
  root.style.setProperty('--el-color-primary-light-9', primaryLight9)
}

export const applyStoredThemeColor = () => {
  const themeColor = getStoredThemeColor()
  applyThemeColor(themeColor)
}
