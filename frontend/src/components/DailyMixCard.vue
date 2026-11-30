<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ChevronDown, ChevronUp, Leaf } from 'lucide-vue-next'
import type { DayEnergyMix } from '../types/api'
import { FUEL_META_LIST, getFuelMeta } from '../utils/fuels'
import { formatLocalDateLabel } from '../utils/time'

const props = defineProps<{
  day: DayEnergyMix
  dayIndex: number
}>()

const { t, locale } = useI18n()
const showAllSources = ref(false)
const hoveredFuelKey = ref<string | null>(null)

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

const cleanSegments = computed(() =>
  orderedFuels.value.filter((f) => f.meta.isClean && f.value > 0)
)

const nonCleanSegments = computed(() =>
  orderedFuels.value.filter((f) => !f.meta.isClean && f.value > 0)
)

const totalShare = computed(() =>
  Math.max(
    1,
    orderedFuels.value.reduce((acc, f) => acc + f.value, 0)
  )
)

const visibleFuels = computed(() =>
  showAllSources.value ? orderedFuels.value : orderedFuels.value.slice(0, 4)
)
</script>

<template>
  <article class="relative flex flex-col p-4 sm:p-5">
    <div
      v-if="day.cleanestDay"
      aria-hidden="true"
      class="pointer-events-none absolute inset-x-0 top-0 h-0.5 bg-[#0F7652] dark:bg-[#22A876]"
    />

    <div class="flex items-start justify-between gap-2">
      <div>
        <div class="flex flex-wrap items-center gap-2">
          <h3 class="text-sm font-bold text-[#171614] dark:text-[#F2F1EC]">{{ relativeTitle }}</h3>
          <span
            v-if="day.cleanestDay"
            class="inline-flex items-center rounded bg-[#E6F2EC] px-1.5 py-0.5 text-[11px] font-semibold text-[#0F7652] dark:bg-[#0F7652]/25 dark:text-[#6EE7B7]"
          >
            {{ t('mix.cleanestBadge') }}
          </span>
          <span
            v-if="day.partial"
            class="rounded bg-[#EAE8E1] px-1.5 py-0.5 font-mono text-[11px] font-medium tabular-nums text-[#5C5A54] dark:bg-[#1B1F1D] dark:text-[#9A9E99]"
          >
            {{ t('mix.partialBadge', { count: day.intervalCount, expected: day.expectedIntervals }) }}
          </span>
        </div>
        <p class="mt-0.5 text-xs font-medium text-[#5C5A54] dark:text-[#9A9E99]">{{ dateSubtitle }}</p>
      </div>

      <div v-if="day.intervalCount > 0" class="shrink-0 text-right">
        <p class="font-mono text-2xl font-bold leading-none tabular-nums text-[#0F7652] dark:text-[#22A876]">
          {{ day.cleanEnergyPercentage.toFixed(1) }}%
        </p>
        <p class="mt-1 text-[11px] font-medium text-[#5C5A54] dark:text-[#9A9E99]">
          {{ t('mix.cleanShare') }}
        </p>
      </div>
    </div>

    <div v-if="day.intervalCount === 0" class="my-6 text-left text-xs text-[#5C5A54] dark:text-[#9A9E99]">
      {{ t('mix.noData') }}
    </div>

    <template v-else>
      <!-- Precision segmented horizontal telemetry bar: clean sources left, non-clean right -->
      <div class="my-4 space-y-1.5">
        <div
          class="flex h-3.5 w-full items-stretch gap-0.5 overflow-hidden rounded-xs bg-[#EAE8E1] p-0.5 dark:bg-[#1B1F1D]"
          role="img"
          :aria-label="`${relativeTitle}: ${day.cleanEnergyPercentage.toFixed(1)}% ${t('mix.cleanShare')}`"
        >
          <div
            v-for="seg in cleanSegments"
            :key="seg.key"
            class="h-full min-w-[2px] rounded-[1px] transition-opacity duration-150 ease-out"
            :class="hoveredFuelKey && hoveredFuelKey !== seg.key ? 'opacity-40' : 'opacity-100'"
            :style="{
              width: `${(seg.value / totalShare) * 100}%`,
              backgroundColor: seg.meta.color,
            }"
            :title="`${t(`fuels.${seg.key}`, seg.key)}: ${seg.value.toFixed(1)}%`"
            @mouseenter="hoveredFuelKey = seg.key"
            @mouseleave="hoveredFuelKey = null"
          />
          <div
            v-if="cleanSegments.length > 0 && nonCleanSegments.length > 0"
            class="mx-0.5 w-px shrink-0 bg-[#171614]/35 dark:bg-[#F2F1EC]/35"
          />
          <div
            v-for="seg in nonCleanSegments"
            :key="seg.key"
            class="h-full min-w-[2px] rounded-[1px] transition-opacity duration-150 ease-out"
            :class="hoveredFuelKey && hoveredFuelKey !== seg.key ? 'opacity-40' : 'opacity-100'"
            :style="{
              width: `${(seg.value / totalShare) * 100}%`,
              backgroundColor: seg.meta.color,
            }"
            :title="`${t(`fuels.${seg.key}`, seg.key)}: ${seg.value.toFixed(1)}%`"
            @mouseenter="hoveredFuelKey = seg.key"
            @mouseleave="hoveredFuelKey = null"
          />
        </div>
      </div>

      <ul class="space-y-1.5 border-t border-[#EAE8E1] pt-3 text-xs dark:border-[#262B28]">
        <li
          v-for="item in visibleFuels"
          :key="item.key"
          class="flex items-center justify-between gap-2 rounded px-1 py-0.5 transition-colors duration-150 ease-out"
          :class="hoveredFuelKey === item.key ? 'bg-[#EAE8E1]/70 dark:bg-[#1B1F1D]' : ''"
          @mouseenter="hoveredFuelKey = item.key"
          @mouseleave="hoveredFuelKey = null"
        >
          <span class="flex items-center gap-2 text-[#171614] dark:text-[#E5E4DE]">
            <span class="h-2 w-2 shrink-0 rounded-[1px]" :style="{ backgroundColor: item.meta.color }" />
            <span>{{ t(`fuels.${item.key}`, item.key) }}</span>
            <Leaf
              v-if="item.meta.isClean"
              class="h-3 w-3 text-[#0F7652] dark:text-[#22A876]"
              :title="t('mix.cleanFuelTag')"
            />
          </span>
          <span class="font-mono font-semibold tabular-nums text-[#171614] dark:text-[#F2F1EC]">
            {{ item.value.toFixed(1) }}%
          </span>
        </li>
      </ul>

      <button
        v-if="orderedFuels.length > 4"
        type="button"
        class="mt-2 inline-flex min-h-10 w-full items-center justify-start gap-1 rounded-md px-1 text-xs font-semibold text-[#5C5A54] transition-colors duration-150 ease-out hover:bg-[#EAE8E1]/70 hover:text-[#171614] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:text-[#9A9E99] dark:hover:bg-[#1B1F1D] dark:hover:text-[#F2F1EC]"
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
