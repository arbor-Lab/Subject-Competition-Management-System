const STORAGE_KEY = 'user'

type StorageKind = 'session' | 'local'

function readFromStorage(storage: Storage): any | null {
  const raw = storage.getItem(STORAGE_KEY)
  if (!raw || raw === 'undefined' || raw === 'null') {
    return null
  }

  try {
    return JSON.parse(raw)
  } catch (error) {
    console.error('Failed to parse stored user', error)
    storage.removeItem(STORAGE_KEY)
    return null
  }
}

export function getStoredUserWithSource(): { user: any | null; source: StorageKind | null } {
  const sessionUser = readFromStorage(sessionStorage)
  if (sessionUser) {
    return { user: sessionUser, source: 'session' }
  }

  const localUser = readFromStorage(localStorage)
  if (localUser) {
    return { user: localUser, source: 'local' }
  }

  return { user: null, source: null }
}

export function getStoredUser(): any | null {
  return getStoredUserWithSource().user
}

export function persistUser(user: any, rememberMe = false) {
  const serialized = JSON.stringify(user)
  if (rememberMe) {
    localStorage.setItem(STORAGE_KEY, serialized)
    sessionStorage.removeItem(STORAGE_KEY)
    return
  }

  sessionStorage.setItem(STORAGE_KEY, serialized)
  localStorage.removeItem(STORAGE_KEY)
}

export function clearStoredUser() {
  sessionStorage.removeItem(STORAGE_KEY)
  localStorage.removeItem(STORAGE_KEY)
}
