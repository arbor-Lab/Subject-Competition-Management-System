import { readonly, ref } from 'vue'

const ENABLED_KEY = 'scms.aiAssistantFloating.enabled'
const POSITION_KEY = 'scms.aiAssistantFloating.position'

export interface AiAssistantFloatingPosition {
  right: number
  bottom: number
}

const readEnabled = () => {
  if (typeof window === 'undefined') return true
  const stored = window.localStorage.getItem(ENABLED_KEY)
  if (stored === null) return true
  return stored !== 'false'
}

const enabledState = ref(readEnabled())

export const useAiAssistantFloating = () => {
  const setAiAssistantFloatingEnabled = (value: boolean) => {
    enabledState.value = value
    if (typeof window !== 'undefined') {
      window.localStorage.setItem(ENABLED_KEY, String(value))
    }
  }

  const getStoredAiAssistantPosition = (): AiAssistantFloatingPosition | null => {
    if (typeof window === 'undefined') return null
    const raw = window.localStorage.getItem(POSITION_KEY)
    if (!raw) return null

    try {
      const parsed = JSON.parse(raw)
      if (typeof parsed?.right === 'number' && typeof parsed?.bottom === 'number') {
        return {
          right: parsed.right,
          bottom: parsed.bottom
        }
      }
    } catch (error) {
      console.warn('Failed to parse ai assistant floating position', error)
    }

    return null
  }

  const persistAiAssistantPosition = (position: AiAssistantFloatingPosition) => {
    if (typeof window === 'undefined') return
    window.localStorage.setItem(POSITION_KEY, JSON.stringify(position))
  }

  return {
    aiAssistantFloatingEnabled: readonly(enabledState),
    setAiAssistantFloatingEnabled,
    getStoredAiAssistantPosition,
    persistAiAssistantPosition
  }
}
