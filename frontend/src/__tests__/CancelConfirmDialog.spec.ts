import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import CancelConfirmDialog from '../components/CancelConfirmDialog.vue'
import { i18n, setAppLocale } from '../i18n'
import type { Reservation } from '../types/api'

const sampleBooking: Reservation = {
  id: 'res-99',
  chargerId: 'c1',
  chargerCode: 'CHG-01',
  chargerName: 'EcoFast North Bay #1',
  chargerLocation: 'London Canary Wharf',
  chargerPowerKw: 150,
  chargerConnectorType: 'CCS2',
  startTime: '2099-06-15T10:00:00Z',
  endTime: '2099-06-15T12:00:00Z',
  durationHours: 2,
  status: 'ACTIVE',
  isMine: true,
  createdAt: '2099-06-14T10:00:00Z',
  cancelledAt: null,
}

describe('CancelConfirmDialog', () => {
  beforeEach(() => {
    setAppLocale('en')
  })

  it('shows booking details, closes on Keep booking or Escape, and emits confirm with id', async () => {
    const wrapper = mount(CancelConfirmDialog, {
      global: {
        plugins: [i18n],
        stubs: { teleport: true },
      },
      props: {
        reservation: sampleBooking,
        timezone: 'UTC',
        submitting: false,
      },
    })

    expect(wrapper.find('[role="dialog"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('Cancel this booking?')
    expect(wrapper.text()).toContain('CHG-01')

    const keepBtn = wrapper.findAll('button').find((b) => b.text().includes('Keep booking'))
    await keepBtn!.trigger('click')
    expect(wrapper.emitted('cancel')).toHaveLength(1)

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(wrapper.emitted('cancel')).toHaveLength(2)

    const confirmBtn = wrapper.findAll('button').find((b) => b.text().includes('Yes, cancel booking'))
    await confirmBtn!.trigger('click')
    expect(wrapper.emitted('confirm')?.[0]).toEqual(['res-99'])
  })
})
