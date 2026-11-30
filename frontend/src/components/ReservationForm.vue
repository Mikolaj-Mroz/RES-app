<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertCircle, CheckCircle2, Loader2, PlugZap } from 'lucide-vue-next'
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

export interface DraftReservationPreview {
  chargerId: string
  startMs: number
  endMs: number
  dateIso: string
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
  'preview-change': [preview: DraftReservationPreview | null]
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

watch(
  [selectedChargerId, computedRange, dateIso],
  ([chargerId, range, currentDate]) => {
    if (!chargerId || !range || !currentDate) {
      emit('preview-change', null)
      return
    }
    emit('preview-change', {
      chargerId,
      startMs: range.startMs,
      endMs: range.endMs,
      dateIso: currentDate,
    })
  },
  { immediate: true }
)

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
    class="space-y-4 rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] p-4 sm:p-5 dark:border-[#262B28] dark:bg-[#141715]"
    @submit.prevent="handleSubmit"
  >
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-center gap-2">
        <PlugZap class="h-5 w-5 shrink-0 text-[#0F7652] dark:text-[#22A876]" />
        <h3 class="text-base font-bold text-[#171614] dark:text-[#F2F1EC]">
          {{ t('reservations.formTitle') }}
        </h3>
      </div>

      <span
        v-if="prefilledFromOptimal"
        data-testid="optimal-prefill-badge"
        class="inline-flex items-center rounded bg-[#E6F2EC] px-2 py-0.5 text-[11px] font-semibold text-[#0F7652] dark:bg-[#0F7652]/25 dark:text-[#6EE7B7]"
      >
        {{ t('reservations.prefilledBanner') }}
      </span>
    </div>

    <div class="space-y-1.5">
      <label for="booking-charger" class="block text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
        {{ t('reservations.chargerLabel') }}
      </label>
      <select
        id="booking-charger"
        v-model="selectedChargerId"
        :disabled="chargers.length === 0 || submitting"
        class="min-h-10 w-full rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-3 py-2 text-sm text-[#171614] outline-none transition-colors duration-150 ease-out focus-visible:border-[#0F7652] focus-visible:ring-2 focus-visible:ring-[#0F7652]/30 dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#F2F1EC]"
      >
        <option v-if="chargers.length === 0" value="" disabled>
          {{ t('reservations.loadingChargers') }}
        </option>
        <option v-for="c in chargers" :key="c.id" :value="c.id">
          {{ c.code }} · {{ c.name }} ({{ c.powerKw }} kW · {{ c.connectorType }}) — {{ c.location }}
          {{ busyChargerIds.has(c.id) ? ` [${t('reservations.chargerBusyTag')}]` : '' }}
        </option>
      </select>
    </div>

    <div class="space-y-2">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <label for="booking-date" class="block text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
          {{ t('reservations.dateLabel') }}
        </label>
        <div class="flex flex-wrap gap-1">
          <button
            v-for="qd in quickDays"
            :key="qd.dateIso"
            type="button"
            class="min-h-10 rounded border px-2.5 py-1 text-xs font-semibold transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
            :class="
              dateIso === qd.dateIso
                ? 'border-[#0F7652] bg-[#E6F2EC] text-[#0F7652] dark:border-[#22A876] dark:bg-[#0F7652]/25 dark:text-[#6EE7B7]'
                : 'border-[#DFDDD4] bg-[#F4F3EE] text-[#5C5A54] hover:bg-[#EAE8E1] hover:text-[#171614] dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#9A9E99] dark:hover:bg-[#262C29] dark:hover:text-[#F2F1EC]'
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
            class="min-h-10 w-full rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-3 py-2 font-mono text-sm tabular-nums text-[#171614] outline-none transition-colors duration-150 ease-out focus-visible:border-[#0F7652] focus-visible:ring-2 focus-visible:ring-[#0F7652]/30 dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#F2F1EC]"
            @blur="validateSlotOnBlur"
          />
          <p class="text-[11px] font-medium tabular-nums text-[#5C5A54] dark:text-[#9A9E99]">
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
            class="min-h-10 w-full rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-3 py-2 font-mono text-sm tabular-nums text-[#171614] outline-none transition-colors duration-150 ease-out focus-visible:border-[#0F7652] focus-visible:ring-2 focus-visible:ring-[#0F7652]/30 dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#F2F1EC]"
            @blur="validateSlotOnBlur"
          >
            <option v-for="opt in HALF_HOUR_OPTIONS" :key="opt" :value="opt">
              {{ opt }}
            </option>
          </select>
          <p class="text-[11px] text-[#5C5A54] dark:text-[#9A9E99]">
            {{ t('reservations.timeLabel') }}
          </p>
        </div>
      </div>
    </div>

