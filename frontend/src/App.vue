<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertCircle } from 'lucide-vue-next'
import {
  ApiRequestError,
  cancelReservation,
  createReservation,
  fetchCalendarReservations,
  fetchChargers,
  fetchEnergyMix,
  fetchMyReservations,
  fetchOptimalWindow,
} from './api/client'
import AppHeader from './components/AppHeader.vue'
import ChargerCalendarGrid from './components/ChargerCalendarGrid.vue'
import EnergyMixSection from './components/EnergyMixSection.vue'
import MyReservationsList from './components/MyReservationsList.vue'
import OptimalWindowCard from './components/OptimalWindowCard.vue'
import ReservationForm, {
  type CalendarSlotPayload,
  type DraftReservationPreview,
  type OptimalPrefillPayload,
} from './components/ReservationForm.vue'
import ToastBanner, { type ToastNotice } from './components/ToastBanner.vue'
import TrendChartSkeleton from './components/TrendChartSkeleton.vue'

const CleanEnergyTrendChart = defineAsyncComponent({
  loader: () => import('./components/CleanEnergyTrendChart.vue'),
  loadingComponent: TrendChartSkeleton,
  delay: 0,
})

const CancelConfirmDialog = defineAsyncComponent(
  () => import('./components/CancelConfirmDialog.vue')
)
import type {
  Charger,
  EnergyMixResponse,
  OptimalBookingPrefill,
  OptimalWindowResponse,
  Reservation,
} from './types/api'
import {
  addDaysToDateIso,
  formatSlotDateTime,
  getBrowserTimezone,
  toLocalDateKey,
  zonedLocalToUtcMs,
} from './utils/time'

const { t, locale } = useI18n()

const timezone = ref<string>(getBrowserTimezone())
const energyMix = ref<EnergyMixResponse | null>(null)
const mixLoading = ref<boolean>(true)
const mixErrorCode = ref<string | null>(null)

const selectedDuration = ref<number>(3)
const selectedOptimalChargerId = ref<string | null>(null)
const optimalWindow = ref<OptimalWindowResponse | null>(null)
const optimalLoading = ref<boolean>(true)
const optimalErrorCode = ref<string | null>(null)

const chargers = ref<Charger[]>([])
const chargersLoading = ref<boolean>(true)
const selectedCalendarDate = ref<string>(toLocalDateKey(new Date().toISOString(), timezone.value))
const calendarReservations = ref<Reservation[]>([])
const calendarLoading = ref<boolean>(true)

const myReservations = ref<Reservation[]>([])
const myLoading = ref<boolean>(true)
const cancellingId = ref<string | null>(null)
const pendingCancelReservation = ref<Reservation | null>(null)
const reservationActionError = ref<string | null>(null)
const activeToast = ref<ToastNotice | null>(null)
let toastTimer: ReturnType<typeof setTimeout> | null = null
let toastSeq = 0

function showToast(notice: Omit<ToastNotice, 'id'>, durationMs = 6000): void {
  if (toastTimer) clearTimeout(toastTimer)
  toastSeq += 1
  activeToast.value = { id: toastSeq, ...notice }
  toastTimer = setTimeout(() => {
    activeToast.value = null
  }, durationMs)
}

function dismissToast(): void {
  if (toastTimer) clearTimeout(toastTimer)
  activeToast.value = null
}

let prefillSeq = 0
let slotSeq = 0
let lastFormDateIso: string | null = null
const optimalPrefill = ref<OptimalPrefillPayload | null>(null)
const calendarSlotSelection = ref<CalendarSlotPayload | null>(null)
const draftPreview = ref<DraftReservationPreview | null>(null)

const isStale = computed(() => Boolean(energyMix.value?.staleData || optimalWindow.value?.staleData))

function toErrorCode(err: unknown): string {
  return err instanceof ApiRequestError ? err.code : 'NETWORK_ERROR'
}

async function loadEnergyMix(): Promise<void> {
  mixLoading.value = true
  mixErrorCode.value = null
  try {
    energyMix.value = await fetchEnergyMix(timezone.value)
  } catch (err) {
    mixErrorCode.value = toErrorCode(err)
  } finally {
    mixLoading.value = false
  }
}

