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
  <section
    class="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs sm:p-5 dark:border-slate-800 dark:bg-slate-900"
  >
    <div class="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
      <div class="space-y-3">
        <div class="flex items-center gap-2.5">
          <div
            class="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300"
          >
            <BatteryCharging class="h-5 w-5" />
          </div>
          <div>
            <h2 class="text-lg font-bold tracking-tight text-slate-900 dark:text-white">
              {{ t('optimal.title') }}
            </h2>
          </div>
        </div>

        <div class="flex flex-col gap-3 sm:flex-row sm:flex-wrap sm:items-center sm:gap-4">
          <div class="flex flex-col gap-1.5 sm:flex-row sm:items-center sm:gap-2">
            <span class="text-xs font-semibold text-slate-600 dark:text-slate-300">
              {{ t('optimal.durationLabel') }}
            </span>
            <div class="grid w-full grid-cols-6 rounded-xl bg-slate-100 p-1 sm:inline-flex sm:w-auto dark:bg-slate-950">
              <button
                v-for="hours in durations"
                :key="hours"
                type="button"
                class="min-h-10 rounded-lg px-2 py-1.5 text-xs font-semibold transition focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none sm:min-w-10 sm:px-3"
                :class="
                  durationHours === hours
                    ? 'bg-white text-slate-900 shadow-xs ring-1 ring-emerald-500/40 dark:bg-slate-800 dark:text-white'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white'
                "
                @click="emit('update:durationHours', hours)"
              >
                {{ t('optimal.hoursShort', { n: hours }) }}
              </button>
            </div>
          </div>

          <div v-if="(chargers ?? []).length > 0" class="flex flex-col gap-1.5 sm:flex-row sm:items-center sm:gap-2">
            <label
              for="optimal-charger-select"
              class="text-xs font-semibold text-slate-600 dark:text-slate-300"
            >
              {{ t('optimal.chargerLabel') }}
            </label>
            <select
              id="optimal-charger-select"
              :value="selectedChargerId ?? ''"
              class="min-h-10 w-full rounded-xl border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 outline-none focus-visible:ring-2 focus-visible:ring-emerald-500 sm:w-auto dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200"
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

      <div
        v-if="loading"
        class="h-24 w-full animate-pulse rounded-xl bg-slate-100 lg:w-80 dark:bg-slate-800/70"
      />

      <div
        v-else-if="errorCode"
        role="alert"
        class="flex items-center justify-between gap-3 rounded-xl bg-rose-50 px-4 py-3 text-xs text-rose-800 dark:bg-rose-950/50 dark:text-rose-200"
      >
        <span class="inline-flex items-center gap-2 font-medium">
          <AlertCircle class="h-4 w-4 shrink-0" />
          {{ t(`errors.${errorCode}`, t('errors.GENERIC')) }}
        </span>
        <button
          type="button"
          class="min-h-10 rounded-lg bg-rose-600 px-3 py-1.5 font-semibold text-white transition hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none"
          @click="emit('retry')"
        >
          {{ t('app.retry') }}
        </button>
      </div>

      <div
        v-else-if="windowData && formattedRange"
        class="flex flex-col gap-4 rounded-xl bg-emerald-50/75 p-4 sm:flex-row sm:items-center dark:bg-emerald-950/35"
      >
        <div class="space-y-1">
          <div class="flex flex-wrap items-center gap-2">
            <span class="inline-flex items-center gap-1 text-xs font-semibold text-emerald-800 dark:text-emerald-300">
              <CalendarClock class="h-3.5 w-3.5" />
              {{ t('optimal.bestWindow') }}
            </span>
            <span
              v-if="crossesMidnight"
              class="inline-flex items-center gap-1 rounded-full bg-indigo-100 px-2 py-0.5 text-[11px] font-medium text-indigo-800 dark:bg-indigo-950 dark:text-indigo-300"
            >
              <MoonStar class="h-3 w-3" />
              {{ t('optimal.crossesMidnight') }}
            </span>
          </div>
          <p class="font-mono text-sm font-semibold tabular-nums text-slate-900 dark:text-white">
            {{ formattedRange.start }} → {{ formattedRange.end }}
          </p>
          <p class="text-xs text-slate-600 dark:text-slate-300">
            {{ t('optimal.cleanAverage') }}:
            <span class="font-mono font-bold tabular-nums text-emerald-700 dark:text-emerald-400">
              {{ windowData.cleanEnergyPercentage.toFixed(1) }}%
            </span>
          </p>
        </div>

        <button
          type="button"
          class="inline-flex min-h-11 items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-xs font-semibold text-white shadow-sm transition hover:bg-emerald-700 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:ring-offset-2 focus-visible:outline-none active:scale-[0.99] dark:focus-visible:ring-offset-slate-900"
          @click="onBookClick"
        >
          <span>{{ t('optimal.bookCta') }}</span>
          <ArrowRight class="h-4 w-4" />
        </button>
      </div>
    </div>
  </section>
</template>
