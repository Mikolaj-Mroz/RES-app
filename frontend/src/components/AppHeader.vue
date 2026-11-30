<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, Moon, Sun, Zap } from 'lucide-vue-next'
import { useTheme } from '../composables/useTheme'
import { setAppLocale, type AppLocale } from '../i18n'
import { formatSlotDateTime, formatSlotTime } from '../utils/time'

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

const syncedTimeShort = computed(() => {
  if (!props.fetchedAt) return null
  return formatSlotTime(props.fetchedAt, locale.value, props.timezone)
})

function switchLocale(next: AppLocale): void {
  setAppLocale(next)
}
</script>

<template>
  <header
    class="sticky top-0 z-30 border-b border-[#DFDDD4] bg-[#FDFCFA] dark:border-[#262B28] dark:bg-[#141715]"
  >
    <div class="mx-auto flex h-14 max-w-7xl items-center justify-between gap-3 px-3 sm:px-6">
      <div class="flex min-w-0 items-center gap-2">
        <Zap class="h-5 w-5 shrink-0 text-[#0F7652] dark:text-[#22A876]" />
        <h1 class="truncate text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
          {{ t('app.title') }}
        </h1>
        <span class="hidden font-mono text-xs text-[#A39E93] sm:inline dark:text-[#5B635E]">/</span>
        <span class="hidden text-xs font-medium text-[#5C5A54] sm:inline dark:text-[#9A9E99]">
          {{ t('app.subtitle') }}
        </span>
      </div>

      <div class="flex items-center gap-2">
        <span
          class="hidden items-center gap-2 pr-2 font-mono text-[11px] font-medium tabular-nums text-[#5C5A54] md:inline-flex dark:text-[#9A9E99]"
        >
          <span
            class="h-2 w-2 rounded-full"
            :class="staleData ? 'bg-amber-600 dark:bg-amber-400' : 'bg-[#0F7652] dark:bg-[#22A876]'"
          />
          <span v-if="syncedTimeShort">{{ syncedTimeShort }} ·</span>
          <span>{{ t('app.timezoneBadge', { tz: timezone }) }}</span>
        </span>

        <div
          class="inline-flex items-center rounded-md border border-[#DFDDD4] bg-[#EAE8E1] p-0.5 text-xs font-semibold dark:border-[#262B28] dark:bg-[#1B1F1D]"
          role="group"
          :aria-label="t('app.language')"
        >
          <button
            type="button"
            class="min-h-10 min-w-10 rounded px-2 py-1 font-mono transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
            :class="
              locale === 'en'
                ? 'bg-[#FDFCFA] text-[#171614] dark:bg-[#262C29] dark:text-[#F2F1EC]'
                : 'text-[#5C5A54] hover:text-[#171614] dark:text-[#9A9E99] dark:hover:text-[#F2F1EC]'
            "
            @click="switchLocale('en')"
          >
            EN
          </button>
          <button
            type="button"
            class="min-h-10 min-w-10 rounded px-2 py-1 font-mono transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
            :class="
              locale === 'pl'
                ? 'bg-[#FDFCFA] text-[#171614] dark:bg-[#262C29] dark:text-[#F2F1EC]'
                : 'text-[#5C5A54] hover:text-[#171614] dark:text-[#9A9E99] dark:hover:text-[#F2F1EC]'
            "
            @click="switchLocale('pl')"
          >
            PL
          </button>
        </div>

        <button
          type="button"
          class="inline-flex min-h-10 min-w-10 items-center justify-center gap-1.5 rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-2.5 py-1.5 text-xs font-medium text-[#171614] transition-colors duration-150 ease-out hover:bg-[#EAE8E1]/60 focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:border-[#262B28] dark:bg-[#141715] dark:text-[#F2F1EC] dark:hover:bg-[#1B1F1D]"
          :aria-label="isDark ? t('app.themeToLight') : t('app.themeToDark')"
          @click="toggleTheme"
        >
          <Sun v-if="isDark" class="h-4 w-4 text-[#9A9E99]" />
          <Moon v-else class="h-4 w-4 text-[#5C5A54]" />
          <span class="hidden sm:inline">{{ isDark ? t('app.themeToLight') : t('app.themeToDark') }}</span>
        </button>
      </div>
    </div>

    <div
      v-if="staleData"
      class="border-t border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900 sm:px-6 dark:border-amber-900/60 dark:bg-amber-950/60 dark:text-amber-200"
    >
      <div class="mx-auto flex max-w-7xl items-center justify-between gap-3">
        <span class="inline-flex items-center gap-2 font-medium tabular-nums">
          <AlertTriangle class="h-4 w-4 shrink-0 text-amber-600 dark:text-amber-400" />
          {{ t('app.staleBanner', { time: formattedFetchedAt }) }}
        </span>
        <button
          type="button"
          class="min-h-10 shrink-0 rounded-md border border-amber-300 bg-white px-2.5 py-1 font-semibold text-amber-900 transition-colors duration-150 ease-out hover:bg-amber-100 focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:border-amber-700 dark:bg-amber-900/50 dark:text-amber-100 dark:hover:bg-amber-900"
          @click="emit('retry')"
        >
          {{ t('app.retry') }}
        </button>
      </div>
    </div>
  </header>
</template>
