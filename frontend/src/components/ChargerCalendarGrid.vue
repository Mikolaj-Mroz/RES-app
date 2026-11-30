<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { CalendarDays, ChevronLeft, ChevronRight, Lock, X } from 'lucide-vue-next'
import type { Charger, Reservation } from '../types/api'
import type { DraftReservationPreview } from './ReservationForm.vue'
import {
  addDaysToDateIso,
  formatLocalDateLabel,
  formatSlotTime,
  HALF_HOUR_OPTIONS,
  toLocalDateKey,
  zonedLocalToUtcMs,
} from '../utils/time'

const DESKTOP_ROW_HEIGHT = 32
const MOBILE_ROW_HEIGHT = 36

const props = defineProps<{
  chargers: Charger[]
  chargersLoading?: boolean
  reservations: Reservation[]
  selectedDate: string
  timezone: string
  loading: boolean
  cancellingId: string | null
  preview?: DraftReservationPreview | null
}>()

const emit = defineEmits<{
  'update:selectedDate': [dateIso: string]
  selectSlot: [payload: { chargerId: string; dateIso: string; hhmm: string }]
  cancelReservation: [reservationId: string]
}>()

const { t, locale } = useI18n()
const gridScrollRef = ref<HTMLElement | null>(null)
const mobileScrollRef = ref<HTMLElement | null>(null)
const activeMobileChargerId = ref<string>('')

watch(
  () => props.chargers,
  (list) => {
    if (!activeMobileChargerId.value && list.length > 0) {
      activeMobileChargerId.value = list[0].id
    }
  },
  { immediate: true }
)

const activeMobileCharger = computed(
  () => props.chargers.find((c) => c.id === activeMobileChargerId.value) ?? props.chargers[0] ?? null
)

const dayBounds = computed(() => {
  const startMs = zonedLocalToUtcMs(props.selectedDate, '00:00', props.timezone)
  const endMs = zonedLocalToUtcMs(addDaysToDateIso(props.selectedDate, 1), '00:00', props.timezone)
  return { startMs, endMs }
})

const desktopNowLineTopPx = computed(() => {
  const now = Date.now()
  if (now < dayBounds.value.startMs || now >= dayBounds.value.endMs) return null
  return ((now - dayBounds.value.startMs) / 1_800_000) * DESKTOP_ROW_HEIGHT
})

const mobileNowLineTopPx = computed(() => {
  const now = Date.now()
  if (now < dayBounds.value.startMs || now >= dayBounds.value.endMs) return null
  return ((now - dayBounds.value.startMs) / 1_800_000) * MOBILE_ROW_HEIGHT
})

interface PositionedBooking {
  reservation: Reservation
  topPx: number
  heightPx: number
  compact: boolean
  timeLabel: string
}

function buildBookingsByCharger(rowHeight: number): Record<string, PositionedBooking[]> {
  const map: Record<string, PositionedBooking[]> = {}
  for (const ch of props.chargers) {
    map[ch.id] = []
  }

  for (const res of props.reservations) {
    if (res.status !== 'ACTIVE') continue
    const list = map[res.chargerId]
    if (!list) continue

    const resStart = Date.parse(res.startTime)
    const resEnd = Date.parse(res.endTime)
    const clippedStart = Math.max(resStart, dayBounds.value.startMs)
    const clippedEnd = Math.min(resEnd, dayBounds.value.endMs)
    if (clippedEnd <= clippedStart) continue

    const topPx = ((clippedStart - dayBounds.value.startMs) / 1_800_000) * rowHeight + 2
    const heightPx = Math.max(28, ((clippedEnd - clippedStart) / 1_800_000) * rowHeight - 4)
    const timeLabel = `${formatSlotTime(res.startTime, locale.value, props.timezone)}–${formatSlotTime(
      res.endTime,
      locale.value,
      props.timezone
    )}`

    list.push({ reservation: res, topPx, heightPx, compact: heightPx < 48, timeLabel })
  }
  return map
}

const desktopBookingsByCharger = computed(() => buildBookingsByCharger(DESKTOP_ROW_HEIGHT))
const mobileBookingsByCharger = computed(() => buildBookingsByCharger(MOBILE_ROW_HEIGHT))

