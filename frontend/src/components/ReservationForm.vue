<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertCircle, CheckCircle2, Loader2, PlugZap, Sparkles } from 'lucide-vue-next'
import { ApiRequestError, createReservation } from '../api/client'
import type { Charger, Reservation } from '../types/api'
import {
  addDaysToDateIso,
  formatLocalDateLabel,
  formatSlotDateTime,
  HALF_HOUR_OPTIONS,
  instantToLocalDateAndSlot,
  nextUpcomingLocalSlot,
  toLocalDateKey,
  zonedLocalToUtcMs,
} from '../utils/time'

export interface OptimalPrefillPayload {
  seq: number
  startTime: string
  durationHours: number
  explicitChargerId?: string | null
  suggestedChargerId?: string | null
  busyChargerIds?: string[]
  allChargersBusy?: boolean
}

export interface CalendarSlotPayload {
  seq: number
  chargerId: string
  dateIso: string
  hhmm: string
}

const props = defineProps<{
  chargers: Charger[]
  activeReservations?: Reservation[]
  timezone: string
  optimalPrefill: OptimalPrefillPayload | null
  calendarSlotSelection: CalendarSlotPayload | null
}>()

const emit = defineEmits<{
  created: [reservation: Reservation]
}>()

const { t, locale } = useI18n()

const initialSlot = nextUpcomingLocalSlot(Date.now(), props.timezone)
const selectedChargerId = ref<string>('')
const dateIso = ref<string>(initialSlot.dateIso)
const hhmm = ref<string>(initialSlot.hhmm)
const durationHours = ref<number>(2)

const submitting = ref<boolean>(false)
const formErrorKey = ref<string | null>(null)
const formCustomError = ref<string | null>(null)
const confirmedReservation = ref<Reservation | null>(null)
const prefilledFromOptimal = ref<boolean>(false)
const slotBlurred = ref<boolean>(false)

function validateSlotOnBlur(): void {
  slotBlurred.value = true
  if (computedRange.value && computedRange.value.startMs <= Date.now()) {
    formCustomError.value = t('reservations.pastSlotError')
  } else if (formCustomError.value === t('reservations.pastSlotError')) {
    formCustomError.value = null
  }
}

const durations = [1, 2, 3, 4, 5, 6]

const quickDays = computed(() => {
  const todayIso = toLocalDateKey(new Date().toISOString(), props.timezone)
  return [
    { offset: 0, dateIso: todayIso, label: t('mix.today') },
    { offset: 1, dateIso: addDaysToDateIso(todayIso, 1), label: t('mix.tomorrow') },
    { offset: 2, dateIso: addDaysToDateIso(todayIso, 2), label: t('mix.dayAfter') },
  ]
})

watch(
  () => props.chargers,
  (list) => {
    if (!selectedChargerId.value && list.length > 0) {
      selectedChargerId.value = list[0].id
    }
  },
  { immediate: true }
)

watch(
  () => props.optimalPrefill,
  (prefill) => {
    if (!prefill) return
    const local = instantToLocalDateAndSlot(prefill.startTime, props.timezone)
    dateIso.value = local.dateIso
    hhmm.value = local.hhmm
    durationHours.value = prefill.durationHours
    formErrorKey.value = null
    formCustomError.value = null
    confirmedReservation.value = null
    prefilledFromOptimal.value = true

    const busySet = new Set(prefill.busyChargerIds ?? [])
    if (prefill.explicitChargerId) {
      selectedChargerId.value = prefill.explicitChargerId
    } else if (prefill.allChargersBusy) {
      formCustomError.value = t('reservations.allChargersBusy')
    } else if (
      prefill.suggestedChargerId &&
      (!selectedChargerId.value || busySet.has(selectedChargerId.value))
    ) {
      selectedChargerId.value = prefill.suggestedChargerId
    }
  }
)

watch(
  () => props.calendarSlotSelection,
  (slot) => {
    if (!slot) return
    selectedChargerId.value = slot.chargerId
    dateIso.value = slot.dateIso
    hhmm.value = slot.hhmm
    formErrorKey.value = null
    formCustomError.value = null
    confirmedReservation.value = null
    prefilledFromOptimal.value = false
  }
)

const computedRange = computed(() => {
  if (!dateIso.value || !hhmm.value) return null
  const startMs = zonedLocalToUtcMs(dateIso.value, hhmm.value, props.timezone)
  const endMs = startMs + durationHours.value * 3_600_000
  return { startMs, endMs }
})

