<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { AlertCircle } from 'lucide-vue-next'
import type { DayEnergyMix } from '../types/api'
import DailyMixCard from './DailyMixCard.vue'

defineProps<{
  days: DayEnergyMix[]
  loading: boolean
  errorCode: string | null
}>()

const emit = defineEmits<{
  retry: []
}>()

const { t } = useI18n()
</script>

<template>
  <section class="space-y-3">
    <h2 class="text-base font-bold tracking-tight text-slate-900 dark:text-white">
      {{ t('mix.sectionTitle') }}
    </h2>

    <div
      v-if="loading"
      class="grid grid-cols-1 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white md:grid-cols-3 md:divide-x md:divide-y-0 dark:divide-slate-800/80 dark:border-slate-800/80 dark:bg-[#12151B]"
    >
      <div v-for="n in 3" :key="n" class="space-y-4 p-4 sm:p-5">
        <div class="h-4 w-28 animate-pulse rounded bg-slate-100 dark:bg-[#181C24]" />
        <div class="flex items-center gap-4">
          <div class="h-24 w-24 shrink-0 animate-pulse rounded-full bg-slate-100 dark:bg-[#181C24]" />
          <div class="space-y-2">
            <div class="h-3 w-20 animate-pulse rounded bg-slate-100 dark:bg-[#181C24]" />
            <div class="h-6 w-16 animate-pulse rounded bg-slate-100 dark:bg-[#181C24]" />
          </div>
        </div>
        <div class="space-y-2 pt-2">
          <div class="h-3 w-full animate-pulse rounded bg-slate-100 dark:bg-[#181C24]" />
          <div class="h-3 w-5/6 animate-pulse rounded bg-slate-100 dark:bg-[#181C24]" />
        </div>
      </div>
    </div>

    <div
      v-else-if="errorCode"
      role="alert"
      class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
    >
      <span class="inline-flex items-center gap-2 font-medium">
        <AlertCircle class="h-4 w-4 shrink-0" />
        {{ t(`errors.${errorCode}`, t('errors.GENERIC')) }}
      </span>
      <button
        type="button"
        class="min-h-10 rounded-md bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white transition-colors duration-150 ease-out hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none"
        @click="emit('retry')"
      >
        {{ t('app.retry') }}
      </button>
    </div>

    <div
      v-else-if="days.length === 0"
      class="rounded-lg border border-slate-200 bg-white px-4 py-6 text-sm text-slate-500 dark:border-slate-800/80 dark:bg-[#12151B] dark:text-slate-400"
    >
      {{ t('mix.noData') }}
    </div>

    <div
      v-else
      class="grid grid-cols-1 divide-y divide-slate-200 overflow-hidden rounded-lg border border-slate-200 bg-white md:grid-cols-3 md:divide-x md:divide-y-0 dark:divide-slate-800/80 dark:border-slate-800/80 dark:bg-[#12151B]"
    >
      <DailyMixCard
        v-for="(day, index) in days"
        :key="day.date"
        :day="day"
        :day-index="index"
      />
    </div>
  </section>
</template>
