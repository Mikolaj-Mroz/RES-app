import { describe, expect, it } from 'vitest'
import type { Reservation } from '../types/api'
import { generateReservationsCsv, generateReservationsIcs } from '../utils/export'

const sampleReservation: Reservation = {
  id: 'res-123',
  chargerId: 'chg-1',
  chargerCode: 'CHG-01',
  chargerName: 'EcoFast North Bay #1',
  chargerLocation: 'London Canary Wharf, Level B1',
  chargerPowerKw: 150,
  chargerConnectorType: 'CCS2',
  startTime: '2099-06-15T12:30:00Z',
  endTime: '2099-06-15T15:30:00Z',
  durationHours: 3,
  status: 'ACTIVE',
  isMine: true,
  createdAt: '2099-06-14T09:00:00Z',
  cancelledAt: null,
}

describe('reservation export utilities', () => {
  it('generates valid RFC 5545 .ics calendar payload with UTC timestamps and escaped commas', () => {
    const ics = generateReservationsIcs([sampleReservation])

    expect(ics).toContain('BEGIN:VCALENDAR\r\n')
    expect(ics).toContain('BEGIN:VEVENT\r\n')
    expect(ics).toContain('DTSTART:20990615T123000Z\r\n')
    expect(ics).toContain('DTEND:20990615T153000Z\r\n')
    expect(ics).toContain('LOCATION:London Canary Wharf\\, Level B1\r\n')
    expect(ics).toContain('STATUS:CONFIRMED\r\n')
    expect(ics).toContain('END:VCALENDAR\r\n')
  })

  it('generates UTF-8 BOM CSV with properly quoted cells containing commas', () => {
    const csv = generateReservationsCsv([sampleReservation], 'en', 'UTC')

    expect(csv.startsWith('\uFEFFID,Charger Code,Charger Name')).toBe(true)
    expect(csv).toContain('"London Canary Wharf, Level B1"')
    expect(csv).toContain(',2099-06-15T12:30:00Z,2099-06-15T15:30:00Z,3,ACTIVE')
  })
})
