<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { CalendarDays, ChevronLeft, ChevronRight, Lock, X } from 'lucide-vue-next'
import type { Charger, Reservation } from '../types/api'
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
  reservations: Reservation[]
  selectedDate: string
  timezone: string
  loading: boolean
  cancellingId: string | null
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

function isSlotInPast(hhmm: string): boolean {
  return zonedLocalToUtcMs(props.selectedDate, hhmm, props.timezone) <= Date.now()
}

function goToday(): void {
  emit('update:selectedDate', toLocalDateKey(new Date().toISOString(), props.timezone))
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
    class="overflow-hidden rounded-lg border border-slate-200 bg-white dark:border-slate-800/80 dark:bg-[#12151B]"
  >
    <div class="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 p-4 dark:border-slate-800/80">
      <div class="space-y-0.5">
        <div class="flex items-center gap-2">
          <CalendarDays class="h-5 w-5 shrink-0 text-emerald-600 dark:text-emerald-400" />
          <h3 class="text-base font-bold text-slate-900 dark:text-white">
            {{ t('reservations.calendarTitle') }}
          </h3>
          <span v-if="loading" class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('reservations.loadingCalendar') }}
          </span>
        </div>
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ t('reservations.clickSlotHint') }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <div class="mr-1 flex items-center gap-3 text-xs font-medium text-slate-600 dark:text-slate-400">
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-xs bg-emerald-600" />
            {{ t('reservations.yours') }}
          </span>
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-xs bg-slate-400 dark:bg-slate-600" />
            {{ t('reservations.occupied') }}
          </span>
        </div>

        <div class="inline-flex items-center rounded-md border border-slate-200 bg-slate-100/70 p-0.5 dark:border-slate-800 dark:bg-[#181C24]">
          <button
            type="button"
            class="inline-flex h-10 w-10 items-center justify-center rounded text-slate-600 transition-colors duration-150 ease-out hover:bg-white focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:text-slate-300 dark:hover:bg-[#222733]"
            :aria-label="t('reservations.prevDay')"
            @click="shiftDate(-1)"
          >
            <ChevronLeft class="h-4 w-4" />
          </button>
          <button
            type="button"
            class="min-h-10 rounded px-3 py-1 text-xs font-semibold text-slate-700 transition-colors duration-150 ease-out hover:bg-white focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:text-slate-200 dark:hover:bg-[#222733]"
            @click="goToday"
          >
            {{ t('reservations.today') }}
          </button>
          <button
            type="button"
            class="inline-flex h-10 w-10 items-center justify-center rounded text-slate-600 transition-colors duration-150 ease-out hover:bg-white focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:text-slate-300 dark:hover:bg-[#222733]"
            :aria-label="t('reservations.nextDay')"
            @click="shiftDate(1)"
          >
            <ChevronRight class="h-4 w-4" />
          </button>
        </div>

        <input
          :value="selectedDate"
          type="date"
          class="min-h-10 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium tabular-nums text-slate-800 transition-colors duration-150 ease-out focus-visible:border-emerald-600 focus-visible:ring-2 focus-visible:ring-emerald-500/30 focus-visible:outline-none dark:border-slate-800 dark:bg-[#181C24] dark:text-slate-200"
          :aria-label="t('reservations.dateLabel')"
          @input="emit('update:selectedDate', ($event.target as HTMLInputElement).value)"
        />
        <span class="rounded bg-slate-100/80 px-2.5 py-1 text-xs font-semibold text-slate-700 dark:bg-[#181C24] dark:text-slate-200">
          {{ formatLocalDateLabel(selectedDate, locale) }}
        </span>
      </div>
    </div>

    <!-- Mobile single-charger tabbed timeline (zero horizontal scroll) -->
    <div v-if="chargers.length > 0" class="md:hidden">
      <div class="grid grid-cols-2 gap-1.5 border-b border-slate-200 bg-slate-50 p-3 dark:border-slate-800/80 dark:bg-[#181C24]/60">
        <button
          v-for="ch in chargers"
          :key="ch.id"
          type="button"
          class="flex min-h-11 flex-col items-start rounded-md border px-3 py-2 text-left transition-colors duration-150 ease-out focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none"
          :class="
            activeMobileCharger?.id === ch.id
              ? 'border-emerald-600 bg-white text-slate-900 dark:border-emerald-500 dark:bg-[#12151B] dark:text-white'
              : 'border-slate-200 bg-transparent text-slate-600 dark:border-slate-800 dark:text-slate-400'
          "
          @click="activeMobileChargerId = ch.id"
        >
          <span class="font-mono text-xs font-bold text-emerald-700 dark:text-emerald-400">{{ ch.code }}</span>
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
          <div class="border-r border-slate-200 bg-slate-50/60 dark:border-slate-800/80 dark:bg-[#181C24]/40">
            <div
              v-for="slot in HALF_HOUR_OPTIONS"
              :key="slot"
              class="flex items-start justify-end border-b border-slate-100 pr-2 pt-1 font-mono text-[11px] tabular-nums dark:border-slate-800/60"
              :class="slot.endsWith(':00') ? 'font-semibold text-slate-600 dark:text-slate-300' : 'text-slate-400 dark:text-slate-600'"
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
              class="block w-full border-b border-slate-100 text-left transition-colors duration-150 ease-out dark:border-slate-800/60"
              :class="
                isSlotInPast(slot)
                  ? 'cursor-not-allowed bg-slate-100/60 dark:bg-[#181C24]/70'
                  : 'hover:bg-emerald-50/70 dark:hover:bg-emerald-950/30'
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
                  ? 'border-emerald-500 bg-emerald-50 text-emerald-950 dark:border-emerald-600 dark:bg-emerald-950/80 dark:text-emerald-100'
                  : 'border-slate-300 bg-slate-100 text-slate-700 dark:border-slate-700 dark:bg-[#1E232D] dark:text-slate-300',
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
                  class="inline-flex h-6 shrink-0 items-center gap-1 rounded bg-white px-2 text-[11px] font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#12151B] dark:text-rose-300"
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
                    class="inline-flex min-h-7 shrink-0 items-center gap-1 rounded bg-white px-2 py-0.5 text-[11px] font-semibold text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#12151B] dark:text-rose-300"
                    @click.stop="emit('cancelReservation', item.reservation.id)"
                  >
                    <X class="h-3 w-3" />
                    {{ t('reservations.cancel') }}
                  </button>
                </div>
                <span class="font-mono text-[11px] tabular-nums opacity-85">{{ item.timeLabel }}</span>
              </template>
            </div>
          </div>

          <div
            v-if="mobileNowLineTopPx !== null"
            class="pointer-events-none absolute right-0 left-14 z-20 border-t-2 border-rose-500"
            :style="{ top: `${mobileNowLineTopPx}px` }"
          />
        </div>
      </div>
    </div>

    <!-- Desktop & tablet 4-charger side-by-side grid -->
    <div data-testid="desktop-calendar-grid" class="hidden overflow-x-auto md:block">
      <div class="min-w-[700px]">
        <!-- Charger column headers -->
        <div
          class="grid border-b border-slate-200 bg-slate-50/80 dark:border-slate-800/80 dark:bg-[#181C24]/60"
          :style="{ gridTemplateColumns: `64px repeat(${Math.max(chargers.length, 1)}, minmax(0, 1fr))` }"
        >
          <div class="border-r border-slate-200 p-2 text-center text-[11px] font-semibold text-slate-500 dark:border-slate-800/80 dark:text-slate-400">
            {{ timezone.split('/').pop()?.replace('_', ' ') }}
          </div>
          <div
            v-for="ch in chargers"
            :key="ch.id"
            class="border-r border-slate-200 px-3 py-2 last:border-r-0 dark:border-slate-800/80"
          >
            <div class="flex items-center justify-between gap-1">
              <span class="font-mono text-xs font-bold text-emerald-700 dark:text-emerald-400">
                {{ ch.code }}
              </span>
              <span class="rounded bg-slate-200/70 px-1.5 py-0.5 text-[10px] font-semibold tabular-nums text-slate-700 dark:bg-[#222733] dark:text-slate-300">
                {{ ch.powerKw }} kW · {{ ch.connectorType }}
              </span>
            </div>
            <p class="truncate text-xs font-semibold text-slate-900 dark:text-white" :title="ch.name">
              {{ ch.name }}
            </p>
            <p class="truncate text-[11px] text-slate-500 dark:text-slate-400" :title="ch.location">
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
            <div class="border-r border-slate-200 bg-slate-50/50 dark:border-slate-800/80 dark:bg-[#181C24]/30">
              <div
                v-for="slot in HALF_HOUR_OPTIONS"
                :key="slot"
                class="flex items-start justify-end border-b border-slate-100 pr-2 pt-1 font-mono text-[11px] tabular-nums dark:border-slate-800/60"
                :class="slot.endsWith(':00') ? 'font-semibold text-slate-600 dark:text-slate-300' : 'text-slate-400 dark:text-slate-600'"
                :style="{ height: `${DESKTOP_ROW_HEIGHT}px` }"
              >
                {{ slot.endsWith(':00') ? slot : '' }}
              </div>
            </div>

            <!-- Charger columns -->
            <div
              v-for="ch in chargers"
              :key="ch.id"
              class="relative border-r border-slate-200 last:border-r-0 dark:border-slate-800/80"
            >
              <button
                v-for="slot in HALF_HOUR_OPTIONS"
                :key="slot"
                type="button"
                :data-testid="`slot-${ch.code}-${slot}`"
                :disabled="isSlotInPast(slot)"
                class="block w-full border-b border-slate-100 text-left transition-colors duration-150 ease-out dark:border-slate-800/60"
                :class="
                  isSlotInPast(slot)
                    ? 'cursor-not-allowed bg-slate-100/60 dark:bg-[#181C24]/70'
                    : 'hover:bg-emerald-50/70 dark:hover:bg-emerald-950/30'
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
                    ? 'border-emerald-500 bg-emerald-50 text-emerald-950 dark:border-emerald-600 dark:bg-emerald-950/80 dark:text-emerald-100'
                    : 'border-slate-300 bg-slate-100 text-slate-700 dark:border-slate-700 dark:bg-[#1E232D] dark:text-slate-300',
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
                    class="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded bg-white text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#12151B] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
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
                      class="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded bg-white text-rose-700 transition-colors duration-150 ease-out hover:bg-rose-600 hover:text-white disabled:opacity-50 dark:bg-[#12151B] dark:text-rose-300 dark:hover:bg-rose-600 dark:hover:text-white"
                      @click.stop="emit('cancelReservation', item.reservation.id)"
                    >
                      <X class="h-3 w-3" />
                      <span class="sr-only">{{ t('reservations.cancel') }}</span>
                    </button>
                  </div>
                  <span class="font-mono text-[11px] tabular-nums opacity-85">{{ item.timeLabel }}</span>
                </template>
              </div>
            </div>

            <!-- Current local time indicator -->
            <div
              v-if="desktopNowLineTopPx !== null"
              class="pointer-events-none absolute right-0 left-16 z-20 border-t-2 border-rose-500"
              :style="{ top: `${desktopNowLineTopPx}px` }"
            />
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
