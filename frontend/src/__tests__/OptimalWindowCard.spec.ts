import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import OptimalWindowCard from '../components/OptimalWindowCard.vue'
import { i18n, setAppLocale } from '../i18n'

describe('OptimalWindowCard', () => {
  beforeEach(() => {
    setAppLocale('en')
  })

  it('displays formatted optimal window, emits duration change, and emits bookWindow payload', async () => {
    const wrapper = mount(OptimalWindowCard, {
      global: { plugins: [i18n] },
      props: {
        durationHours: 3,
        timezone: 'UTC',
        loading: false,
        errorCode: null,
        windowData: {
          startTime: '2026-11-27T23:00:00Z',
          endTime: '2026-11-28T02:00:00Z',
          durationHours: 3,
          cleanEnergyPercentage: 84.5,
          staleData: false,
        },
      },
    })

    expect(wrapper.text()).toContain('84.5%')
    expect(wrapper.text()).toContain('Crosses midnight')

    const fiveHourBtn = wrapper.findAll('button').find((b) => b.text().trim() === '5h')
    expect(fiveHourBtn).toBeDefined()
    await fiveHourBtn!.trigger('click')
    expect(wrapper.emitted('update:durationHours')?.[0]).toEqual([5])

    const bookBtn = wrapper.findAll('button').find((b) => b.text().includes('Book this optimal window'))
    expect(bookBtn).toBeDefined()
    await bookBtn!.trigger('click')
    expect(wrapper.emitted('bookWindow')?.[0]).toEqual([
      {
        startTime: '2026-11-27T23:00:00Z',
        durationHours: 3,
      },
    ])
  })
})
