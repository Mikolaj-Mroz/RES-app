<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArcElement, Chart as ChartJS, Tooltip, type ChartData, type ChartOptions } from 'chart.js'
import { Doughnut } from 'vue-chartjs'
import { ChevronDown, ChevronUp, Leaf, Sparkles } from 'lucide-vue-next'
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
        hoverOffset: 4,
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
  <article
    class="flex flex-col rounded-2xl border bg-white p-5 shadow-xs transition dark:bg-slate-900"
    :class="
      day.cleanestDay
        ? 'border-emerald-500 ring-1 ring-emerald-500/30 dark:border-emerald-400'
        : 'border-slate-200 dark:border-slate-800'
    "
  >
    <div class="flex items-start justify-between gap-2">
      <div>
        <h3 class="text-base font-bold text-slate-900 dark:text-white">{{ relativeTitle }}</h3>
        <p class="text-xs font-medium text-slate-500 dark:text-slate-400">{{ dateSubtitle }}</p>
      </div>
      <div class="flex flex-col items-end gap-1">
        <span
          v-if="day.cleanestDay"
          class="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300"
        >
          <Sparkles class="h-3 w-3" />
          {{ t('mix.cleanestBadge') }}
        </span>
        <span
          v-if="day.partial"
          class="rounded-full bg-amber-100 px-2.5 py-0.5 text-[11px] font-medium text-amber-800 dark:bg-amber-950/70 dark:text-amber-300"
        >
          {{ t('mix.partialBadge', { count: day.intervalCount, expected: day.expectedIntervals }) }}
        </span>
      </div>
    </div>

    <div v-if="day.intervalCount === 0" class="my-8 text-center text-sm text-slate-500 dark:text-slate-400">
      {{ t('mix.noData') }}
    </div>

    <template v-else>
      <div class="relative mx-auto my-4 h-44 w-44">
        <Doughnut :data="chartData" :options="chartOptions" />
        <div class="pointer-events-none absolute inset-0 flex flex-col items-center justify-center text-center">
          <span class="font-mono text-2xl font-bold tabular-nums text-slate-900 dark:text-white">
            {{ day.cleanEnergyPercentage.toFixed(1) }}%
          </span>
          <span class="text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
            {{ t('mix.cleanShare') }}
          </span>
        </div>
      </div>

      <ul class="mt-3 space-y-2 pt-2 text-xs">
        <li
          v-for="item in visibleFuels"
          :key="item.key"
          class="flex items-center justify-between gap-2"
        >
          <span class="flex items-center gap-2 text-slate-700 dark:text-slate-300">
            <span class="h-2.5 w-2.5 shrink-0 rounded-full" :style="{ backgroundColor: item.meta.color }" />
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
        class="mt-3 inline-flex min-h-10 w-full items-center justify-center gap-1 rounded-xl text-xs font-semibold text-slate-600 transition hover:bg-slate-100 hover:text-slate-900 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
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
