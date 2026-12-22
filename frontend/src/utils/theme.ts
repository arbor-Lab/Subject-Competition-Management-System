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

const toRgbTriplet = (hex: string) => {
  const { r, g, b } = hexToRgb(hex)
  return `${r} ${g} ${b}`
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

  const scale50 = mixHex(preset.primary, '#ffffff', 0.92)
  const scale100 = preset.soft
  const scale200 = mixHex(preset.primary, '#ffffff', 0.72)
  const scale300 = mixHex(preset.primary, '#ffffff', 0.52)
  const scale400 = mixHex(preset.primary, '#ffffff', 0.28)
  const scale500 = mixHex(preset.primary, '#ffffff', 0.12)
  const scale700 = mixHex(preset.primary, preset.strong, 0.5)
  const scale800 = preset.strong
  const scale900 = mixHex(preset.strong, '#0f172a', 0.24)
  const scale950 = mixHex(preset.strong, '#0f172a', 0.55)

  // Only set base dynamic accent tokens inline so Light (:root) and Dark (html.dark)
  // semantic tokens and Element Plus --el-color-primary-* variables automatically
  // recompute via CSS color-mix() whenever theme mode toggles.
  root.style.setProperty('--ui-accent-base', preset.primary)
  root.style.setProperty('--ui-accent-strong-base', preset.strong)
  root.style.setProperty('--ui-primary-rgb', toRgbTriplet(preset.primary))
  root.style.setProperty('--ui-primary-50-rgb', toRgbTriplet(scale50))
  root.style.setProperty('--ui-primary-100-rgb', toRgbTriplet(scale100))
  root.style.setProperty('--ui-primary-200-rgb', toRgbTriplet(scale200))
  root.style.setProperty('--ui-primary-300-rgb', toRgbTriplet(scale300))
  root.style.setProperty('--ui-primary-400-rgb', toRgbTriplet(scale400))
  root.style.setProperty('--ui-primary-500-rgb', toRgbTriplet(scale500))
  root.style.setProperty('--ui-primary-700-rgb', toRgbTriplet(scale700))
  root.style.setProperty('--ui-primary-800-rgb', toRgbTriplet(scale800))
  root.style.setProperty('--ui-primary-900-rgb', toRgbTriplet(scale900))
  root.style.setProperty('--ui-primary-950-rgb', toRgbTriplet(scale950))
}

export const applyStoredThemeColor = () => {
  const themeColor = getStoredThemeColor()
  applyThemeColor(themeColor)
}
