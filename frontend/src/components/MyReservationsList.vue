<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { CalendarPlus, Download, FileSpreadsheet, ListChecks, XCircle } from 'lucide-vue-next'
import type { Reservation } from '../types/api'
import {
  downloadTextFile,
  generateReservationsCsv,
  generateReservationsIcs,
} from '../utils/export'
import { formatSlotDateTime } from '../utils/time'

const props = defineProps<{
  reservations: Reservation[]
  timezone: string
  loading: boolean
  cancellingId: string | null
}>()

const emit = defineEmits<{
  cancelReservation: [reservationId: string]
  focusBooking: []
}>()

const { t, locale } = useI18n()

const activeReservations = computed(() =>
  props.reservations.filter((r) => r.status === 'ACTIVE')
)

function exportAllIcs(): void {
  if (activeReservations.value.length === 0) return
  downloadTextFile(
    'ev-reservations.ics',
    generateReservationsIcs(activeReservations.value),
    'text/calendar;charset=utf-8'
  )
}

function exportSingleIcs(res: Reservation): void {
  downloadTextFile(
    `ev-reservation-${res.chargerCode.toLowerCase()}.ics`,
    generateReservationsIcs([res]),
    'text/calendar;charset=utf-8'
  )
}

function exportCsv(): void {
  if (props.reservations.length === 0) return
  downloadTextFile(
    'ev-reservations.csv',
    generateReservationsCsv(props.reservations, locale.value, props.timezone),
    'text/csv;charset=utf-8'
  )
}
</script>

<template>
  <section
    class="rounded-lg border border-slate-200 bg-white dark:border-slate-800/80 dark:bg-[#12151B]"
  >
    <div class="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-4 py-3.5 sm:px-5 dark:border-slate-800/80">
      <div class="flex items-center gap-2">
        <ListChecks class="h-5 w-5 shrink-0 text-emerald-600 dark:text-emerald-400" />
        <h3 class="text-base font-bold text-slate-900 dark:text-white">
          {{ t('reservations.mineTitle') }}
        </h3>
      </div>

      <div class="flex flex-wrap items-center gap-1.5">
        <button
          type="button"
          :disabled="activeReservations.length === 0"
          class="inline-flex min-h-10 items-center gap-1.5 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition-colors duration-150 ease-out hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-45 dark:border-slate-800 dark:bg-[#12151B] dark:text-slate-200 dark:hover:bg-[#181C24]"
          @click="exportAllIcs"
        >
          <Download class="h-3.5 w-3.5" />
          {{ t('reservations.exportIcs') }}
        </button>
        <button
          type="button"
          :disabled="reservations.length === 0"
          class="inline-flex min-h-10 items-center gap-1.5 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition-colors duration-150 ease-out hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-45 dark:border-slate-800 dark:bg-[#12151B] dark:text-slate-200 dark:hover:bg-[#181C24]"
          @click="exportCsv"
        >
          <FileSpreadsheet class="h-3.5 w-3.5" />
          {{ t('reservations.exportCsv') }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="space-y-2 p-4 sm:p-5">
      <div class="h-16 animate-pulse rounded-md bg-slate-100 dark:bg-[#181C24]" />
    </div>

    <div
      v-else-if="reservations.length === 0"
      class="flex flex-col items-start gap-3 p-4 text-xs text-slate-600 sm:p-5 dark:text-slate-400"
    >
      <p>{{ t('reservations.noBookings') }}</p>
      <button
        type="button"
        class="inline-flex min-h-10 items-center rounded-md border border-slate-200 bg-white px-3 py-1.5 font-semibold text-slate-800 transition-colors duration-150 ease-out hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:border-slate-800 dark:bg-[#181C24] dark:text-slate-200 dark:hover:bg-[#222733]"
        @click="emit('focusBooking')"
      >
        {{ t('reservations.createFirstCta') }}
      </button>
    </div>

    <ul v-else class="divide-y divide-slate-200 dark:divide-slate-800/80">
      <li
        v-for="item in reservations"
        :key="item.id"
        class="flex flex-col gap-3 px-4 py-3.5 sm:flex-row sm:items-center sm:justify-between sm:px-5"
      >
        <div class="min-w-0 space-y-1">
          <div class="flex flex-wrap items-center gap-2">
            <span class="font-mono text-xs font-bold text-emerald-700 dark:text-emerald-400">
              {{ item.chargerCode }}
            </span>
            <span class="truncate text-sm font-semibold text-slate-900 dark:text-white">
              {{ item.chargerName }}
            </span>
            <span
              class="rounded bg-emerald-50 px-1.5 py-0.5 text-[10px] font-semibold text-emerald-700 dark:bg-emerald-950/70 dark:text-emerald-300"
            >
              {{ t('reservations.statusActive') }}
            </span>
          </div>
          <p class="text-xs tabular-nums text-slate-500 dark:text-slate-400">
            {{ item.chargerLocation }} · {{ item.chargerPowerKw }} kW ({{ item.chargerConnectorType }})
          </p>
          <p class="font-mono text-xs font-medium tabular-nums text-slate-800 dark:text-slate-200">
            {{ formatSlotDateTime(item.startTime, locale, timezone) }} →
            {{ formatSlotDateTime(item.endTime, locale, timezone) }}
            <span class="text-slate-500 dark:text-slate-400">({{ t('optimal.hoursShort', { n: item.durationHours }) }})</span>
          </p>
        </div>

        <div class="flex flex-wrap items-center gap-2 self-stretch sm:shrink-0 sm:self-center">
          <button
            type="button"
            class="inline-flex min-h-10 flex-1 items-center justify-center gap-1 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition-colors duration-150 ease-out hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none sm:flex-none dark:border-slate-800 dark:bg-[#12151B] dark:text-slate-200 dark:hover:bg-[#181C24]"
            :title="t('reservations.downloadIcsItem')"
            @click="exportSingleIcs(item)"
          >
            <CalendarPlus class="h-3.5 w-3.5" />
            <span>.ics</span>
          </button>
          <button
            type="button"
            :disabled="cancellingId === item.id"
            class="inline-flex min-h-10 flex-1 items-center justify-center gap-1 rounded-md border border-rose-200 bg-white px-2.5 py-1.5 text-xs font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none disabled:opacity-50 sm:flex-none dark:border-rose-900/60 dark:bg-[#12151B] dark:text-rose-400 dark:hover:bg-rose-600 dark:hover:text-white"
            @click="emit('cancelReservation', item.id)"
          >
            <XCircle class="h-3.5 w-3.5" />
            <span>{{ cancellingId === item.id ? t('reservations.cancelling') : t('reservations.cancel') }}</span>
          </button>
        </div>
      </li>
    </ul>
  </section>
</template>
