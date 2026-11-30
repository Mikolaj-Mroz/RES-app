export interface DayEnergyMix {
  date: string
  intervalCount: number
  expectedIntervals: number
  partial: boolean
  cleanestDay: boolean
  cleanEnergyPercentage: number
  fuelShares: Record<string, number>
}

export interface ForecastPoint {
  from: string
  to: string
  cleanEnergyPercentage: number
}

export interface EnergyMixResponse {
  timezone: string
  fetchedAt: string
  staleData: boolean
  days: DayEnergyMix[]
  forecastSeries: ForecastPoint[]
}

export interface OptimalWindowResponse {
  startTime: string
  endTime: string
  durationHours: number
  cleanEnergyPercentage: number
  staleData: boolean
}

export interface Charger {
  id: string
  code: string
  name: string
  location: string
  powerKw: number
  connectorType: string
}

export type ReservationStatus = 'ACTIVE' | 'CANCELLED'

export interface Reservation {
  id: string
  chargerId: string
  chargerCode: string
  chargerName: string
  chargerLocation: string
  chargerPowerKw: number
  chargerConnectorType: string
  startTime: string
  endTime: string
  durationHours: number
  status: ReservationStatus
  isMine: boolean
  createdAt: string
  cancelledAt: string | null
}

export interface CreateReservationPayload {
  chargerId: string
  startTime: string
  durationHours: number
}

export interface ApiErrorBody {
  code: string
  message: string
  timestamp: string
}

export interface OptimalBookingPrefill {
  startTime: string
  durationHours: number
  chargerId?: string | null
}