async function loadOptimalWindow(hours: number, chargerId: string | null = selectedOptimalChargerId.value): Promise<void> {
  optimalLoading.value = true
  optimalErrorCode.value = null
  try {
    optimalWindow.value = await fetchOptimalWindow(hours, chargerId)
  } catch (err) {
    optimalWindow.value = null
    optimalErrorCode.value = toErrorCode(err)
  } finally {
    optimalLoading.value = false
  }
}

async function loadChargers(): Promise<void> {
  chargersLoading.value = true
  try {
    chargers.value = await fetchChargers()
  } catch (err) {
    reservationActionError.value = toErrorCode(err)
  } finally {
    chargersLoading.value = false
  }
}

async function loadCalendarReservations(): Promise<void> {
  calendarLoading.value = true
  try {
    const startMs = zonedLocalToUtcMs(selectedCalendarDate.value, '00:00', timezone.value)
    const endMs = zonedLocalToUtcMs(
      addDaysToDateIso(selectedCalendarDate.value, 1),
      '00:00',
      timezone.value
    )
    calendarReservations.value = await fetchCalendarReservations(
      new Date(startMs).toISOString(),
      new Date(endMs).toISOString()
    )
  } catch (err) {
    reservationActionError.value = toErrorCode(err)
  } finally {
    calendarLoading.value = false
  }
}

async function loadMyReservations(): Promise<void> {
  myLoading.value = true
  try {
    myReservations.value = await fetchMyReservations(false)
  } catch (err) {
    reservationActionError.value = toErrorCode(err)
  } finally {
    myLoading.value = false
  }
}

async function refreshBookings(): Promise<void> {
  await Promise.all([loadCalendarReservations(), loadMyReservations()])
}

async function refreshAll(): Promise<void> {
  await Promise.all([
    loadEnergyMix(),
    loadOptimalWindow(selectedDuration.value),
    loadChargers(),
    refreshBookings(),
  ])
}

function handleDurationChange(hours: number): void {
  selectedDuration.value = hours
  void loadOptimalWindow(hours, selectedOptimalChargerId.value)
}

function handleOptimalChargerChange(chargerId: string | null): void {
  selectedOptimalChargerId.value = chargerId
  void loadOptimalWindow(selectedDuration.value, chargerId)
}

async function handleBookWindow(prefill: OptimalBookingPrefill): Promise<void> {
  const targetDate = toLocalDateKey(prefill.startTime, timezone.value)
  if (targetDate !== selectedCalendarDate.value) {
    selectedCalendarDate.value = targetDate
    void loadCalendarReservations()
  }

  let busyChargerIds: string[] = []
  let suggestedChargerId: string | null = null
  let allChargersBusy = false

  try {
    const endIso = new Date(
      Date.parse(prefill.startTime) + prefill.durationHours * 3_600_000
    ).toISOString()
    const overlapping = await fetchCalendarReservations(prefill.startTime, endIso)
    const busySet = new Set(
      overlapping.filter((r) => r.status === 'ACTIVE').map((r) => r.chargerId)
    )
    busyChargerIds = Array.from(busySet)
    const firstFree = chargers.value.find((c) => !busySet.has(c.id))
    suggestedChargerId = firstFree?.id ?? null
    allChargersBusy = chargers.value.length > 0 && !firstFree
  } catch {
    // Fall back to time/duration pre-fill if availability lookup fails
  }

  prefillSeq += 1
  optimalPrefill.value = {
    seq: prefillSeq,
    ...prefill,
    explicitChargerId: prefill.chargerId ?? null,
    suggestedChargerId,
    busyChargerIds,
    allChargersBusy,
  }
  document.getElementById('reservations')?.scrollIntoView({ behavior: 'smooth' })
}

function handleCalendarDateChange(dateIso: string): void {
  if (!dateIso) return
  selectedCalendarDate.value = dateIso
  void loadCalendarReservations()
}

function handleSelectCalendarSlot(payload: { chargerId: string; dateIso: string; hhmm: string }): void {
  slotSeq += 1
  calendarSlotSelection.value = { seq: slotSeq, ...payload }
}

function handlePreviewChange(preview: DraftReservationPreview | null): void {
  draftPreview.value = preview
  if (preview && preview.dateIso !== lastFormDateIso) {
    lastFormDateIso = preview.dateIso
    if (preview.dateIso !== selectedCalendarDate.value) {
      selectedCalendarDate.value = preview.dateIso
      void loadCalendarReservations()
    }
  }
}

