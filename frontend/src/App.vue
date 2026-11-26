<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ApiRequestError, fetchEnergyMix, fetchOptimalWindow } from './api/client'
import AppHeader from './components/AppHeader.vue'
import CleanEnergyTrendChart from './components/CleanEnergyTrendChart.vue'
import EnergyMixSection from './components/EnergyMixSection.vue'
import OptimalWindowCard from './components/OptimalWindowCard.vue'
import type {
  EnergyMixResponse,
  OptimalBookingPrefill,
  OptimalWindowResponse,
} from './types/api'
import { formatSlotDateTime, getBrowserTimezone } from './utils/time'

const { t, locale } = useI18n()

const timezone = ref<string>(getBrowserTimezone())
const energyMix = ref<EnergyMixResponse | null>(null)
const mixLoading = ref<boolean>(true)
const mixErrorCode = ref<string | null>(null)

const selectedDuration = ref<number>(3)
const optimalWindow = ref<OptimalWindowResponse | null>(null)
const optimalLoading = ref<boolean>(true)
const optimalErrorCode = ref<string | null>(null)

const pendingPrefill = ref<OptimalBookingPrefill | null>(null)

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

async function loadOptimalWindow(hours: number): Promise<void> {
  optimalLoading.value = true
  optimalErrorCode.value = null
  try {
    optimalWindow.value = await fetchOptimalWindow(hours)
  } catch (err) {
    optimalErrorCode.value = toErrorCode(err)
  } finally {
    optimalLoading.value = false
  }
}

async function refreshAll(): Promise<void> {
  await Promise.all([loadEnergyMix(), loadOptimalWindow(selectedDuration.value)])
}

function handleDurationChange(hours: number): void {
  selectedDuration.value = hours
  void loadOptimalWindow(hours)
}

function handleBookWindow(prefill: OptimalBookingPrefill): void {
  pendingPrefill.value = prefill
  document.getElementById('reservations')?.scrollIntoView({ behavior: 'smooth' })
}

onMounted(() => {
  void refreshAll()
})
</script>

<template>
  <div class="min-h-screen bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
    <AppHeader
      :timezone="timezone"
      :stale-data="isStale"
      :fetched-at="energyMix?.fetchedAt ?? null"
      @retry="refreshAll"
    />

    <main class="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6">
      <EnergyMixSection
        :days="energyMix?.days ?? []"
        :loading="mixLoading"
        :error-code="mixErrorCode"
        @retry="loadEnergyMix"
      />

      <CleanEnergyTrendChart
        v-if="energyMix && energyMix.forecastSeries.length > 0"
        :series="energyMix.forecastSeries"
        :optimal-window="optimalWindow"
        :timezone="timezone"
      />

      <OptimalWindowCard
        :duration-hours="selectedDuration"
        :window-data="optimalWindow"
        :timezone="timezone"
        :loading="optimalLoading"
        :error-code="optimalErrorCode"
        @update:duration-hours="handleDurationChange"
        @book-window="handleBookWindow"
        @retry="loadOptimalWindow(selectedDuration)"
      />

      <section
        id="reservations"
        class="rounded-2xl border border-dashed border-slate-300 bg-white/70 p-6 dark:border-slate-700 dark:bg-slate-900/50"
      >
        <h2 class="text-xl font-bold tracking-tight text-slate-900 dark:text-white">
          {{ t('reservations.sectionTitle') }}
        </h2>
        <p class="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {{ t('reservations.sectionSubtitle') }}
        </p>
        <p
          v-if="pendingPrefill"
          class="mt-3 inline-block rounded-lg bg-emerald-100 px-3 py-1.5 text-xs font-semibold text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300"
        >
          {{
            t('reservations.prefillReady', {
              start: formatSlotDateTime(pendingPrefill.startTime, locale, timezone),
              hours: pendingPrefill.durationHours,
            })
          }}
        </p>
        <p class="mt-3 text-xs text-slate-500 dark:text-slate-400">
          {{ t('reservations.comingSoon') }}
        </p>
      </section>
    </main>
  </div>
</template>