    <div class="space-y-2">
      <span class="block text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
        {{ t('reservations.durationLabel') }}
      </span>
      <div class="grid grid-cols-6 gap-1 rounded-md bg-[#EAE8E1] p-1 dark:bg-[#1B1F1D]">
        <button
          v-for="hrs in durations"
          :key="hrs"
          type="button"
          class="min-h-10 rounded py-1.5 font-mono text-xs font-semibold tabular-nums transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
          :class="
            durationHours === hrs
              ? 'bg-[#FDFCFA] text-[#171614] ring-1 ring-[#0F7652]/40 dark:bg-[#262C29] dark:text-[#F2F1EC] dark:ring-[#22A876]/40'
              : 'text-[#5C5A54] hover:bg-[#FDFCFA]/60 hover:text-[#171614] dark:text-[#9A9E99] dark:hover:bg-[#262C29]/60 dark:hover:text-[#F2F1EC]'
          "
          @click="durationHours = hrs"
        >
          {{ t('optimal.hoursShort', { n: hrs }) }}
        </button>
      </div>
      <div
        data-testid="booking-window-summary"
        class="rounded-md bg-[#EAE8E1]/75 px-3 py-2.5 text-xs dark:bg-[#1B1F1D]"
      >
        <span class="font-medium text-[#5C5A54] dark:text-[#9A9E99]">
          {{ t('reservations.summaryLabel') }}:
        </span>
        <p class="mt-0.5 font-mono font-semibold tabular-nums text-[#171614] dark:text-[#F2F1EC]">
          <span v-if="selectedCharger" class="text-[#0F7652] dark:text-[#22A876]">{{ selectedCharger.code }} · </span>
          {{ formattedStartPreview }} → {{ formattedEndPreview }}
        </p>
      </div>
    </div>

    <div
      v-if="formCustomError || formErrorKey"
      role="alert"
      class="flex items-start gap-2 rounded-md border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs font-medium text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
    >
      <AlertCircle class="mt-0.5 h-4 w-4 shrink-0" />
      <span>{{ formCustomError ?? t(`errors.${formErrorKey}`, t('errors.GENERIC')) }}</span>
    </div>

    <div
      v-if="confirmedReservation"
      role="status"
      class="flex items-center gap-2 rounded-md border border-[#0F7652]/30 bg-[#E6F2EC] px-3 py-2.5 text-xs font-medium text-[#0F7652] dark:border-[#22A876]/40 dark:bg-[#0F7652]/20 dark:text-[#6EE7B7]"
    >
      <CheckCircle2 class="h-4 w-4 shrink-0" />
      <span>{{ t('reservations.success') }} ({{ confirmedReservation.chargerCode }})</span>
    </div>

    <button
      type="submit"
      :disabled="submitting || !selectedChargerId"
      class="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-md bg-[#0F7652] px-4 py-2 text-sm font-semibold text-white transition-colors duration-150 ease-out hover:bg-[#0B5D40] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:ring-offset-2 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50 dark:focus-visible:ring-offset-[#141715]"
    >
      <Loader2 v-if="submitting" class="h-4 w-4 animate-spin" />
      <span>{{ submitting ? t('reservations.submitting') : t('reservations.submit') }}</span>
    </button>
  </form>
</template>
