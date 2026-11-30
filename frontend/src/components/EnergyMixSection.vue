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
    <div class="flex items-baseline gap-2">
      <span class="font-mono text-[11px] font-semibold text-[#5C5A54] dark:text-[#9A9E99]">02</span>
      <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
        {{ t('mix.sectionTitle') }}
      </h2>
    </div>

    <div
      v-if="loading"
      aria-busy="true"
      class="grid grid-cols-1 divide-y divide-[#DFDDD4] rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] md:grid-cols-3 md:divide-x md:divide-y-0 dark:divide-[#262B28] dark:border-[#262B28] dark:bg-[#141715]"
    >
      <div v-for="n in 3" :key="n" class="flex flex-col p-4 sm:p-5">
        <div class="flex items-start justify-between gap-2">
          <div class="space-y-1.5">
            <div class="h-4 w-20 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
            <div class="h-3.5 w-24 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
          </div>
          <div class="flex flex-col items-end space-y-1">
            <div class="h-6 w-16 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
            <div class="h-3 w-14 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
          </div>
        </div>
        <div class="my-4 h-3.5 w-full animate-pulse rounded-xs bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
        <div class="space-y-2 border-t border-[#EAE8E1] pt-3 dark:border-[#262B28]">
          <div v-for="row in 4" :key="row" class="flex items-center justify-between gap-2">
            <div class="h-4 w-24 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
            <div class="h-4 w-10 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
          </div>
        </div>
        <div class="mt-2 h-10 w-36 animate-pulse rounded-md bg-[#EAE8E1]/60 dark:bg-[#1B1F1D]/70" />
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
        class="min-h-10 rounded-md border border-rose-300 bg-white px-3 py-1.5 text-xs font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-100 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none dark:border-rose-800 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-950/60"
        @click="emit('retry')"
      >
        {{ t('app.retry') }}
      </button>
    </div>

    <div
      v-else-if="days.length === 0"
      class="rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] px-4 py-6 text-sm text-[#5C5A54] dark:border-[#262B28] dark:bg-[#141715] dark:text-[#9A9E99]"
    >
      {{ t('mix.noData') }}
    </div>

    <div
      v-else
      class="grid grid-cols-1 divide-y divide-[#DFDDD4] overflow-hidden rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] md:grid-cols-3 md:divide-x md:divide-y-0 dark:divide-[#262B28] dark:border-[#262B28] dark:bg-[#141715]"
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
