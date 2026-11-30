<script setup lang="ts">
import { AlertCircle, CheckCircle2, RotateCcw, X } from 'lucide-vue-next'

export interface ToastNotice {
  id: number
  kind: 'success' | 'error'
  message: string
  undoLabel?: string
  onUndo?: () => void | Promise<void>
}

defineProps<{
  toast: ToastNotice | null
}>()

const emit = defineEmits<{
  dismiss: []
}>()
</script>

<template>
  <Transition
    enter-active-class="transition duration-150 ease-out"
    enter-from-class="translate-y-2 opacity-0"
    enter-to-class="translate-y-0 opacity-100"
    leave-active-class="transition duration-150 ease-in"
    leave-from-class="translate-y-0 opacity-100"
    leave-to-class="translate-y-2 opacity-0"
  >
    <div
      v-if="toast"
      role="status"
      aria-live="polite"
      class="fixed inset-x-4 bottom-4 z-50 flex items-center gap-3 rounded-lg border px-4 py-3 text-sm shadow-md sm:right-4 sm:left-auto sm:max-w-md"
      :class="
        toast.kind === 'success'
          ? 'border-[#DFDDD4] bg-[#FDFCFA] text-[#171614] dark:border-[#262B28] dark:bg-[#141715] dark:text-[#F2F1EC]'
          : 'border-rose-200 bg-rose-50 text-rose-900 dark:border-rose-900/60 dark:bg-rose-950 dark:text-rose-100'
      "
    >
      <CheckCircle2
        v-if="toast.kind === 'success'"
        class="h-4 w-4 shrink-0 text-[#0F7652] dark:text-[#22A876]"
      />
      <AlertCircle v-else class="h-4 w-4 shrink-0 text-rose-600 dark:text-rose-400" />

      <span class="font-medium">{{ toast.message }}</span>

      <button
        v-if="toast.onUndo && toast.undoLabel"
        type="button"
        class="inline-flex min-h-10 shrink-0 items-center gap-1.5 rounded-md bg-[#171614] px-3 py-1.5 text-xs font-semibold text-[#F2F1EC] transition-colors duration-150 ease-out hover:bg-[#3A3834] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:bg-[#F2F1EC] dark:text-[#171614] dark:hover:bg-[#DFDDD4]"
        @click="toast.onUndo()"
      >
        <RotateCcw class="h-3.5 w-3.5" />
        {{ toast.undoLabel }}
      </button>

      <button
        type="button"
        class="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-md text-[#5C5A54] transition-colors duration-150 ease-out hover:bg-[#EAE8E1] hover:text-[#171614] focus-visible:ring-2 focus-visible:ring-[#0F7652] focus-visible:outline-none dark:text-[#9A9E99] dark:hover:bg-[#1B1F1D] dark:hover:text-[#F2F1EC]"
        aria-label="Dismiss"
        @click="emit('dismiss')"
      >
        <X class="h-4 w-4" />
      </button>
    </div>
  </Transition>
</template>
