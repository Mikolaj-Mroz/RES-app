export function getBrowserTimezone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
  } catch {
    return 'UTC'
  }
}

export function formatLocalDateLabel(dateIso: string, locale: string): string {
  const [year, month, day] = dateIso.split('-').map(Number)
  const utcDate = new Date(Date.UTC(year, month - 1, day, 12, 0, 0))
  return new Intl.DateTimeFormat(locale, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    timeZone: 'UTC',
  }).format(utcDate)
}

export function formatSlotTime(instantIso: string, locale: string, timeZone: string): string {
  return new Intl.DateTimeFormat(locale, {
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
    timeZone,
  }).format(new Date(instantIso))
}

export function formatSlotDateTime(instantIso: string, locale: string, timeZone: string): string {
  return new Intl.DateTimeFormat(locale, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
    timeZone,
  }).format(new Date(instantIso))
}

export function toLocalDateKey(instantIso: string, timeZone: string): string {
  const parts = new Intl.DateTimeFormat('en-CA', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    timeZone,
  }).formatToParts(new Date(instantIso))

  const map = Object.fromEntries(parts.map((p) => [p.type, p.value]))
  return `${map.year}-${map.month}-${map.day}`
}

export function isMidnightCrossover(startIso: string, endIso: string, timeZone: string): boolean {
  return toLocalDateKey(startIso, timeZone) !== toLocalDateKey(endIso, timeZone)
}

export const HALF_HOUR_OPTIONS: string[] = Array.from({ length: 48 }, (_, idx) => {
  const hh = String(Math.floor(idx / 2)).padStart(2, '0')
  const mm = idx % 2 === 0 ? '00' : '30'
  return `${hh}:${mm}`
})

export function zonedLocalToUtcMs(dateIso: string, hhmm: string, timeZone: string): number {
  const [y, m, d] = dateIso.split('-').map(Number)
  const [hh, mm] = hhmm.split(':').map(Number)
  const guessUtc = Date.UTC(y, m - 1, d, hh, mm, 0, 0)

  const offsetAt = (utcMs: number): number => {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }).formatToParts(new Date(utcMs))
    const map = Object.fromEntries(parts.map((p) => [p.type, Number(p.value)]))
    const asUtc = Date.UTC(
      map.year,
      map.month - 1,
      map.day,
      map.hour === 24 ? 0 : map.hour,
      map.minute,
      map.second
    )
    return asUtc - utcMs
  }

  const firstPass = guessUtc - offsetAt(guessUtc)
  return guessUtc - offsetAt(firstPass)
}

export function instantToLocalDateAndSlot(
  instantIso: string,
  timeZone: string
): { dateIso: string; hhmm: string } {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date(instantIso))
  const map = Object.fromEntries(parts.map((p) => [p.type, p.value]))
  const hh = map.hour === '24' ? '00' : map.hour
  const minuteNum = Number(map.minute)
  const snappedMin = minuteNum >= 30 ? '30' : '00'
  return {
    dateIso: `${map.year}-${map.month}-${map.day}`,
    hhmm: `${hh}:${snappedMin}`,
  }
}

export function addDaysToDateIso(dateIso: string, deltaDays: number): string {
  const [y, m, d] = dateIso.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d + deltaDays, 12, 0, 0))
  return dt.toISOString().slice(0, 10)
}

export function nextUpcomingLocalSlot(
  nowMs: number,
  timeZone: string
): { dateIso: string; hhmm: string } {
  const nextBoundaryMs = (Math.floor(nowMs / 1_800_000) + 1) * 1_800_000
  return instantToLocalDateAndSlot(new Date(nextBoundaryMs).toISOString(), timeZone)
}
