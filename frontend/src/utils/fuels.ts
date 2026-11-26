export interface FuelMeta {
  key: string
  color: string
  isClean: boolean
}

export const FUEL_META_LIST: FuelMeta[] = [
  { key: 'wind', color: '#10b981', isClean: true },
  { key: 'solar', color: '#f59e0b', isClean: true },
  { key: 'nuclear', color: '#06b6d4', isClean: true },
  { key: 'hydro', color: '#3b82f6', isClean: true },
  { key: 'biomass', color: '#84cc16', isClean: true },
  { key: 'gas', color: '#64748b', isClean: false },
  { key: 'imports', color: '#a855f7', isClean: false },
  { key: 'coal', color: '#dc2626', isClean: false },
  { key: 'other', color: '#94a3b8', isClean: false },
]

export const FUEL_META_MAP: Record<string, FuelMeta> = Object.fromEntries(
  FUEL_META_LIST.map((item) => [item.key, item])
)

export function getFuelMeta(key: string): FuelMeta {
  return (
    FUEL_META_MAP[key] ?? {
      key,
      color: '#94a3b8',
      isClean: false,
    }
  )
}
