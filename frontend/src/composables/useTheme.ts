import { ref } from 'vue'

const THEME_STORAGE_KEY = 'ev_theme'

function readInitialDark(): boolean {
  if (typeof window === 'undefined') return false
  try {
    const saved = window.localStorage.getItem(THEME_STORAGE_KEY)
    if (saved === 'dark') return true
    if (saved === 'light') return false
    return window.matchMedia('(prefers-color-scheme: dark)').matches
  } catch {
    return false
  }
}

const isDark = ref<boolean>(readInitialDark())

function applyThemeClass(dark: boolean): void {
  if (typeof document !== 'undefined') {
    document.documentElement.classList.toggle('dark', dark)
  }
}

applyThemeClass(isDark.value)

export function useTheme() {
  function toggleTheme(): void {
    isDark.value = !isDark.value
    applyThemeClass(isDark.value)
    try {
      window.localStorage.setItem(THEME_STORAGE_KEY, isDark.value ? 'dark' : 'light')
    } catch {
      // Ignore storage failures in restricted contexts
    }
  }

  return {
    isDark,
    toggleTheme,
  }
}
