import { reactive, readonly } from 'vue'

const state = reactive({
  title: '',
  subtitle: ''
})

export const usePageHeader = () => {
  const setPageHeader = (title = '', subtitle = '') => {
    state.title = title
    state.subtitle = subtitle
  }

  const clearPageHeader = () => {
    state.title = ''
    state.subtitle = ''
  }

  return {
    pageHeader: readonly(state),
    setPageHeader,
    clearPageHeader
  }
}
