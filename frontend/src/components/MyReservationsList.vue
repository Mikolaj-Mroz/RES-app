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
  includeCancelled: boolean
  timezone: string
  loading: boolean
  cancellingId: string | null
}>()

const emit = defineEmits<{
  'update:includeCancelled': [value: boolean]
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
    class="space-y-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs sm:p-5 dark:border-slate-800 dark:bg-slate-900"
  >
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div class="flex items-center gap-2">
        <ListChecks class="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
        <h3 class="text-base font-bold text-slate-900 dark:text-white">
          {{ t('reservations.mineTitle') }}
        </h3>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <button
          type="button"
          :disabled="activeReservations.length === 0"
          class="inline-flex min-h-10 items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-45 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
          @click="exportAllIcs"
        >
          <Download class="h-3.5 w-3.5" />
          {{ t('reservations.exportIcs') }}
        </button>
        <button
          type="button"
          :disabled="reservations.length === 0"
          class="inline-flex min-h-10 items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-45 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
          @click="exportCsv"
        >
          <FileSpreadsheet class="h-3.5 w-3.5" />
          {{ t('reservations.exportCsv') }}
        </button>
      </div>
    </div>

    <label class="inline-flex min-h-10 cursor-pointer items-center gap-2 text-xs font-medium text-slate-600 dark:text-slate-300">
      <input
        type="checkbox"
        :checked="includeCancelled"
        class="h-4 w-4 rounded border-slate-300 text-emerald-600 focus-visible:ring-2 focus-visible:ring-emerald-500 dark:border-slate-700 dark:bg-slate-950"
        @change="emit('update:includeCancelled', ($event.target as HTMLInputElement).checked)"
      />
      <span>{{ t('reservations.showCancelled') }}</span>
    </label>

    <div v-if="loading" class="space-y-2">
      <div class="h-20 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
    </div>

    <div
      v-else-if="reservations.length === 0"
      class="flex flex-col items-start gap-3 rounded-xl bg-slate-50 p-4 text-xs text-slate-600 dark:bg-slate-950/60 dark:text-slate-400"
    >
      <p>{{ t('reservations.noBookings') }}</p>
      <button
        type="button"
        class="inline-flex min-h-10 items-center rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-semibold text-slate-800 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
        @click="emit('focusBooking')"
      >
        {{ t('reservations.createFirstCta') }}
      </button>
    </div>

    <ul v-else class="space-y-2.5">
      <li
        v-for="item in reservations"
        :key="item.id"
        class="flex flex-col gap-3 rounded-xl border p-3.5 sm:flex-row sm:items-center sm:justify-between"
        :class="
          item.status === 'ACTIVE'
            ? 'border-slate-200 bg-slate-50/70 dark:border-slate-800 dark:bg-slate-950/60'
            : 'border-slate-200/70 bg-slate-100/60 opacity-75 dark:border-slate-800/70 dark:bg-slate-950/30'
        "
      >
        <div class="space-y-1">
          <div class="flex flex-wrap items-center gap-2">
            <span class="font-mono text-xs font-bold text-emerald-700 dark:text-emerald-400">
              {{ item.chargerCode }}
            </span>
            <span class="text-sm font-semibold text-slate-900 dark:text-white">
              {{ item.chargerName }}
            </span>
            <span
              class="rounded-full px-2 py-0.5 text-[10px] font-semibold"
              :class="
                item.status === 'ACTIVE'
                  ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
                  : 'bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-400'
              "
            >
              {{ item.status === 'ACTIVE' ? t('reservations.statusActive') : t('reservations.statusCancelled') }}
            </span>
          </div>
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ item.chargerLocation }} · {{ item.chargerPowerKw }} kW ({{ item.chargerConnectorType }})
          </p>
          <p class="font-mono text-xs font-medium text-slate-700 dark:text-slate-200">
            {{ formatSlotDateTime(item.startTime, locale, timezone) }} →
            {{ formatSlotDateTime(item.endTime, locale, timezone) }}
            <span class="text-slate-500">({{ t('optimal.hoursShort', { n: item.durationHours }) }})</span>
          </p>
        </div>

        <div v-if="item.status === 'ACTIVE'" class="flex flex-wrap items-center gap-2 self-stretch sm:self-center">
          <button
            type="button"
            class="inline-flex min-h-10 flex-1 items-center justify-center gap-1 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none sm:flex-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            :title="t('reservations.downloadIcsItem')"
            @click="exportSingleIcs(item)"
          >
            <CalendarPlus class="h-3.5 w-3.5" />
            <span>.ics</span>
          </button>
          <button
            type="button"
            :disabled="cancellingId === item.id"
            class="inline-flex min-h-10 flex-1 items-center justify-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 transition hover:bg-rose-600 hover:text-white focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none disabled:opacity-50 sm:flex-none dark:border-rose-900/60 dark:bg-rose-950/50 dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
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
