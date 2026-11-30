<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArcElement, Chart as ChartJS, Tooltip, type ChartData, type ChartOptions } from 'chart.js'
import { Doughnut } from 'vue-chartjs'
import { ChevronDown, ChevronUp, Leaf } from 'lucide-vue-next'
import type { DayEnergyMix } from '../types/api'
import { FUEL_META_LIST, getFuelMeta } from '../utils/fuels'
import { formatLocalDateLabel } from '../utils/time'

ChartJS.register(ArcElement, Tooltip)

const props = defineProps<{
  day: DayEnergyMix
  dayIndex: number
}>()

const { t, locale } = useI18n()
const showAllSources = ref(false)

const relativeTitle = computed(() => {
  if (props.dayIndex === 0) return t('mix.today')
  if (props.dayIndex === 1) return t('mix.tomorrow')
  return t('mix.dayAfter')
})

const dateSubtitle = computed(() => formatLocalDateLabel(props.day.date, locale.value))

const orderedFuels = computed(() => {
  const knownKeys = FUEL_META_LIST.map((m) => m.key)
  const extraKeys = Object.keys(props.day.fuelShares).filter((k) => !knownKeys.includes(k))
  return [...knownKeys, ...extraKeys]
    .map((key) => ({
      key,
      value: props.day.fuelShares[key] ?? 0,
      meta: getFuelMeta(key),
    }))
    .filter((entry) => entry.value > 0 || props.day.intervalCount === 0)
    .sort((a, b) => b.value - a.value)
})

const visibleFuels = computed(() =>
  showAllSources.value ? orderedFuels.value : orderedFuels.value.slice(0, 4)
)

const chartData = computed<ChartData<'doughnut'>>(() => {
  const nonZero = orderedFuels.value.filter((f) => f.value > 0)
  if (nonZero.length === 0) {
    return {
      labels: [t('mix.noData')],
      datasets: [{ data: [100], backgroundColor: ['#cbd5e1'], borderWidth: 0 }],
    }
  }
  return {
    labels: nonZero.map((f) => t(`fuels.${f.key}`, f.key)),
    datasets: [
      {
        data: nonZero.map((f) => f.value),
        backgroundColor: nonZero.map((f) => f.meta.color),
        borderWidth: 2,
        borderColor: 'transparent',
        hoverOffset: 3,
      },
    ],
  }
})

const chartOptions: ChartOptions<'doughnut'> = {
  responsive: true,
  maintainAspectRatio: false,
  cutout: '72%',
  plugins: {
    legend: { display: false },
    tooltip: {
      callbacks: {
        label: (ctx) => `${ctx.label}: ${Number(ctx.raw).toFixed(1)}%`,
      },
    },
  },
}
</script>

<template>
  <article class="relative flex flex-col p-4 sm:p-5">
    <div
      v-if="day.cleanestDay"
      aria-hidden="true"
      class="pointer-events-none absolute inset-x-0 top-0 h-0.5 bg-emerald-600 dark:bg-emerald-500"
    />
    <div class="flex items-start justify-between gap-2">
      <div>
        <h3 class="text-sm font-bold text-slate-900 dark:text-white">{{ relativeTitle }}</h3>
        <p class="text-xs font-medium text-slate-500 dark:text-slate-400">{{ dateSubtitle }}</p>
      </div>
      <div class="flex flex-col items-end gap-1">
        <span
          v-if="day.cleanestDay"
          class="inline-flex items-center rounded bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700 dark:bg-emerald-950/70 dark:text-emerald-300"
        >
          {{ t('mix.cleanestBadge') }}
        </span>
        <span
          v-if="day.partial"
          class="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-medium tabular-nums text-slate-600 dark:bg-[#181C24] dark:text-slate-300"
        >
          {{ t('mix.partialBadge', { count: day.intervalCount, expected: day.expectedIntervals }) }}
        </span>
      </div>
    </div>

    <div v-if="day.intervalCount === 0" class="my-6 text-left text-xs text-slate-500 dark:text-slate-400">
      {{ t('mix.noData') }}
    </div>

    <template v-else>
      <div class="my-4 flex items-center gap-4">
        <div class="h-24 w-24 shrink-0">
          <Doughnut :data="chartData" :options="chartOptions" />
        </div>

        <div class="min-w-0 space-y-0.5">
          <p class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('mix.cleanShare') }}
          </p>
          <p class="font-mono text-2xl font-bold leading-tight tabular-nums text-emerald-700 dark:text-emerald-400">
            {{ day.cleanEnergyPercentage.toFixed(1) }}%
          </p>
        </div>
      </div>

      <ul class="space-y-1.5 border-t border-slate-100 pt-3 text-xs dark:border-slate-800/70">
        <li
          v-for="item in visibleFuels"
          :key="item.key"
          class="flex items-center justify-between gap-2"
        >
          <span class="flex items-center gap-2 text-slate-700 dark:text-slate-300">
            <span class="h-2 w-2 shrink-0 rounded-xs" :style="{ backgroundColor: item.meta.color }" />
            <span>{{ t(`fuels.${item.key}`, item.key) }}</span>
            <Leaf
              v-if="item.meta.isClean"
              class="h-3 w-3 text-emerald-600 dark:text-emerald-400"
              :title="t('mix.cleanFuelTag')"
            />
          </span>
          <span class="font-mono font-semibold tabular-nums text-slate-900 dark:text-slate-100">
            {{ item.value.toFixed(1) }}%
          </span>
        </li>
      </ul>

      <button
        v-if="orderedFuels.length > 4"
        type="button"
        class="mt-2 inline-flex min-h-10 w-full items-center justify-start gap-1 rounded-md px-1 text-xs font-semibold text-slate-600 transition-colors duration-150 ease-out hover:bg-slate-100/80 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:text-slate-400 dark:hover:bg-[#181C24] dark:hover:text-slate-100"
        @click="showAllSources = !showAllSources"
      >
        <span>
          {{
            showAllSources
              ? t('mix.showLessFuels')
              : t('mix.showAllFuels', { count: orderedFuels.length })
          }}
        </span>
        <ChevronUp v-if="showAllSources" class="h-3.5 w-3.5" />
        <ChevronDown v-else class="h-3.5 w-3.5" />
      </button>
    </template>
  </article>
</template>