function handleFocusBooking(): void {
  const el = document.getElementById('booking-charger')
  el?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  el?.focus()
}

async function handleReservationCreated(created: Reservation): Promise<void> {
  reservationActionError.value = null
  const range = `${formatSlotDateTime(created.startTime, locale.value, timezone.value)}`
  showToast({
    kind: 'success',
    message: t('reservations.toastBooked', { code: created.chargerCode, range }),
  })
  await Promise.all([
    refreshBookings(),
    selectedOptimalChargerId.value
      ? loadOptimalWindow(selectedDuration.value, selectedOptimalChargerId.value)
      : Promise.resolve(),
  ])
}

function requestCancelReservation(reservationId: string): void {
  const found =
    myReservations.value.find((r) => r.id === reservationId) ??
    calendarReservations.value.find((r) => r.id === reservationId) ??
    null
  if (found) {
    pendingCancelReservation.value = found
  }
}

async function confirmCancelReservation(reservationId: string): Promise<void> {
  cancellingId.value = reservationId
  reservationActionError.value = null
  try {
    const cancelled = await cancelReservation(reservationId)
    pendingCancelReservation.value = null
    await Promise.all([
      refreshBookings(),
      selectedOptimalChargerId.value
        ? loadOptimalWindow(selectedDuration.value, selectedOptimalChargerId.value)
        : Promise.resolve(),
    ])
    showToast(
      {
        kind: 'success',
        message: t('reservations.toastCancelled', { code: cancelled.chargerCode }),
        undoLabel: t('reservations.undoCancel'),
        onUndo: async () => {
          dismissToast()
          try {
            await createReservation({
              chargerId: cancelled.chargerId,
              startTime: cancelled.startTime,
              durationHours: cancelled.durationHours,
            })
            await Promise.all([
              refreshBookings(),
              selectedOptimalChargerId.value
                ? loadOptimalWindow(selectedDuration.value, selectedOptimalChargerId.value)
                : Promise.resolve(),
            ])
            showToast({
              kind: 'success',
              message: t('reservations.toastRestored', { code: cancelled.chargerCode }),
            })
          } catch (err) {
            showToast({
              kind: 'error',
              message: t(`errors.${toErrorCode(err)}`, t('errors.GENERIC')),
            })
          }
        },
      },
      8000
    )
  } catch (err) {
    reservationActionError.value = toErrorCode(err)
  } finally {
    cancellingId.value = null
  }
}

onMounted(() => {
  void refreshAll()
})
</script>

