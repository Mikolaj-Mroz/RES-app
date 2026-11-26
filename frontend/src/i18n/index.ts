import { createI18n } from 'vue-i18n'
import en from './locales/en.json'
import pl from './locales/pl.json'

export type AppLocale = 'en' | 'pl'

const LOCALE_STORAGE_KEY = 'ev_locale'

export function detectInitialLocale(): AppLocale {
  if (typeof window === 'undefined') return 'en'
  try {
    const saved = window.localStorage.getItem(LOCALE_STORAGE_KEY)
    if (saved === 'en' || saved === 'pl') {
      return saved
    }
    const browserLang = (navigator.language || 'en').toLowerCase()
    return browserLang.startsWith('pl') ? 'pl' : 'en'
  } catch {
    return 'en'
  }
}

const initialLocale = detectInitialLocale()

export const i18n = createI18n({
  legacy: false,
  locale: initialLocale,
  fallbackLocale: 'en',
  messages: {
    en,
    pl,
  },
})

if (typeof document !== 'undefined') {
  document.documentElement.lang = initialLocale
}

export function setAppLocale(locale: AppLocale): void {
  i18n.global.locale.value = locale
  if (typeof document !== 'undefined') {
    document.documentElement.lang = locale
  }
  try {
    window.localStorage.setItem(LOCALE_STORAGE_KEY, locale)
  } catch {
    // Ignore storage failures
  }
}