interface PositionedPreview {
  chargerId: string
  topPx: number
  heightPx: number
  compact: boolean
  hasConflict: boolean
  timeLabel: string
}

function buildPreview(rowHeight: number): PositionedPreview | null {
  const p = props.preview
  if (!p || !p.chargerId || p.endMs <= p.startMs) return null

  const clippedStart = Math.max(p.startMs, dayBounds.value.startMs)
  const clippedEnd = Math.min(p.endMs, dayBounds.value.endMs)
  if (clippedEnd <= clippedStart) return null

  const hasConflict = props.reservations.some((res) => {
    if (res.status !== 'ACTIVE' || res.chargerId !== p.chargerId) return false
    const resStart = Date.parse(res.startTime)
    const resEnd = Date.parse(res.endTime)
    return resStart < p.endMs && resEnd > p.startMs
  })

  const topPx = ((clippedStart - dayBounds.value.startMs) / 1_800_000) * rowHeight + 2
  const heightPx = Math.max(28, ((clippedEnd - clippedStart) / 1_800_000) * rowHeight - 4)
  const timeLabel = `${formatSlotTime(new Date(p.startMs).toISOString(), locale.value, props.timezone)}–${formatSlotTime(
    new Date(p.endMs).toISOString(),
    locale.value,
    props.timezone
  )}`

  return {
    chargerId: p.chargerId,
    topPx,
    heightPx,
    compact: heightPx < 48,
    hasConflict,
    timeLabel,
  }
}

const desktopPreview = computed(() => buildPreview(DESKTOP_ROW_HEIGHT))
const mobilePreview = computed(() => buildPreview(MOBILE_ROW_HEIGHT))

const todayIso = computed(() => toLocalDateKey(new Date().toISOString(), props.timezone))

const isViewingToday = computed(() => props.selectedDate === todayIso.value)

const selectedDayLabel = computed(() => {
  if (props.selectedDate === todayIso.value) return t('reservations.today')
  if (props.selectedDate === addDaysToDateIso(todayIso.value, 1)) return t('mix.tomorrow')
  if (props.selectedDate === addDaysToDateIso(todayIso.value, 2)) return t('mix.dayAfter')
  return formatLocalDateLabel(props.selectedDate, locale.value)
})

function isSlotInPast(hhmm: string): boolean {
  return zonedLocalToUtcMs(props.selectedDate, hhmm, props.timezone) <= Date.now()
}

function goToday(): void {
  emit('update:selectedDate', todayIso.value)
}

function shiftDate(deltaDays: number): void {
  emit('update:selectedDate', addDaysToDateIso(props.selectedDate, deltaDays))
}

onMounted(() => {
  gridScrollRef.value?.scrollTo?.({ top: 15 * DESKTOP_ROW_HEIGHT })
  mobileScrollRef.value?.scrollTo?.({ top: 15 * MOBILE_ROW_HEIGHT })
})
</script>