<template>
  <div class="min-h-screen overflow-x-hidden bg-[#F4F3EE] text-[#171614] dark:bg-[#0D0F0E] dark:text-[#F2F1EC]">
    <AppHeader
      :timezone="timezone"
      :stale-data="isStale"
      :fetched-at="energyMix?.fetchedAt ?? null"
      @retry="refreshAll"
    />

    <main class="mx-auto max-w-7xl space-y-6 px-3 py-5 sm:px-6 sm:py-6">
      <div
        class="grid grid-cols-1 divide-y divide-[#DFDDD4] overflow-hidden rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] lg:grid-cols-12 lg:divide-x lg:divide-y-0 dark:divide-[#262B28] dark:border-[#262B28] dark:bg-[#141715]"
      >
        <div class="min-w-0 lg:col-span-7">
          <TrendChartSkeleton v-if="mixLoading && !energyMix" />
          <div v-else-if="mixErrorCode && !energyMix" class="flex h-full flex-col justify-between gap-4 p-4 sm:p-5">
            <div class="flex items-baseline gap-2">
              <span class="font-mono text-[11px] font-semibold text-[#5C5A54] dark:text-[#9A9E99]">01</span>
              <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
                {{ t('mix.trendTitle') }}
              </h2>
            </div>
            <div
              role="alert"
              class="flex flex-wrap items-center justify-between gap-3 rounded-md border border-rose-200 bg-rose-50 px-3.5 py-3 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
            >
              <span class="inline-flex items-center gap-2 font-medium">
                <AlertCircle class="h-4 w-4 shrink-0" />
                {{ t(`errors.${mixErrorCode}`, t('errors.GENERIC')) }}
              </span>
              <button
                type="button"
                class="min-h-10 rounded-md border border-rose-300 bg-white px-3 py-1.5 font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-100 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-none dark:border-rose-800 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-950/60"
                @click="loadEnergyMix"
              >
                {{ t('app.retry') }}
              </button>
            </div>
          </div>
          <CleanEnergyTrendChart
            v-else-if="energyMix && energyMix.forecastSeries.length > 0"
            :series="energyMix.forecastSeries"
            :optimal-window="optimalWindow"
            :timezone="timezone"
          />
          <div v-else class="flex h-full min-h-48 flex-col justify-between gap-3 p-4 sm:p-5">
            <div class="flex items-baseline gap-2">
              <span class="font-mono text-[11px] font-semibold text-[#5C5A54] dark:text-[#9A9E99]">01</span>
              <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
                {{ t('mix.trendTitle') }}
              </h2>
            </div>
            <p class="text-sm text-[#5C5A54] dark:text-[#9A9E99]">
              {{ t('mix.noData') }}
            </p>
          </div>
        </div>

        <div class="min-w-0 lg:col-span-5">
          <OptimalWindowCard
            :duration-hours="selectedDuration"
            :chargers="chargers"
            :chargers-loading="chargersLoading"
            :selected-charger-id="selectedOptimalChargerId"
            :window-data="optimalWindow"
            :timezone="timezone"
            :loading="optimalLoading"
            :error-code="optimalErrorCode"
            @update:duration-hours="handleDurationChange"
            @update:selected-charger-id="handleOptimalChargerChange"
            @book-window="handleBookWindow"
            @retry="loadOptimalWindow(selectedDuration, selectedOptimalChargerId)"
          />
        </div>
      </div>

      <EnergyMixSection
        :days="energyMix?.days ?? []"
        :loading="mixLoading"
        :error-code="mixErrorCode"
        @retry="loadEnergyMix"
      />

      <section id="reservations" class="space-y-4">
        <div class="space-y-0.5">
          <div class="flex items-baseline gap-2">
            <span class="font-mono text-[11px] font-semibold text-[#5C5A54] dark:text-[#9A9E99]">03</span>
            <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
              {{ t('reservations.sectionTitle') }}
            </h2>
          </div>
          <p class="text-xs text-[#5C5A54] dark:text-[#9A9E99]">
            {{ t('reservations.sectionSubtitle') }}
          </p>
        </div>

        <div
          v-if="reservationActionError"
          role="alert"
          class="flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-xs font-medium text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200"
        >
          <AlertCircle class="h-4 w-4 shrink-0" />
          <span>{{ t(`errors.${reservationActionError}`, t('errors.GENERIC')) }}</span>
        </div>

        <div class="grid grid-cols-1 items-start gap-5 lg:grid-cols-12">
          <div class="min-w-0 space-y-5 lg:col-span-5">
            <ReservationForm
              :chargers="chargers"
              :active-reservations="calendarReservations"
              :timezone="timezone"
              :optimal-prefill="optimalPrefill"
              :calendar-slot-selection="calendarSlotSelection"
              @created="handleReservationCreated"
              @preview-change="handlePreviewChange"
            />
            <MyReservationsList
              :reservations="myReservations"
              :timezone="timezone"
              :loading="myLoading"
              :cancelling-id="cancellingId"
              @cancel-reservation="requestCancelReservation"
              @focus-booking="handleFocusBooking"
            />
          </div>

          <div class="min-w-0 lg:col-span-7">
            <ChargerCalendarGrid
              :chargers="chargers"
              :chargers-loading="chargersLoading"
              :reservations="calendarReservations"
              :selected-date="selectedCalendarDate"
              :timezone="timezone"
              :loading="calendarLoading"
              :cancelling-id="cancellingId"
              :preview="draftPreview"
              @update:selected-date="handleCalendarDateChange"
              @select-slot="handleSelectCalendarSlot"
              @cancel-reservation="requestCancelReservation"
            />
          </div>
        </div>
      </section>
    </main>

    <CancelConfirmDialog
      :reservation="pendingCancelReservation"
      :timezone="timezone"
      :submitting="cancellingId !== null"
      @cancel="pendingCancelReservation = null"
      @confirm="confirmCancelReservation"
    />

    <ToastBanner :toast="activeToast" @dismiss="dismissToast" />
  </div>
</template>
