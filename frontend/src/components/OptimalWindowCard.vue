<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertCircle, ArrowRight, BatteryCharging, CalendarClock, MoonStar } from 'lucide-vue-next'
import type { Charger, OptimalBookingPrefill, OptimalWindowResponse } from '../types/api'
import { formatSlotDateTime, isMidnightCrossover } from '../utils/time'

const props = defineProps<{
  durationHours: number
  chargers?: Charger[]
  selectedChargerId?: string | null
  windowData: OptimalWindowResponse | null
  timezone: string
  loading: boolean
  errorCode: string | null
}>()

const emit = defineEmits<{
  'update:durationHours': [hours: number]
  'update:selectedChargerId': [chargerId: string | null]
  bookWindow: [prefill: OptimalBookingPrefill]
  retry: []
}>()

const { t, locale } = useI18n()

const durations = [1, 2, 3, 4, 5, 6]

const crossesMidnight = computed(() => {
  if (!props.windowData) return false
  return isMidnightCrossover(props.windowData.startTime, props.windowData.endTime, props.timezone)
})

const formattedRange = computed(() => {
  if (!props.windowData) return null
  return {
    start: formatSlotDateTime(props.windowData.startTime, locale.value, props.timezone),
    end: formatSlotDateTime(props.windowData.endTime, locale.value, props.timezone),
  }
})

function onBookClick(): void {
  if (!props.windowData) return
  emit('bookWindow', {
    startTime: props.windowData.startTime,
    durationHours: props.windowData.durationHours,
    chargerId: props.selectedChargerId ?? null,
  })
}

function onChargerChange(event: Event): void {
  const val = (event.target as HTMLSelectElement).value
  emit('update:selectedChargerId', val || null)
}
</script>

<template>
  <section class="flex h-full flex-col justify-between gap-4 p-4 sm:p-5">
    <div class="space-y-4">
      <div class="flex items-center gap-2">
        <BatteryCharging class="h-5 w-5 shrink-0 text-emerald-600 dark:text-emerald-400" />
        <h2 class="text-base font-bold tracking-tight text-slate-900 dark:text-white">
          {{ t('optimal.title') }}
        </h2>
      </div>

      <div class="space-y-3">
        <div class="space-y-1.5">
          <span class="block text-xs font-medium text-slate-600 dark:text-slate-400">
            {{ t('optimal.durationLabel') }}
          </span>
          <div class="grid grid-cols-6 gap-1 rounded-md bg-slate-100/70 p-1 dark:bg-[#181C24]">
            <button
              v-for="hours in durations"
              :key="hours"
              type="button"
              class="min-h-10 rounded px-2 py-1 text-xs font-semibold tabular-nums transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none"
              :class="
                durationHours === hours
                  ? 'bg-white text-slate-900 ring-1 ring-emerald-600/40 dark:bg-[#222733] dark:text-white dark:ring-emerald-500/40'
                  : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white'
              "
              @click="emit('update:durationHours', hours)"
            >
              {{ t('optimal.hoursShort', { n: hours }) }}
            </button>
          </div>
        </div>

        <div v-if="(chargers ?? []).length > 0" class="space-y-1.5">
          <label
            for="optimal-charger-select"
            class="block text-xs font-medium text-slate-600 dark:text-slate-400"
          >
            {{ t('optimal.chargerLabel') }}
          </label>
          <select
            id="optimal-charger-select"
            :value="selectedChargerId ?? ''"
            class="min-h-10 w-full rounded-md border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-900 outline-none transition-colors duration-150 ease-out focus-visible:border-emerald-600 focus-visible:ring-2 focus-visible:ring-emerald-500/30 dark:border-slate-800 dark:bg-[#181C24] dark:text-slate-100"
            @change="onChargerChange"
          >
            <option value="">{{ t('optimal.anyCharger') }}</option>
            <option v-for="c in chargers" :key="c.id" :value="c.id">
              {{ c.code }} · {{ c.name }} ({{ c.powerKw }} kW)
            </option>
          </select>
        </div>
      </div>
    </div>

    <div class="border-t border-slate-200 pt-4 dark:border-slate-800/80">
      <div
        v-if="loading"
        class="h-24 w-full animate-pulse rounded-md bg-slate-100 dark:bg-[#181C24]"
      />

      <div
        v-else-if="errorCode"
        role="alert"
        class="flex flex-wrap items-center justify-between gap-3 rounded-md border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
      >
        <span class="inline-flex items-center gap-2 font-medium">
          <AlertCircle class="h-4 w-4 shrink-0" />
          {{ t(`errors.${errorCode}`, t('errors.GENERIC')) }}
        </span>
        <button
          type="button"
          class="min-h-10 rounded-md bg-rose-600 px-3 py-1.5 font-semibold text-white transition-colors duration-150 ease-out hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none"
          @click="emit('retry')"
        >
          {{ t('app.retry') }}
        </button>
      </div>

      <div v-else-if="windowData && formattedRange" class="space-y-3">
        <div class="flex items-start justify-between gap-3">
          <div class="min-w-0 space-y-1">
            <div class="flex flex-wrap items-center gap-2">
              <span class="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 dark:text-slate-400">
                <CalendarClock class="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />
                {{ t('optimal.bestWindow') }}
              </span>
              <span
                v-if="crossesMidnight"
                class="inline-flex items-center gap-1 rounded bg-slate-100 px-1.5 py-0.5 text-[11px] font-medium text-slate-700 dark:bg-[#181C24] dark:text-slate-300"
              >
                <MoonStar class="h-3 w-3" />
                {{ t('optimal.crossesMidnight') }}
              </span>
            </div>
            <p class="font-mono text-sm font-semibold tabular-nums text-slate-900 dark:text-white">
              {{ formattedRange.start }} → {{ formattedRange.end }}
            </p>
          </div>

          <div class="shrink-0 text-right">
            <p class="font-mono text-2xl font-bold leading-none tabular-nums text-emerald-700 dark:text-emerald-400">
              {{ windowData.cleanEnergyPercentage.toFixed(1) }}%
            </p>
            <p class="mt-1 text-[11px] font-medium text-slate-500 dark:text-slate-400">
              {{ t('optimal.cleanAverage') }}
            </p>
          </div>
        </div>

        <button
          type="button"
          class="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-md bg-emerald-600 px-4 py-2 text-sm font-semibold text-white transition-colors duration-150 ease-out hover:bg-emerald-700 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:ring-offset-2 focus-visible:outline-none dark:focus-visible:ring-offset-[#12151B]"
          @click="onBookClick"
        >
          <span>{{ t('optimal.bookCta') }}</span>
          <ArrowRight class="h-4 w-4" />
        </button>
      </div>

      <p v-else class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('mix.noData') }}
      </p>
    </div>
  </section>
</template>
