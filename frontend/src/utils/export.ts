import type { Reservation } from '../types/api'
import { formatSlotDateTime } from './time'

function toIcsUtc(iso: string): string {
  return new Date(iso)
    .toISOString()
    .replace(/[-:]/g, '')
    .replace(/\.\d{3}/, '')
}

function escapeIcsText(value: string): string {
  return value
    .replace(/\\/g, '\\\\')
    .replace(/;/g, '\\;')
    .replace(/,/g, '\\,')
    .replace(/\r?\n/g, '\\n')
}

export function generateReservationsIcs(reservations: Reservation[]): string {
  const lines: string[] = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//GridPulse UK//EV Smart Charging//EN',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
  ]

  for (const res of reservations) {
    const summary = `EV Charging: ${res.chargerCode} (${res.chargerName})`
    const description = `Connector: ${res.chargerConnectorType}, Power: ${res.chargerPowerKw} kW, Duration: ${res.durationHours}h`
    lines.push(
      'BEGIN:VEVENT',
      `UID:${res.id}@gridpulse.uk`,
      `DTSTAMP:${toIcsUtc(res.createdAt)}`,
      `DTSTART:${toIcsUtc(res.startTime)}`,
      `DTEND:${toIcsUtc(res.endTime)}`,
      `SUMMARY:${escapeIcsText(summary)}`,
      `LOCATION:${escapeIcsText(res.chargerLocation)}`,
      `DESCRIPTION:${escapeIcsText(description)}`,
      `STATUS:${res.status === 'CANCELLED' ? 'CANCELLED' : 'CONFIRMED'}`,
      'END:VEVENT'
    )
  }

  lines.push('END:VCALENDAR')
  return `${lines.join('\r\n')}\r\n`
}

function escapeCsvCell(value: string | number): string {
  const str = String(value)
  if (/[",\r\n]/.test(str)) {
    return `"${str.replace(/"/g, '""')}"`
  }
  return str
}

export function generateReservationsCsv(
  reservations: Reservation[],
  locale: string,
  timeZone: string
): string {
  const header = [
    'ID',
    'Charger Code',
    'Charger Name',
    'Location',
    'Power (kW)',
    'Connector',
    'Start (Local)',
    'End (Local)',
    'Start (UTC)',
    'End (UTC)',
    'Duration (h)',
    'Status',
  ]

  const rows = reservations.map((r) => [
    r.id,
    r.chargerCode,
    r.chargerName,
    r.chargerLocation,
    r.chargerPowerKw,
    r.chargerConnectorType,
    formatSlotDateTime(r.startTime, locale, timeZone),
    formatSlotDateTime(r.endTime, locale, timeZone),
    r.startTime,
    r.endTime,
    r.durationHours,
    r.status,
  ])

  const csvLines = [header, ...rows].map((row) => row.map(escapeCsvCell).join(','))
  return `\uFEFF${csvLines.join('\r\n')}\r\n`
}

export function downloadTextFile(filename: string, content: string, mimeType: string): void {
  const blob = new Blob([content], { type: mimeType })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}
