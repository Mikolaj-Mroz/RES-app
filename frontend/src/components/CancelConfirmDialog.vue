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
        class="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/50 p-4 sm:items-center"
        @click.self="!submitting && emit('cancel')"
      >
        <div
          ref="dialogRef"
          role="dialog"
          aria-modal="true"
          aria-labelledby="cancel-dialog-title"
          aria-describedby="cancel-dialog-desc"
          class="w-full max-w-md rounded-lg border border-[#DFDDD4] bg-[#FDFCFA] p-5 shadow-lg sm:p-6 dark:border-[#262B28] dark:bg-[#141715]"
        >
          <div class="space-y-1.5">
            <div class="flex items-center gap-2">
              <AlertTriangle class="h-5 w-5 shrink-0 text-rose-600 dark:text-rose-400" />
              <h3 id="cancel-dialog-title" class="text-base font-bold text-[#171614] dark:text-[#F2F1EC]">
                {{ t('reservations.confirmCancelTitle') }}
              </h3>
            </div>
            <p id="cancel-dialog-desc" class="text-sm text-[#5C5A54] dark:text-[#9A9E99]">
              {{ t('reservations.confirmCancelBody') }}
            </p>
          </div>

          <div
            class="mt-4 rounded-md bg-[#EAE8E1]/75 px-3.5 py-3 text-xs dark:bg-[#1B1F1D]"
          >
            <p class="font-semibold text-[#171614] dark:text-[#F2F1EC]">
              <span class="font-mono text-[#0F7652] dark:text-[#22A876]">{{ reservation.chargerCode }}</span>
              · {{ reservation.chargerName }}
            </p>
            <p class="mt-1 font-mono tabular-nums text-[#5C5A54] dark:text-[#9A9E99]">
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
              class="inline-flex min-h-11 items-center justify-center rounded-md border border-[#DFDDD4] bg-[#FDFCFA] px-4 py-2 text-sm font-semibold text-[#171614] transition-colors duration-150 ease-out hover:bg-[#EAE8E1]/60 focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none disabled:opacity-50 dark:border-[#262B28] dark:bg-[#141715] dark:text-[#F2F1EC] dark:hover:bg-[#1B1F1D]"
              @click="emit('cancel')"
            >
              {{ t('reservations.keepBooking') }}
            </button>

            <button
              type="button"
              :disabled="submitting"
              class="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-rose-600 px-4 py-2 text-sm font-semibold text-white transition-colors duration-150 ease-out hover:bg-rose-700 focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2 focus-visible:outline-none disabled:opacity-50 dark:focus-visible:ring-offset-[#141715]"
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
