<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertCircle, ArrowRight, BatteryCharging, CalendarClock, MoonStar } from 'lucide-vue-next'
import type { Charger, OptimalBookingPrefill, OptimalWindowResponse } from '../types/api'
import { formatSlotDateTime, isMidnightCrossover } from '../utils/time'

const props = defineProps<{
  durationHours: number
  chargers?: Charger[]
  chargersLoading?: boolean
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
        <BatteryCharging class="h-5 w-5 shrink-0 text-[#0F7652] dark:text-[#22A876]" />
        <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
          {{ t('optimal.title') }}
        </h2>
      </div>

      <div class="space-y-3">
        <div class="space-y-1.5">
          <span class="block text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
            {{ t('optimal.durationLabel') }}
          </span>
          <div class="grid grid-cols-6 gap-1 rounded-md bg-[#EAE8E1] p-1 dark:bg-[#1B1F1D]">
            <button
              v-for="hours in durations"
              :key="hours"
              type="button"
              class="min-h-10 rounded px-2 py-1 font-mono text-xs font-semibold tabular-nums transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
              :class="
                durationHours === hours
                  ? 'bg-[#FDFCFA] text-[#171614] ring-1 ring-[#0F7652]/40 dark:bg-[#262C29] dark:text-[#F2F1EC] dark:ring-[#22A876]/40'
                  : 'text-[#5C5A54] hover:bg-[#FDFCFA]/60 hover:text-[#171614] dark:text-[#9A9E99] dark:hover:bg-[#262C29]/60 dark:hover:text-[#F2F1EC]'
              "
              @click="emit('update:durationHours', hours)"
            >
              {{ t('optimal.hoursShort', { n: hours }) }}
            </button>
          </div>
        </div>

        <div v-if="chargersLoading || (chargers ?? []).length > 0" class="space-y-1.5">
          <label
            for="optimal-charger-select"
            class="block text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]"
          >
            {{ t('optimal.chargerLabel') }}
          </label>
          <div
            v-if="chargersLoading && (chargers ?? []).length === 0"
            class="h-10 w-full animate-pulse rounded-md bg-[#EAE8E1] dark:bg-[#1B1F1D]"
            aria-busy="true"
          />
          <select
            v-else
            id="optimal-charger-select"
            :value="selectedChargerId ?? ''"
            class="min-h-10 w-full rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-3 py-1.5 text-xs font-medium text-[#171614] outline-none transition-colors duration-150 ease-out focus-visible:border-[#0F7652] focus-visible:ring-2 focus-visible:ring-[#0F7652]/30 dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#F2F1EC]"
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

    <div class="border-t border-[#DFDDD4] pt-4 dark:border-[#262B28]">
      <div v-if="loading" class="space-y-3" aria-busy="true">
        <div class="flex items-start justify-between gap-3">
          <div class="space-y-2">
            <div class="h-3.5 w-28 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
            <div class="h-5 w-52 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
          </div>
          <div class="flex flex-col items-end space-y-1.5">
            <div class="h-6 w-16 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
            <div class="h-3 w-14 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
          </div>
        </div>
        <div class="h-11 w-full animate-pulse rounded-md bg-[#EAE8E1] dark:bg-[#1B1F1D]" />
      </div>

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
          class="min-h-10 rounded-md border border-rose-300 bg-white px-3 py-1.5 font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-100 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none dark:border-rose-800 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-950/60"
          @click="emit('retry')"
        >
          {{ t('app.retry') }}
        </button>
      </div>

      <div v-else-if="windowData && formattedRange" class="space-y-3">
        <div class="flex items-start justify-between gap-3">
          <div class="min-w-0 space-y-1">
            <div class="flex flex-wrap items-center gap-2">
              <span class="inline-flex items-center gap-1.5 text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
                <CalendarClock class="h-3.5 w-3.5 text-[#0F7652] dark:text-[#22A876]" />
                {{ t('optimal.bestWindow') }}
              </span>
              <span
                v-if="crossesMidnight"
                class="inline-flex items-center gap-1 rounded bg-[#EAE8E1] px-1.5 py-0.5 text-[11px] font-medium text-[#5C5A54] dark:bg-[#1B1F1D] dark:text-[#9A9E99]"
              >
                <MoonStar class="h-3 w-3" />
                {{ t('optimal.crossesMidnight') }}
              </span>
            </div>
            <p class="font-mono text-sm font-semibold tabular-nums text-[#171614] dark:text-[#F2F1EC]">
              {{ formattedRange.start }} → {{ formattedRange.end }}
            </p>
          </div>

          <div class="shrink-0 text-right">
            <p class="font-mono text-2xl font-bold leading-none tabular-nums text-[#0F7652] dark:text-[#22A876]">
              {{ windowData.cleanEnergyPercentage.toFixed(1) }}%
            </p>
            <p class="mt-1 text-[11px] font-medium text-[#5C5A54] dark:text-[#9A9E99]">
              {{ t('optimal.cleanAverage') }}
            </p>
          </div>
        </div>

        <button
          type="button"
          class="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-md bg-[#0F7652] px-4 py-2 text-sm font-semibold text-white transition-colors duration-150 ease-out hover:bg-[#0B5D40] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:ring-offset-2 focus-visible:outline-none dark:focus-visible:ring-offset-[#141715]"
          @click="onBookClick"
        >
          <span>{{ t('optimal.bookCta') }}</span>
          <ArrowRight class="h-4 w-4" />
        </button>
      </div>

      <p v-else class="text-xs text-[#5C5A54] dark:text-[#9A9E99]">
        {{ t('mix.noData') }}
      </p>
    </div>
  </section>
</template>
