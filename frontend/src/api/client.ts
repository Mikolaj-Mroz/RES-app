import type {
  ApiErrorBody,
  Charger,
  CreateReservationPayload,
  EnergyMixResponse,
  OptimalWindowResponse,
  Reservation,
} from '../types/api'
import { getOrCreateClientId } from '../utils/clientId'

const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/+$/, '')

export class ApiRequestError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, message: string) {
    super(message)
    this.status = status
    this.code = code
  }
}

async function requestJson<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  headers.set('X-Client-Id', getOrCreateClientId())
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...init,
      headers,
    })
  } catch {
    throw new ApiRequestError(0, 'NETWORK_ERROR', 'Network connection failed')
  }

  if (!response.ok) {
    let body: Partial<ApiErrorBody> | null = null
    try {
      body = (await response.json()) as Partial<ApiErrorBody>
    } catch {
      body = null
    }
    throw new ApiRequestError(
      response.status,
      body?.code || 'HTTP_ERROR',
      body?.message || response.statusText || 'Request failed'
    )
  }

  return (await response.json()) as T
}

export function fetchEnergyMix(timezone: string): Promise<EnergyMixResponse> {
  const qs = new URLSearchParams({ timezone })
  return requestJson<EnergyMixResponse>(`/api/energy-mix?${qs.toString()}`)
}

export function fetchOptimalWindow(
  durationHours: number,
  chargerId?: string | null
): Promise<OptimalWindowResponse> {
  const qs = new URLSearchParams({ durationHours: String(durationHours) })
  if (chargerId) {
    qs.set('chargerId', chargerId)
  }
  return requestJson<OptimalWindowResponse>(`/api/optimal-window?${qs.toString()}`)
}

export function fetchChargers(): Promise<Charger[]> {
  return requestJson<Charger[]>('/api/chargers')
}

export function fetchCalendarReservations(fromIso: string, toIso: string): Promise<Reservation[]> {
  const qs = new URLSearchParams({ from: fromIso, to: toIso })
  return requestJson<Reservation[]>(`/api/reservations?${qs.toString()}`)
}

export function fetchMyReservations(includeCancelled: boolean): Promise<Reservation[]> {
  const qs = new URLSearchParams({ includeCancelled: String(includeCancelled) })
  return requestJson<Reservation[]>(`/api/reservations/mine?${qs.toString()}`)
}

export function createReservation(payload: CreateReservationPayload): Promise<Reservation> {
  return requestJson<Reservation>('/api/reservations', {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export function cancelReservation(reservationId: string): Promise<Reservation> {
  return requestJson<Reservation>(`/api/reservations/${reservationId}`, {
    method: 'DELETE',
  })
}
