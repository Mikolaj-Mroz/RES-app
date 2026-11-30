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
    ctx.fillStyle = isDark.value ? 'rgba(34, 168, 118, 0.18)' : 'rgba(15, 118, 82, 0.12)'
    ctx.fillRect(xLeft, chartArea.top, xRight - xLeft, chartArea.bottom - chartArea.top)
    ctx.strokeStyle = isDark.value ? '#22A876' : '#0F7652'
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
  const accent = isDark.value ? '#22A876' : '#0F7652'
  return {
    labels: props.series.map((pt) => formatSlotDateTime(pt.from, locale.value, props.timezone)),
    datasets: [
      {
        label: t('mix.trendLegendClean'),
        data: props.series.map((pt) => pt.cleanEnergyPercentage),
        borderColor: accent,
        backgroundColor: isDark.value ? 'rgba(34, 168, 118, 0.12)' : 'rgba(15, 118, 82, 0.08)',
        borderWidth: 2,
        fill: true,
        tension: 0.25,
        pointRadius: props.series.map((_, idx) =>
          range && idx >= range.first && idx <= range.last ? 3 : 0
        ),
        pointBackgroundColor: accent,
        pointHoverRadius: 5,
      },
    ],
  }
})

const chartOptions = computed<ChartOptions<'line'>>(() => {
  const gridColor = isDark.value ? 'rgba(242, 241, 236, 0.08)' : 'rgba(23, 22, 20, 0.08)'
  const tickColor = isDark.value ? '#9A9E99' : '#5C5A54'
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
          font: { family: '"IBM Plex Mono", monospace', size: 11 },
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
          font: { family: '"IBM Plex Mono", monospace', size: 11 },
          callback: (val) => `${val}%`,
        },
      },
    },
  }
})
</script>

<template>
  <section class="flex h-full flex-col justify-between p-4 sm:p-5">
    <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-baseline gap-2">
        <span class="font-mono text-[11px] font-semibold text-[#5C5A54] dark:text-[#9A9E99]">01</span>
        <h2 class="text-base font-bold tracking-tight text-[#171614] dark:text-[#F2F1EC]">
          {{ t('mix.trendTitle') }}
        </h2>
      </div>
      <div class="flex flex-wrap items-center gap-3 text-xs font-medium text-[#5C5A54] sm:gap-4 dark:text-[#9A9E99]">
        <span class="inline-flex items-center gap-1.5">
          <span class="h-2 w-2 rounded-xs bg-[#0F7652] dark:bg-[#22A876]" />
          {{ t('mix.trendLegendClean') }}
        </span>
        <span v-if="optimalIndices" class="inline-flex items-center gap-1.5">
          <span class="h-2.5 w-2.5 rounded-xs border border-dashed border-[#0F7652] bg-[#0F7652]/15 dark:border-[#22A876] dark:bg-[#22A876]/20" />
          {{ t('mix.trendLegendOptimal') }}
        </span>
      </div>
    </div>

    <div class="h-52 w-full sm:h-60">
      <Line
        v-if="series.length > 0"
        :data="chartData"
        :options="chartOptions"
        :plugins="[optimalBandPlugin]"
      />
    </div>
  </section>
</template>
