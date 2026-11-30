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
  <section class="space-y-4">
    <div>
      <h2 class="text-xl font-bold tracking-tight text-slate-900 dark:text-white">
        {{ t('mix.sectionTitle') }}
      </h2>
    </div>

    <div v-if="loading" class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <div
        v-for="n in 3"
        :key="n"
        class="h-80 animate-pulse rounded-2xl border border-slate-200 bg-white/70 p-5 dark:border-slate-800 dark:bg-slate-900/70"
      />
    </div>

    <div
      v-else-if="errorCode"
      class="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/50 dark:text-rose-200"
    >
      <span class="inline-flex items-center gap-2 font-medium">
        <AlertCircle class="h-4 w-4 shrink-0" />
        {{ t(`errors.${errorCode}`, t('errors.GENERIC')) }}
      </span>
      <button
        type="button"
        class="min-h-10 rounded-lg bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none"
        @click="emit('retry')"
      >
        {{ t('app.retry') }}
      </button>
    </div>

    <div v-else class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <DailyMixCard
        v-for="(day, index) in days"
        :key="day.date"
        :day="day"
        :day-index="index"
      />
    </div>
  </section>
</template>
