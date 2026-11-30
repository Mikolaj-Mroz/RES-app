<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, Clock, Globe, Moon, Sun, Zap } from 'lucide-vue-next'
import { useTheme } from '../composables/useTheme'
import { setAppLocale, type AppLocale } from '../i18n'
import { formatSlotDateTime } from '../utils/time'

const props = defineProps<{
  timezone: string
  staleData: boolean
  fetchedAt: string | null
}>()

const emit = defineEmits<{
  retry: []
}>()

const { t, locale } = useI18n()
const { isDark, toggleTheme } = useTheme()

const formattedFetchedAt = computed(() => {
  if (!props.fetchedAt) return '—'
  return formatSlotDateTime(props.fetchedAt, locale.value, props.timezone)
})

function switchLocale(next: AppLocale): void {
  setAppLocale(next)
}
</script>

<template>
  <header
    class="sticky top-0 z-30 border-b border-slate-200/80 bg-white/90 backdrop-blur-md dark:border-slate-800 dark:bg-slate-950/90"
  >
    <div class="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-2 px-3 py-2.5 sm:gap-3 sm:px-6 sm:py-3">
      <div class="flex min-w-0 items-center gap-2.5 sm:gap-3">
        <div
          class="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-emerald-600 text-white shadow-sm shadow-emerald-600/25 sm:h-10 sm:w-10"
        >
          <Zap class="h-5 w-5" />
        </div>
        <div class="min-w-0">
          <h1 class="truncate text-base font-bold tracking-tight text-slate-900 sm:text-lg dark:text-white">
            {{ t('app.title') }}
          </h1>
          <p class="hidden text-xs text-slate-500 sm:block dark:text-slate-400">
            {{ t('app.subtitle') }}
          </p>
        </div>
      </div>

      <div class="flex items-center gap-1.5 sm:gap-2">
        <span
          class="hidden items-center gap-1.5 rounded-full border border-slate-200 bg-slate-100 px-3 py-1.5 text-xs font-medium text-slate-700 md:inline-flex dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
        >
          <Clock class="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />
          {{ t('app.timezoneBadge', { tz: timezone }) }}
        </span>

        <div
          class="inline-flex min-h-10 items-center rounded-lg border border-slate-200 bg-slate-100 p-0.5 text-xs font-semibold dark:border-slate-700 dark:bg-slate-900"
          role="group"
          :aria-label="t('app.language')"
        >
          <Globe class="mx-1.5 hidden h-3.5 w-3.5 text-slate-400 sm:block" />
          <button
            type="button"
            class="min-h-9 min-w-9 rounded-md px-2 py-1 transition focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none"
            :class="
              locale === 'en'
                ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-800 dark:text-white'
                : 'text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200'
            "
            @click="switchLocale('en')"
          >
            EN
          </button>
          <button
            type="button"
            class="min-h-9 min-w-9 rounded-md px-2 py-1 transition focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none"
            :class="
              locale === 'pl'
                ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-800 dark:text-white'
                : 'text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200'
            "
            @click="switchLocale('pl')"
          >
            PL
          </button>
        </div>

        <button
          type="button"
          class="inline-flex min-h-10 min-w-10 items-center justify-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
          :aria-label="isDark ? t('app.themeToLight') : t('app.themeToDark')"
          @click="toggleTheme"
        >
          <Sun v-if="isDark" class="h-4 w-4 text-amber-400" />
          <Moon v-else class="h-4 w-4 text-slate-600" />
          <span class="hidden sm:inline">{{ isDark ? t('app.themeToLight') : t('app.themeToDark') }}</span>
        </button>
      </div>
    </div>

    <div
      v-if="staleData"
      class="border-t border-amber-200 bg-amber-50/90 px-4 py-2 text-xs text-amber-900 dark:border-amber-900/60 dark:bg-amber-950/60 dark:text-amber-200"
    >
      <div class="mx-auto flex max-w-7xl items-center justify-between gap-3 sm:px-2">
        <span class="inline-flex items-center gap-2 font-medium">
          <AlertTriangle class="h-4 w-4 shrink-0 text-amber-600 dark:text-amber-400" />
          {{ t('app.staleBanner', { time: formattedFetchedAt }) }}
        </span>
        <button
          type="button"
          class="shrink-0 rounded-md border border-amber-300 bg-white px-2.5 py-1 font-semibold text-amber-900 transition hover:bg-amber-100 dark:border-amber-700 dark:bg-amber-900/50 dark:text-amber-100 dark:hover:bg-amber-900"
          @click="emit('retry')"
        >
          {{ t('app.retry') }}
        </button>
      </div>
    </div>
  </header>
</template>
