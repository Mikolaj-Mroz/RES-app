<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  CategoryScale,
  Chart as ChartJS,
  Filler,
  LinearScale,
  LineElement,
  PointElement,
  Tooltip,
  type ChartData,
  type ChartOptions,
  type Plugin,
} from 'chart.js'
import { Line } from 'vue-chartjs'
import { useTheme } from '../composables/useTheme'
import type { ForecastPoint, OptimalWindowResponse } from '../types/api'
import { formatSlotDateTime, formatSlotTime } from '../utils/time'

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, Filler, Tooltip)

const props = defineProps<{
  series: ForecastPoint[]
  optimalWindow: OptimalWindowResponse | null
  timezone: string
}>()

const { t, locale } = useI18n()
const { isDark } = useTheme()

const optimalIndices = computed(() => {
  if (!props.optimalWindow || props.series.length === 0) return null
  const optStart = Date.parse(props.optimalWindow.startTime)
  const optEnd = Date.parse(props.optimalWindow.endTime)
  let first = -1
  let last = -1
  props.series.forEach((pt, idx) => {
    const ptFrom = Date.parse(pt.from)
    const ptTo = Date.parse(pt.to)
    if (ptFrom >= optStart && ptTo <= optEnd) {
      if (first === -1) first = idx
      last = idx
    }
  })
  return first !== -1 ? { first, last } : null
})

const optimalBandPlugin: Plugin<'line'> = {
  id: 'optimalWindowBand',
  beforeDatasetsDraw(chart) {
    const range = optimalIndices.value
    if (!range) return
    const { ctx, chartArea, scales } = chart
    const xScale = scales.x
    if (!xScale || !chartArea) return

    const xLeft = xScale.getPixelForValue(range.first)
    const step =
      props.series.length > 1 ? Math.abs(xScale.getPixelForValue(1) - xScale.getPixelForValue(0)) : 12
    const xRight = xScale.getPixelForValue(range.last) + step

    ctx.save()
    ctx.fillStyle = isDark.value ? 'rgba(16, 185, 129, 0.20)' : 'rgba(16, 185, 129, 0.16)'
    ctx.fillRect(xLeft, chartArea.top, xRight - xLeft, chartArea.bottom - chartArea.top)
    ctx.strokeStyle = '#10b981'
    ctx.lineWidth = 1.5
    ctx.setLineDash([4, 4])
    ctx.beginPath()
    ctx.moveTo(xLeft, chartArea.top)
    ctx.lineTo(xLeft, chartArea.bottom)
    ctx.moveTo(xRight, chartArea.top)
    ctx.lineTo(xRight, chartArea.bottom)
    ctx.stroke()
    ctx.restore()
  },
}

const chartData = computed<ChartData<'line'>>(() => {
  const range = optimalIndices.value
  return {
    labels: props.series.map((pt) => formatSlotDateTime(pt.from, locale.value, props.timezone)),
    datasets: [
      {
        label: t('mix.trendLegendClean'),
        data: props.series.map((pt) => pt.cleanEnergyPercentage),
        borderColor: '#10b981',
        backgroundColor: isDark.value ? 'rgba(16, 185, 129, 0.14)' : 'rgba(16, 185, 129, 0.10)',
        borderWidth: 2,
        fill: true,
        tension: 0.3,
        pointRadius: props.series.map((_, idx) =>
          range && idx >= range.first && idx <= range.last ? 3.5 : 0
        ),
        pointBackgroundColor: '#059669',
        pointHoverRadius: 5,
      },
    ],
  }
})

const chartOptions = computed<ChartOptions<'line'>>(() => {
  const gridColor = isDark.value ? 'rgba(148, 163, 184, 0.12)' : 'rgba(15, 23, 42, 0.07)'
  const tickColor = isDark.value ? '#94a3b8' : '#64748b'
  return {
    responsive: true,
    maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: false },
      tooltip: {
        callbacks: {
          label: (ctx) => `${t('mix.trendLegendClean')}: ${Number(ctx.raw).toFixed(1)}%`,
        },
      },
    },
    scales: {
      x: {
        grid: { display: false },
        ticks: {
          color: tickColor,
          maxTicksLimit: 8,
          maxRotation: 0,
          callback: (_val, index) => {
            const pt = props.series[index]
            return pt ? formatSlotTime(pt.from, locale.value, props.timezone) : ''
          },
        },
      },
      y: {
        min: 0,
        max: 100,
        grid: { color: gridColor },
        ticks: {
          color: tickColor,
          callback: (val) => `${val}%`,
        },
      },
    },
  }
})
</script>

<template>
  <section class="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs dark:border-slate-800 dark:bg-slate-900">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-2">
      <div>
        <h3 class="text-base font-bold text-slate-900 dark:text-white">{{ t('mix.trendTitle') }}</h3>
        <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('mix.trendSubtitle') }}</p>
      </div>
      <div class="flex items-center gap-4 text-xs font-medium text-slate-600 dark:text-slate-300">
        <span class="inline-flex items-center gap-1.5">
          <span class="h-2.5 w-2.5 rounded-full bg-emerald-500" />
          {{ t('mix.trendLegendClean') }}
        </span>
        <span v-if="optimalIndices" class="inline-flex items-center gap-1.5">
          <span class="h-3 w-3 rounded-xs border border-dashed border-emerald-500 bg-emerald-500/20" />
          {{ t('mix.trendLegendOptimal') }}
        </span>
      </div>
    </div>

    <div class="h-64 w-full">
      <Line
        v-if="series.length > 0"
        :data="chartData"
        :options="chartOptions"
        :plugins="[optimalBandPlugin]"
      />
    </div>
  </section>
</template>
