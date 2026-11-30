import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError, createReservation } from '../api/client'
import ReservationForm from '../components/ReservationForm.vue'
import { i18n, setAppLocale } from '../i18n'
import type { Charger } from '../types/api'

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api/client')>()
  return {
    ...actual,
    createReservation: vi.fn(),
  }
})

const chargers: Charger[] = [
  {
    id: '11111111-1111-4111-8111-111111111101',
    code: 'CHG-01',
    name: 'EcoFast North Bay #1',
    location: 'London Canary Wharf, Level B1',
    powerKw: 150,
    connectorType: 'CCS2',
  },
  {
    id: '11111111-1111-4111-8111-111111111102',
    code: 'CHG-02',
    name: 'EcoFast North Bay #2',
    location: 'London Canary Wharf, Level B1',
    powerKw: 50,
    connectorType: 'CCS2',
  },
]

describe('ReservationForm', () => {
  beforeEach(() => {
    setAppLocale('en')
    vi.clearAllMocks()
  })

  it('pre-fills date, time, and duration from optimalPrefill while preserving selected charger', async () => {
    const wrapper = mount(ReservationForm, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        timezone: 'UTC',
        optimalPrefill: null,
        calendarSlotSelection: null,
      },
    })

    await wrapper.find('#booking-charger').setValue(chargers[1].id)
    await wrapper.setProps({
      optimalPrefill: {
        seq: 1,
        startTime: '2099-05-10T13:30:00Z',
        durationHours: 4,
      },
    })

    expect((wrapper.find('#booking-charger').element as HTMLSelectElement).value).toBe(chargers[1].id)
    expect((wrapper.find('#booking-date').element as HTMLInputElement).value).toBe('2099-05-10')
    expect((wrapper.find('#booking-time').element as HTMLSelectElement).value).toBe('13:30')
    expect(wrapper.find('[data-testid="optimal-prefill-badge"]').text()).toContain('Pre-filled from Optimal Window')
    expect(wrapper.find('[data-testid="booking-window-summary"]').text()).toMatch(/May 10|10 May/)

    // Auto-switches to first available charger when currently selected charger is busy
    await wrapper.setProps({
      optimalPrefill: {
        seq: 2,
        startTime: '2099-05-10T15:00:00Z',
        durationHours: 2,
        busyChargerIds: [chargers[1].id],
        suggestedChargerId: chargers[0].id,
        allChargersBusy: false,
      },
    })
    expect((wrapper.find('#booking-charger').element as HTMLSelectElement).value).toBe(chargers[0].id)

    // Warns immediately when all chargers are occupied during the optimal window
    await wrapper.setProps({
      optimalPrefill: {
        seq: 3,
        startTime: '2099-05-10T18:00:00Z',
        durationHours: 2,
        busyChargerIds: [chargers[0].id, chargers[1].id],
        suggestedChargerId: null,
        allChargersBusy: true,
      },
    })
    expect(wrapper.find('[role="alert"]').text()).toContain('All chargers are already booked')
  })

  it('rejects past slot client-side without calling API and renders 409 conflict banner', async () => {
    const wrapper = mount(ReservationForm, {
      global: { plugins: [i18n] },
      props: {
        chargers,
        timezone: 'UTC',
        optimalPrefill: null,
        calendarSlotSelection: null,
      },
    })

    await wrapper.find('#booking-date').setValue('2020-01-01')
    await wrapper.find('#booking-time').setValue('10:00')
    await wrapper.find('form').trigger('submit')

    expect(createReservation).not.toHaveBeenCalled()
    expect(wrapper.find('[role="alert"]').text()).toContain('past')

    vi.mocked(createReservation).mockRejectedValueOnce(
      new ApiRequestError(409, 'RESERVATION_CONFLICT', 'Overlap')
    )

    await wrapper.find('#booking-date').setValue('2099-05-10')
    await wrapper.find('#booking-time').setValue('14:00')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(createReservation).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[role="alert"]').text()).toContain('already reserved')
  })
})
