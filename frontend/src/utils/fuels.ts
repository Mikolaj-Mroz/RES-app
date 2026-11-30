export interface FuelMeta {
  key: string
  color: string
  isClean: boolean
}

export const FUEL_META_LIST: FuelMeta[] = [
  { key: 'wind', color: '#0F7652', isClean: true },
  { key: 'solar', color: '#C98A1A', isClean: true },
  { key: 'nuclear', color: '#1E6B7B', isClean: true },
  { key: 'hydro', color: '#2B5B84', isClean: true },
  { key: 'biomass', color: '#5E8B3E', isClean: true },
  { key: 'gas', color: '#7A766E', isClean: false },
  { key: 'imports', color: '#A39E93', isClean: false },
  { key: 'coal', color: '#3A3834', isClean: false },
  { key: 'other', color: '#C4C0B6', isClean: false },
]

export const FUEL_META_MAP: Record<string, FuelMeta> = Object.fromEntries(
  FUEL_META_LIST.map((item) => [item.key, item])
)

export function getFuelMeta(key: string): FuelMeta {
  return (
    FUEL_META_MAP[key] ?? {
      key,
      color: '#A39E93',
      isClean: false,
    }
  )
}
