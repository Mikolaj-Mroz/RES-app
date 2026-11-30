<script setup lang="ts">
import { nextTick, onUnmounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, Loader2 } from 'lucide-vue-next'
import type { Reservation } from '../types/api'
import { formatSlotDateTime } from '../utils/time'

const props = defineProps<{
  reservation: Reservation | null
  timezone: string
  submitting: boolean
}>()

const emit = defineEmits<{
  cancel: []
  confirm: [reservationId: string]
}>()

const { t, locale } = useI18n()
const dialogRef = ref<HTMLElement | null>(null)
const keepButtonRef = ref<HTMLButtonElement | null>(null)

function handleKeydown(event: KeyboardEvent): void {
  if (!props.reservation) return
  if (event.key === 'Escape' && !props.submitting) {
    event.preventDefault()
    emit('cancel')
    return
  }
  if (event.key === 'Tab' && dialogRef.value) {
    const focusables = dialogRef.value.querySelectorAll<HTMLElement>(
      'button:not([disabled]), [tabindex]:not([tabindex="-1"])'
    )
    if (focusables.length === 0) return
    const first = focusables[0]
    const last = focusables[focusables.length - 1]
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault()
      last.focus()
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault()
      first.focus()
    }
  }
}

watch(
  () => props.reservation,
  async (res) => {
    if (res) {
      window.addEventListener('keydown', handleKeydown)
      await nextTick()
      keepButtonRef.value?.focus()
    } else {
      window.removeEventListener('keydown', handleKeydown)
    }
  },
  { immediate: true }
)

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <Teleport to="body">
    <Transition
      enter-active-class="transition duration-150 ease-out"
      enter-from-class="opacity-0"
      enter-to-class="opacity-100"
      leave-active-class="transition duration-100 ease-in"
      leave-from-class="opacity-100"
      leave-to-class="opacity-0"
    >
      <div
        v-if="reservation"
        class="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/60 p-4 backdrop-blur-xs sm:items-center"
        @click.self="!submitting && emit('cancel')"
      >
        <div
          ref="dialogRef"
          role="dialog"
          aria-modal="true"
          aria-labelledby="cancel-dialog-title"
          aria-describedby="cancel-dialog-desc"
          class="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-5 shadow-xl sm:p-6 dark:border-slate-800 dark:bg-slate-900"
        >
          <div class="flex items-start gap-3">
            <div
              class="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-rose-100 text-rose-700 dark:bg-rose-950 dark:text-rose-300"
            >
              <AlertTriangle class="h-5 w-5" />
            </div>
            <div class="space-y-1">
              <h3 id="cancel-dialog-title" class="text-base font-bold text-slate-900 dark:text-white">
                {{ t('reservations.confirmCancelTitle') }}
              </h3>
              <p id="cancel-dialog-desc" class="text-sm text-slate-600 dark:text-slate-300">
                {{ t('reservations.confirmCancelBody') }}
              </p>
            </div>
          </div>

          <div
            class="mt-4 rounded-xl bg-slate-100/80 px-3.5 py-3 text-xs dark:bg-slate-950/70"
          >
            <p class="font-semibold text-slate-900 dark:text-white">
              <span class="font-mono text-emerald-700 dark:text-emerald-400">{{ reservation.chargerCode }}</span>
              · {{ reservation.chargerName }}
            </p>
            <p class="mt-1 font-mono text-slate-600 dark:text-slate-300">
              {{ formatSlotDateTime(reservation.startTime, locale, timezone) }} →
              {{ formatSlotDateTime(reservation.endTime, locale, timezone) }}
              ({{ t('optimal.hoursShort', { n: reservation.durationHours }) }})
            </p>
          </div>

          <div class="mt-5 flex flex-col-reverse gap-2.5 sm:flex-row sm:justify-between">
            <button
              ref="keepButtonRef"
              type="button"
              :disabled="submitting"
              class="inline-flex min-h-11 items-center justify-center rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-emerald-500 focus-visible:outline-none disabled:opacity-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
              @click="emit('cancel')"
            >
              {{ t('reservations.keepBooking') }}
            </button>

            <button
              type="button"
              :disabled="submitting"
              class="inline-flex min-h-11 items-center justify-center gap-2 rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white shadow-xs transition hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2 focus-visible:outline-none disabled:opacity-50 dark:focus-visible:ring-offset-slate-900"
              @click="emit('confirm', reservation.id)"
            >
              <Loader2 v-if="submitting" class="h-4 w-4 animate-spin" />
              <span>{{ submitting ? t('reservations.cancelling') : t('reservations.confirmCancelAction') }}</span>
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