const busyChargerIds = computed<Set<string>>(() => {
  const busy = new Set<string>()
  const range = computedRange.value
  if (!range) return busy

  for (const res of props.activeReservations ?? []) {
    if (res.status !== 'ACTIVE') continue
    const resStart = Date.parse(res.startTime)
    const resEnd = Date.parse(res.endTime)
    if (resStart < range.endMs && resEnd > range.startMs) {
      busy.add(res.chargerId)
    }
  }

  if (
    props.optimalPrefill &&
    Date.parse(props.optimalPrefill.startTime) === range.startMs &&
    props.optimalPrefill.durationHours === durationHours.value
  ) {
    for (const id of props.optimalPrefill.busyChargerIds ?? []) {
      busy.add(id)
    }
  }
  return busy
})

const formattedStartPreview = computed(() => {
  if (!computedRange.value) return '—'
  return formatSlotDateTime(
    new Date(computedRange.value.startMs).toISOString(),
    locale.value,
    props.timezone
  )
})

const formattedEndPreview = computed(() => {
  if (!computedRange.value) return '—'
  return formatSlotDateTime(
    new Date(computedRange.value.endMs).toISOString(),
    locale.value,
    props.timezone
  )
})

const selectedCharger = computed(() =>
  props.chargers.find((c) => c.id === selectedChargerId.value) ?? null
)