<template>
  <section
    class="overflow-hidden rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] dark:border-[#262B28] dark:bg-[#141715]"
  >
    <div class="relative flex flex-wrap items-center justify-between gap-3 border-b border-[#DFDDD4] p-4 dark:border-[#262B28]">
      <div
        v-if="loading && chargers.length > 0"
        aria-hidden="true"
        class="pointer-events-none absolute inset-x-0 bottom-0 h-0.5 animate-pulse bg-[#0F7652] dark:bg-[#22A876]"
      />
      <div class="space-y-0.5">
        <div class="flex items-center gap-2">
          <CalendarDays class="h-5 w-5 shrink-0 text-[#0F7652] dark:text-[#22A876]" />
          <h3 class="text-base font-bold text-[#171614] dark:text-[#F2F1EC]">
            {{ t('reservations.calendarTitle') }}
          </h3>
        </div>
        <p class="text-xs text-[#5C5A54] dark:text-[#9A9E99]">
          {{ t('reservations.clickSlotHint') }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <div class="mr-1 flex items-center gap-3 text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-xs bg-[#0F7652] dark:bg-[#22A876]" />
            {{ t('reservations.yours') }}
          </span>
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-xs bg-[#A39E93] dark:bg-[#49514C]" />
            {{ t('reservations.occupied') }}
          </span>
          <span v-if="desktopPreview" class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-xs border border-dashed border-[#0F7652] bg-[#0F7652]/15 dark:border-[#22A876] dark:bg-[#22A876]/20" />
            {{ t('reservations.preview') }}
          </span>
        </div>

        <div class="inline-flex items-center rounded-md border border-[#DFDDD4] bg-[#EAE8E1] p-0.5 dark:border-[#262B28] dark:bg-[#1B1F1D]">
          <button
            type="button"
            class="inline-flex h-10 w-10 items-center justify-center rounded text-[#5C5A54] transition-colors duration-150 ease-out hover:bg-[#FDFCFA] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:text-[#9A9E99] dark:hover:bg-[#262C29]"
            :aria-label="t('reservations.prevDay')"
            @click="shiftDate(-1)"
          >
            <ChevronLeft class="h-4 w-4" />
          </button>
          <span
            data-testid="calendar-selected-day-label"
            class="inline-flex min-h-10 min-w-20 items-center justify-center px-3 py-1 text-xs font-semibold tabular-nums text-[#171614] dark:text-[#F2F1EC]"
          >
            {{ selectedDayLabel }}
          </span>
          <button
            type="button"
            class="inline-flex h-10 w-10 items-center justify-center rounded text-[#5C5A54] transition-colors duration-150 ease-out hover:bg-[#FDFCFA] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:text-[#9A9E99] dark:hover:bg-[#262C29]"
            :aria-label="t('reservations.nextDay')"
            @click="shiftDate(1)"
          >
            <ChevronRight class="h-4 w-4" />
          </button>
        </div>

        <button
          v-if="!isViewingToday"
          type="button"
          class="min-h-10 rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-3 py-1.5 text-xs font-semibold text-[#171614] transition-colors duration-150 ease-out hover:bg-[#EAE8E1]/60 focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:border-[#262B28] dark:bg-[#141715] dark:text-[#F2F1EC] dark:hover:bg-[#1B1F1D]"
          @click="goToday"
        >
          {{ t('reservations.today') }}
        </button>

        <input
          :value="selectedDate"
          type="date"
          class="min-h-10 rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-2.5 py-1.5 font-mono text-xs font-medium tabular-nums text-[#171614] transition-colors duration-150 ease-out focus-visible:border-[#0F7652] focus-visible:ring-2 focus-visible:ring-[#0F7652]/30 focus-visible:outline-none dark:border-[#262B28] dark:bg-[#1B1F1D] dark:text-[#F2F1EC]"
          :aria-label="t('reservations.dateLabel')"
          @input="emit('update:selectedDate', ($event.target as HTMLInputElement).value)"
        />
      </div>
    </div>

    <!-- Initial loading skeleton matching desktop (4-col) & mobile (tabbed) calendar footprints -->
    <div v-if="chargers.length === 0 && (chargersLoading || loading)" aria-busy="true">
      <div class="md:hidden">
        <div class="grid grid-cols-2 gap-1.5 border-b border-[#DFDDD4] bg-[#F4F3EE] p-3 dark:border-[#262B28] dark:bg-[#1B1F1D]/60">
          <div v-for="n in 4" :key="n" class="h-12 animate-pulse rounded-md bg-[#EAE8E1] dark:bg-[#262C29]" />
        </div>
        <div class="h-[440px] space-y-2 p-3">
          <div v-for="row in 10" :key="row" class="h-8 w-full animate-pulse rounded bg-[#EAE8E1]/70 dark:bg-[#1B1F1D]" />
        </div>
      </div>

      <div class="hidden md:block">
        <div
          class="grid border-b border-[#DFDDD4] bg-[#F4F3EE]/80 dark:border-[#262B28] dark:bg-[#1B1F1D]/60"
          style="grid-template-columns: 64px repeat(4, minmax(0, 1fr))"
        >
          <div class="border-r border-[#DFDDD4] p-3 dark:border-[#262B28]" />
          <div v-for="n in 4" :key="n" class="space-y-1.5 border-r border-[#DFDDD4] px-3 py-2.5 last:border-r-0 dark:border-[#262B28]">
            <div class="h-3.5 w-16 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#262C29]" />
            <div class="h-3.5 w-28 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#262C29]" />
            <div class="h-3 w-20 animate-pulse rounded bg-[#EAE8E1] dark:bg-[#262C29]" />
          </div>
        </div>
        <div class="h-[500px] space-y-2 p-3">
          <div v-for="row in 12" :key="row" class="h-8 w-full animate-pulse rounded bg-[#EAE8E1]/60 dark:bg-[#1B1F1D]" />
        </div>
      </div>
    </div>

    <!-- Mobile single-charger tabbed timeline (zero horizontal scroll) -->
    <div v-else-if="chargers.length > 0" class="md:hidden">
      <div class="grid grid-cols-2 gap-1.5 border-b border-[#DFDDD4] bg-[#F4F3EE] p-3 dark:border-[#262B28] dark:bg-[#1B1F1D]/60">
        <button
          v-for="ch in chargers"
          :key="ch.id"
          type="button"
          class="flex min-h-11 flex-col items-start rounded-md border px-3 py-2 text-left transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none"
          :class="
            activeMobileCharger?.id === ch.id
              ? 'border-[#0F7652] bg-[#FDFCFA] text-[#171614] dark:border-[#22A876] dark:bg-[#141715] dark:text-[#F2F1EC]'
              : 'border-[#DFDDD4] bg-transparent text-[#5C5A54] dark:border-[#262B28] dark:text-[#9A9E99]'
          "
          @click="activeMobileChargerId = ch.id"
        >
          <span class="font-mono text-xs font-bold text-[#0F7652] dark:text-[#22A876]">{{ ch.code }}</span>
          <span class="w-full truncate text-[11px] font-medium">{{ ch.name }}</span>
        </button>
      </div>

      <div v-if="activeMobileCharger" ref="mobileScrollRef" class="max-h-[440px] overflow-y-auto">
        <div
          class="relative grid"
          :style="{
            gridTemplateColumns: '56px minmax(0, 1fr)',
            height: `${48 * MOBILE_ROW_HEIGHT}px`,
          }"
        >
          <div class="border-r border-[#DFDDD4] bg-[#F4F3EE]/60 dark:border-[#262B28] dark:bg-[#1B1F1D]/40">
            <div
              v-for="slot in HALF_HOUR_OPTIONS"
              :key="slot"
              class="flex items-start justify-end border-b border-[#EAE8E1] pr-2 pt-1 font-mono text-[11px] tabular-nums dark:border-[#262B28]/60"
              :class="slot.endsWith(':00') ? 'font-semibold text-[#5C5A54] dark:text-[#9A9E99]' : 'text-[#A39E93] dark:text-[#49514C]'"
              :style="{ height: `${MOBILE_ROW_HEIGHT}px` }"
            >
              {{ slot.endsWith(':00') ? slot : '' }}
            </div>
          </div>

          <div class="relative">
            <button
              v-for="slot in HALF_HOUR_OPTIONS"
              :key="slot"
              type="button"
              :disabled="isSlotInPast(slot)"
              class="block w-full border-b border-[#EAE8E1] text-left transition-colors duration-150 ease-out dark:border-[#262B28]/60"
              :class="
                isSlotInPast(slot)
                  ? 'cursor-not-allowed bg-[#EAE8E1]/55 dark:bg-[#1B1F1D]/70'
                  : 'hover:bg-[#E6F2EC]/70 dark:hover:bg-[#0F7652]/20'
              "
              :style="{ height: `${MOBILE_ROW_HEIGHT}px` }"
              @click="emit('selectSlot', { chargerId: activeMobileCharger.id, dateIso: selectedDate, hhmm: slot })"
            />

            <div
              v-for="item in mobileBookingsByCharger[activeMobileCharger.id] ?? []"
              :key="item.reservation.id"
              class="absolute inset-x-1.5 z-10 flex overflow-hidden rounded-md border px-2.5 text-xs"
              :class="[
                item.compact ? 'flex-row items-center justify-between gap-2 py-0.5' : 'flex-col justify-between py-1',
                item.reservation.isMine
                  ? 'border-[#0F7652] bg-[#E6F2EC] text-[#0B3D2B] dark:border-[#22A876] dark:bg-[#0F7652]/30 dark:text-[#D1FAE5]'
                  : 'border-[#C4C0B6] bg-[#EAE8E1] text-[#5C5A54] dark:border-[#343B37] dark:bg-[#1F2421] dark:text-[#B6BAB4]',
              ]"
              :style="{ top: `${item.topPx}px`, height: `${item.heightPx}px` }"
            >
              <template v-if="item.compact">
                <span class="inline-flex min-w-0 items-center gap-1.5 truncate font-semibold">
                  <Lock v-if="!item.reservation.isMine" class="h-3 w-3 shrink-0 opacity-75" />
                  <span class="truncate">{{ item.reservation.isMine ? t('reservations.yours') : t('reservations.occupied') }}</span>
                  <span class="font-mono text-[11px] font-medium tabular-nums opacity-85">{{ item.timeLabel }}</span>
                </span>
                <button
                  v-if="item.reservation.isMine"
                  type="button"
                  :disabled="cancellingId === item.reservation.id"
                  :title="t('reservations.cancel')"
                  :aria-label="t('reservations.cancel')"
                  class="inline-flex h-6 shrink-0 items-center gap-1 rounded bg-[#FDFCFA] px-2 text-[11px] font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
                  @click.stop="emit('cancelReservation', item.reservation.id)"
                >
                  <X class="h-3 w-3" />
                  <span>{{ t('reservations.cancel') }}</span>
                </button>
              </template>
              <template v-else>
                <div class="flex items-start justify-between gap-1">
                  <span class="inline-flex items-center gap-1 truncate font-semibold">
                    <Lock v-if="!item.reservation.isMine" class="h-3 w-3 shrink-0 opacity-75" />
                    {{ item.reservation.isMine ? t('reservations.yours') : t('reservations.occupied') }}
                  </span>
                  <button
                    v-if="item.reservation.isMine"
                    type="button"
                    :disabled="cancellingId === item.reservation.id"
                    class="inline-flex min-h-7 shrink-0 items-center gap-1 rounded bg-[#FDFCFA] px-2 py-0.5 text-[11px] font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
                    @click.stop="emit('cancelReservation', item.reservation.id)"
                  >
                    <X class="h-3 w-3" />
                    {{ t('reservations.cancel') }}
                  </button>
                </div>
                <span class="font-mono text-[11px] tabular-nums opacity-85">{{ item.timeLabel }}</span>
              </template>
            </div>

            <!-- Live draft reservation preview (mobile) -->
            <div
              v-if="mobilePreview && mobilePreview.chargerId === activeMobileCharger.id"
              class="pointer-events-none absolute inset-x-1.5 z-15 flex overflow-hidden rounded-md border-2 border-dashed px-2.5 text-xs"
              :class="[
                mobilePreview.compact ? 'flex-row items-center justify-between gap-2 py-0.5' : 'flex-col justify-between py-1',
                mobilePreview.hasConflict
                  ? 'border-rose-600 bg-rose-500/12 text-rose-900 dark:border-rose-400 dark:bg-rose-950/60 dark:text-rose-200'
                  : 'border-[#0F7652] bg-[#0F7652]/12 text-[#0B3D2B] dark:border-[#22A876] dark:bg-[#22A876]/15 dark:text-[#D1FAE5]',
              ]"
              :style="{ top: `${mobilePreview.topPx}px`, height: `${mobilePreview.heightPx}px` }"
            >
              <span class="truncate font-semibold">
                {{ mobilePreview.hasConflict ? t('reservations.previewConflict') : t('reservations.preview') }}
              </span>
              <span class="font-mono text-[11px] tabular-nums opacity-90">{{ mobilePreview.timeLabel }}</span>
            </div>
          </div>

          <div
            v-if="mobileNowLineTopPx !== null"
            class="pointer-events-none absolute right-0 left-14 z-20 border-t-2 border-rose-600"
            :style="{ top: `${mobileNowLineTopPx}px` }"
          />
        </div>
      </div>
    </div>

    <!-- Desktop & tablet 4-charger side-by-side grid -->
    <div
      v-if="chargers.length > 0 || !(chargersLoading || loading)"
      data-testid="desktop-calendar-grid"
      class="hidden overflow-x-auto md:block"
    >
      <div class="min-w-[700px]">
        <!-- Charger column headers -->
        <div
          class="grid border-b border-[#DFDDD4] bg-[#F4F3EE]/80 dark:border-[#262B28] dark:bg-[#1B1F1D]/60"
          :style="{ gridTemplateColumns: `64px repeat(${Math.max(chargers.length, 1)}, minmax(0, 1fr))` }"
        >
          <div class="border-r border-[#DFDDD4] p-2 text-center font-mono text-[11px] font-semibold text-[#5C5A54] dark:border-[#262B28] dark:text-[#9A9E99]">
            {{ timezone.split('/').pop()?.replace('_', ' ') }}
          </div>
          <div
            v-for="ch in chargers"
            :key="ch.id"
            class="border-r border-[#DFDDD4] px-3 py-2 last:border-r-0 dark:border-[#262B28]"
          >
            <div class="flex items-center justify-between gap-1">
              <span class="font-mono text-xs font-bold text-[#0F7652] dark:text-[#22A876]">
                {{ ch.code }}
              </span>
              <span class="rounded bg-[#EAE8E1] px-1.5 py-0.5 font-mono text-[10px] font-semibold tabular-nums text-[#5C5A54] dark:bg-[#262C29] dark:text-[#B6BAB4]">
                {{ ch.powerKw }} kW · {{ ch.connectorType }}
              </span>
            </div>
            <p class="truncate text-xs font-semibold text-[#171614] dark:text-[#F2F1EC]" :title="ch.name">
              {{ ch.name }}
            </p>
            <p class="truncate text-[11px] text-[#5C5A54] dark:text-[#9A9E99]" :title="ch.location">
              {{ ch.location }}
            </p>
          </div>
        </div>

        <!-- Scrollable 48 half-hour slots -->
        <div ref="gridScrollRef" class="max-h-[500px] overflow-y-auto">
          <div
            class="relative grid"
            :style="{
              gridTemplateColumns: `64px repeat(${Math.max(chargers.length, 1)}, minmax(0, 1fr))`,
              height: `${48 * DESKTOP_ROW_HEIGHT}px`,
            }"
          >
            <!-- Time axis -->
            <div class="border-r border-[#DFDDD4] bg-[#F4F3EE]/50 dark:border-[#262B28] dark:bg-[#1B1F1D]/30">
              <div
                v-for="slot in HALF_HOUR_OPTIONS"
                :key="slot"
                class="flex items-start justify-end border-b border-[#EAE8E1] pr-2 pt-1 font-mono text-[11px] tabular-nums dark:border-[#262B28]/60"
                :class="slot.endsWith(':00') ? 'font-semibold text-[#5C5A54] dark:text-[#9A9E99]' : 'text-[#A39E93] dark:text-[#49514C]'"
                :style="{ height: `${DESKTOP_ROW_HEIGHT}px` }"
              >
                {{ slot.endsWith(':00') ? slot : '' }}
              </div>
            </div>

            <!-- Charger columns -->
            <div
              v-for="ch in chargers"
              :key="ch.id"
              class="relative border-r border-[#DFDDD4] last:border-r-0 dark:border-[#262B28]"
            >
              <button
                v-for="slot in HALF_HOUR_OPTIONS"
                :key="slot"
                type="button"
                :data-testid="`slot-${ch.code}-${slot}`"
                :disabled="isSlotInPast(slot)"
                class="block w-full border-b border-[#EAE8E1] text-left transition-colors duration-150 ease-out dark:border-[#262B28]/60"
                :class="
                  isSlotInPast(slot)
                    ? 'cursor-not-allowed bg-[#EAE8E1]/55 dark:bg-[#1B1F1D]/70'
                    : 'hover:bg-[#E6F2EC]/70 dark:hover:bg-[#0F7652]/20'
                "
                :style="{ height: `${DESKTOP_ROW_HEIGHT}px` }"
                @click="emit('selectSlot', { chargerId: ch.id, dateIso: selectedDate, hhmm: slot })"
              />

              <!-- Active reservation blocks -->
              <div
                v-for="item in desktopBookingsByCharger[ch.id] ?? []"
                :key="item.reservation.id"
                class="absolute inset-x-1 z-10 flex overflow-hidden rounded-md border px-2 text-xs"
                :class="[
                  item.compact ? 'flex-row items-center justify-between gap-1 py-0.5' : 'flex-col justify-between py-1',
                  item.reservation.isMine
                    ? 'border-[#0F7652] bg-[#E6F2EC] text-[#0B3D2B] dark:border-[#22A876] dark:bg-[#0F7652]/30 dark:text-[#D1FAE5]'
                    : 'border-[#C4C0B6] bg-[#EAE8E1] text-[#5C5A54] dark:border-[#343B37] dark:bg-[#1F2421] dark:text-[#B6BAB4]',
                ]"
                :style="{ top: `${item.topPx}px`, height: `${item.heightPx}px` }"
              >
                <template v-if="item.compact">
                  <span class="inline-flex min-w-0 items-center gap-1 truncate font-mono text-[11px] font-semibold tabular-nums">
                    <Lock v-if="!item.reservation.isMine" class="h-3 w-3 shrink-0 opacity-75" />
                    <span class="truncate">{{ item.timeLabel }}</span>
                  </span>
                  <button
                    v-if="item.reservation.isMine"
                    type="button"
                    :disabled="cancellingId === item.reservation.id"
                    :title="t('reservations.cancel')"
                    :aria-label="t('reservations.cancel')"
                    class="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded bg-[#FDFCFA] text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
                    @click.stop="emit('cancelReservation', item.reservation.id)"
                  >
                    <X class="h-3 w-3" />
                    <span class="sr-only">{{ t('reservations.cancel') }}</span>
                  </button>
                </template>
                <template v-else>
                  <div class="flex items-start justify-between gap-1">
                    <span class="inline-flex min-w-0 items-center gap-1 truncate font-semibold">
                      <Lock v-if="!item.reservation.isMine" class="h-3 w-3 shrink-0 opacity-75" />
                      <span class="truncate">{{ item.reservation.isMine ? t('reservations.yours') : t('reservations.occupied') }}</span>
                    </span>
                    <button
                      v-if="item.reservation.isMine"
                      type="button"
                      :disabled="cancellingId === item.reservation.id"
                      :title="t('reservations.cancel')"
                      :aria-label="t('reservations.cancel')"
                      class="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded bg-[#FDFCFA] text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#141715] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
                      @click.stop="emit('cancelReservation', item.reservation.id)"
                    >
                      <X class="h-3 w-3" />
                      <span class="sr-only">{{ t('reservations.cancel') }}</span>
                    </button>
                  </div>
                  <span class="font-mono text-[11px] tabular-nums opacity-85">{{ item.timeLabel }}</span>
                </template>
              </div>

              <!-- Live draft reservation preview (desktop) -->
              <div
                v-if="desktopPreview && desktopPreview.chargerId === ch.id"
                data-testid="calendar-preview-block"
                class="pointer-events-none absolute inset-x-1 z-15 flex overflow-hidden rounded-md border-2 border-dashed px-2 text-xs"
                :class="[
                  desktopPreview.compact ? 'flex-row items-center justify-between gap-1 py-0.5' : 'flex-col justify-between py-1',
                  desktopPreview.hasConflict
                    ? 'border-rose-600 bg-rose-500/12 text-rose-900 dark:border-rose-400 dark:bg-rose-950/60 dark:text-rose-200'
                    : 'border-[#0F7652] bg-[#0F7652]/12 text-[#0B3D2B] dark:border-[#22A876] dark:bg-[#22A876]/15 dark:text-[#D1FAE5]',
                ]"
                :style="{ top: `${desktopPreview.topPx}px`, height: `${desktopPreview.heightPx}px` }"
              >
                <span class="truncate font-semibold">
                  {{ desktopPreview.hasConflict ? t('reservations.previewConflict') : t('reservations.preview') }}
                </span>
                <span class="font-mono text-[11px] tabular-nums opacity-90">{{ desktopPreview.timeLabel }}</span>
              </div>
            </div>

            <!-- Current local time indicator -->
            <div
              v-if="desktopNowLineTopPx !== null"
              class="pointer-events-none absolute right-0 left-16 z-20 border-t-2 border-rose-600"
              :style="{ top: `${desktopNowLineTopPx}px` }"
            />
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
