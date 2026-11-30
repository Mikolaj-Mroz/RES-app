import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import ChargerCalendarGrid from '../components/ChargerCalendarGrid.vue'
import { i18n, setAppLocale } from '../i18n'
import type { Charger, Reservation } from '../types/api'

const chargers: Charger[] = [
  {
    id: 'c1',
    code: 'CHG-01',
    name: 'Bay #1',
    location: 'London',
    powerKw: 150,
    connectorType: 'CCS2',
  },
  {
    id: 'c2',
    code: 'CHG-02',
    name: 'Bay #2',
    location: 'London',
    powerKw: 50,
    connectorType: 'CCS2',
  },
  {
    id: 'c3',
    code: 'CHG-03',
    name: 'Bay #3',
    location: 'Manchester',
    powerKw: 22,
    connectorType: 'Type 2',
  },
  {
    id: 'c4',
    code: 'CHG-04',
    name: 'Bay #4',
    location: 'Bristol',
    powerKw: 150,
    connectorType: 'CCS2',
  },
]

const reservations: Reservation[] = [
  {
    id: 'r1',
    chargerId: 'c1',
    chargerCode: 'CHG-01',
    chargerName: 'Bay #1',
    chargerLocation: 'London',
    chargerPowerKw: 150,
    chargerConnectorType: 'CCS2',
    startTime: '2099-06-15T10:00:00Z',
    endTime: '2099-06-15T12:00:00Z',
    durationHours: 2,
    status: 'ACTIVE',
    isMine: true,
    createdAt: '2099-06-14T10:00:00Z',
    cancelledAt: null,
  },
  {
    id: 'r2',
    chargerId: 'c2',
    chargerCode: 'CHG-02',
    chargerName: 'Bay #2',
    chargerLocation: 'London',
    chargerPowerKw: 50,
    chargerConnectorType: 'CCS2',
    startTime: '2099-06-14T23:00:00Z',
    endTime: '2099-06-15T02:00:00Z',
    durationHours: 3,
    status: 'ACTIVE',
    isMine: false,
    createdAt: '2099-06-14T10:00:00Z',
    cancelledAt: null,
  },
]

describe('ChargerCalendarGrid', () => {
  beforeEach(() => {
    setAppLocale('en')
  })

  it('renders 4 chargers, distinguishes own vs occupied midnight-crossing slots, and emits selectSlot', async () => {
    const wrapper = mount(ChargerCalendarGrid, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        reservations,
        selectedDate: '2099-06-15',
        timezone: 'UTC',
        loading: false,
        cancellingId: null,
      },
    })

    for (const ch of chargers) {
      expect(wrapper.text()).toContain(ch.code)
    }
    expect(wrapper.text()).toContain('Your booking')
    expect(wrapper.text()).toContain('Occupied')

    // Only own booking gets a Cancel button in the 4-charger desktop grid
    const desktopGrid = wrapper.find('[data-testid="desktop-calendar-grid"]')
    const cancelButtons = desktopGrid.findAll('button').filter((b) => b.text().includes('Cancel'))
    expect(cancelButtons).toHaveLength(1)

    await wrapper.find('[data-testid="slot-CHG-03-14:30"]').trigger('click')
    expect(wrapper.emitted('selectSlot')?.[0]).toEqual([
      {
        chargerId: 'c3',
        dateIso: '2099-06-15',
        hhmm: '14:30',
      },
    ])
  })

  it('displays the active day label instead of always showing Today when switching days', async () => {
    const wrapper = mount(ChargerCalendarGrid, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        reservations: [],
        selectedDate: '2099-06-15',
        timezone: 'UTC',
        loading: false,
        cancellingId: null,
      },
    })

    const label = wrapper.find('[data-testid="calendar-selected-day-label"]')
    expect(label.text()).not.toBe('Today')
    expect(label.text()).toContain('Jun')
  })

  it('renders a live reservation preview block and flags overlap conflicts', () => {
    const startMs = Date.parse('2099-06-15T14:00:00Z')
    const endMs = Date.parse('2099-06-15T16:00:00Z')

    const freeWrapper = mount(ChargerCalendarGrid, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        reservations,
        selectedDate: '2099-06-15',
        timezone: 'UTC',
        loading: false,
        cancellingId: null,
        preview: { chargerId: 'c3', startMs, endMs, dateIso: '2099-06-15' },
      },
    })

    const freePreview = freeWrapper.find('[data-testid="calendar-preview-block"]')
    expect(freePreview.exists()).toBe(true)
    expect(freePreview.text()).toContain('Preview')
    expect(freePreview.text()).toContain('14:00–16:00')

    const conflictWrapper = mount(ChargerCalendarGrid, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        reservations,
        selectedDate: '2099-06-15',
        timezone: 'UTC',
        loading: false,
        cancellingId: null,
        preview: {
          chargerId: 'c1',
          startMs: Date.parse('2099-06-15T11:00:00Z'),
          endMs: Date.parse('2099-06-15T13:00:00Z'),
          dateIso: '2099-06-15',
        },
      },
    })

    const conflictPreview = conflictWrapper.find('[data-testid="calendar-preview-block"]')
    expect(conflictPreview.exists()).toBe(true)
    expect(conflictPreview.text()).toContain('Conflict')
  })
})