async function handleSubmit(): Promise<void> {
  if (!selectedChargerId.value || !computedRange.value) return
  formErrorKey.value = null
  formCustomError.value = null
  confirmedReservation.value = null

  if (computedRange.value.startMs <= Date.now()) {
    formCustomError.value = t('reservations.pastSlotError')
    return
  }

  submitting.value = true
  try {
    const created = await createReservation({
      chargerId: selectedChargerId.value,
      startTime: new Date(computedRange.value.startMs).toISOString(),
      durationHours: durationHours.value,
    })
    confirmedReservation.value = created
    emit('created', created)
  } catch (err) {
    if (err instanceof ApiRequestError) {
      formErrorKey.value = err.code
    } else {
      formErrorKey.value = 'NETWORK_ERROR'
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <form
    class="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs dark:border-slate-800 dark:bg-slate-900"
    @submit.prevent="handleSubmit"
  >
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-center gap-2.5">
        <div
          class="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300"
        >
          <PlugZap class="h-5 w-5" />
        </div>
        <h3 class="text-base font-bold text-slate-900 dark:text-white">
          {{ t('reservations.formTitle') }}
        </h3>
      </div>

      <span
        v-if="prefilledFromOptimal"
        data-testid="optimal-prefill-badge"
        class="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2.5 py-1 text-[11px] font-semibold text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300"
      >
        <Sparkles class="h-3 w-3" />
        {{ t('reservations.prefilledBanner') }}
      </span>
    </div>

    <div class="space-y-1.5">
      <label for="booking-charger" class="block text-xs font-semibold text-slate-700 dark:text-slate-300">
        {{ t('reservations.chargerLabel') }}
      </label>
      <select
        id="booking-charger"
        v-model="selectedChargerId"
        :disabled="chargers.length === 0 || submitting"
        class="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20 dark:border-slate-700 dark:bg-slate-950 dark:text-white"
      >
        <option v-for="c in chargers" :key="c.id" :value="c.id">
          {{ c.code }} · {{ c.name }} ({{ c.powerKw }} kW · {{ c.connectorType }}) — {{ c.location }}
          {{ busyChargerIds.has(c.id) ? ` [${t('reservations.chargerBusyTag')}]` : '' }}
        </option>
      </select>
    </div>

    <div class="space-y-2">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <label for="booking-date" class="block text-xs font-semibold text-slate-700 dark:text-slate-300">
          {{ t('reservations.dateLabel') }}
        </label>
        <div class="flex flex-wrap gap-1">
          <button
            v-for="qd in quickDays"
            :key="qd.dateIso"
            type="button"
            class="rounded-lg border px-2 py-0.5 text-[11px] font-semibold transition"
            :class="
              dateIso === qd.dateIso
                ? 'border-emerald-500 bg-emerald-50 text-emerald-800 dark:border-emerald-500 dark:bg-emerald-950/60 dark:text-emerald-300'
                : 'border-slate-200 bg-slate-50 text-slate-600 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-400 dark:hover:bg-slate-800'
            "
            @click="dateIso = qd.dateIso"
          >
            {{ qd.label }}
          </button>
        </div>
      </div>

      <div class="grid gap-3 sm:grid-cols-2">
        <div class="space-y-1">
          <input
            id="booking-date"
            v-model="dateIso"
            type="date"
            required
            :disabled="submitting"
            class="min-h-10 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none focus-visible:border-emerald-500 focus-visible:ring-2 focus-visible:ring-emerald-500/30 dark:border-slate-700 dark:bg-slate-950 dark:text-white"
            @blur="validateSlotOnBlur"
          />
          <p class="text-[11px] font-medium text-slate-500 dark:text-slate-400">
            {{ dateIso ? formatLocalDateLabel(dateIso, locale) : '—' }}
          </p>
        </div>

        <div class="space-y-1">
          <label for="booking-time" class="sr-only">
            {{ t('reservations.timeLabel') }}
          </label>
          <select
            id="booking-time"
            v-model="hhmm"
            :disabled="submitting"
            class="min-h-10 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 outline-none focus-visible:border-emerald-500 focus-visible:ring-2 focus-visible:ring-emerald-500/30 dark:border-slate-700 dark:bg-slate-950 dark:text-white"
            @blur="validateSlotOnBlur"
          >
            <option v-for="opt in HALF_HOUR_OPTIONS" :key="opt" :value="opt">
              {{ opt }}
            </option>
          </select>
          <p class="text-[11px] text-slate-500 dark:text-slate-400">
            {{ t('reservations.timeLabel') }}
          </p>
        </div>
      </div>
    </div>

    <div class="space-y-1.5">
      <span class="block text-xs font-semibold text-slate-700 dark:text-slate-300">
        {{ t('reservations.durationLabel') }}
      </span>
      <div class="grid grid-cols-6 gap-1.5 rounded-xl bg-slate-100 p-1 dark:bg-slate-950">
        <button
          v-for="hrs in durations"
          :key="hrs"
          type="button"
          class="min-h-10 rounded-lg py-2 text-xs font-semibold transition focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none"
          :class="
            durationHours === hrs
              ? 'bg-white text-slate-900 shadow-xs ring-1 ring-emerald-500/40 dark:bg-slate-800 dark:text-white'
              : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white'
          "
          @click="durationHours = hrs"
        >
          {{ t('optimal.hoursShort', { n: hrs }) }}
        </button>
      </div>
      <div
        data-testid="booking-window-summary"
        class="rounded-xl bg-slate-100/75 px-3 py-2.5 text-xs dark:bg-slate-950/70"
      >
        <span class="font-semibold text-slate-500 dark:text-slate-400">
          {{ t('reservations.summaryLabel') }}:
        </span>
        <p class="mt-0.5 font-mono font-semibold text-slate-800 dark:text-slate-100">
          <span v-if="selectedCharger" class="text-emerald-700 dark:text-emerald-400">{{ selectedCharger.code }} · </span>
          {{ formattedStartPreview }} → {{ formattedEndPreview }}
        </p>
      </div>
    </div>

    <div
      v-if="formCustomError || formErrorKey"
      role="alert"
      class="flex items-start gap-2 rounded-xl bg-rose-50 px-3 py-2.5 text-xs font-medium text-rose-800 dark:bg-rose-950/50 dark:text-rose-200"
    >
      <AlertCircle class="mt-0.5 h-4 w-4 shrink-0" />
      <span>{{ formCustomError ?? t(`errors.${formErrorKey}`, t('errors.GENERIC')) }}</span>
    </div>

    <div
      v-if="confirmedReservation"
      role="status"
      class="flex items-center gap-2 rounded-xl bg-emerald-50 px-3 py-2.5 text-xs font-medium text-emerald-800 dark:bg-emerald-950/50 dark:text-emerald-200"
    >
      <CheckCircle2 class="h-4 w-4 shrink-0" />
      <span>{{ t('reservations.success') }} ({{ confirmedReservation.chargerCode }})</span>
    </div>

    <button
      type="submit"
      :disabled="submitting || !selectedChargerId"
      class="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-emerald-700 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:ring-offset-2 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50 dark:focus-visible:ring-offset-slate-900"
    >
      <Loader2 v-if="submitting" class="h-4 w-4 animate-spin" />
      <span>{{ submitting ? t('reservations.submitting') : t('reservations.submit') }}</span>
    </button>
  </form>
</template>
