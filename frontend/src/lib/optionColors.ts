export type OptionColor = 'green' | 'red' | 'blue' | 'violet' | 'amber' | 'cyan' | 'pink' | 'teal';

export interface ColorDef {
  name: OptionColor;
  label: string;
  swatch: string;
  tile: string;
  lightTile: string;
  bar: string;
  text: string;
}

export const COLOR_DEFS: Record<OptionColor, ColorDef> = {
  green:  { name: 'green',  label: 'Verde',   swatch: 'bg-green-500',  tile: 'bg-green-900/50 border border-green-600',   lightTile: 'bg-green-100 border-2 border-green-400',  bar: 'bg-green-500',  text: 'text-green-400'  },
  red:    { name: 'red',    label: 'Rojo',    swatch: 'bg-red-500',    tile: 'bg-red-900/50 border border-red-600',       lightTile: 'bg-red-100 border-2 border-red-400',      bar: 'bg-red-400',    text: 'text-red-400'    },
  blue:   { name: 'blue',   label: 'Azul',    swatch: 'bg-blue-500',   tile: 'bg-blue-900/50 border border-blue-600',     lightTile: 'bg-blue-100 border-2 border-blue-400',    bar: 'bg-blue-500',   text: 'text-blue-400'   },
  violet: { name: 'violet', label: 'Violeta', swatch: 'bg-violet-500', tile: 'bg-violet-900/50 border border-violet-600', lightTile: 'bg-violet-100 border-2 border-violet-400',bar: 'bg-violet-500', text: 'text-violet-400' },
  amber:  { name: 'amber',  label: 'Ámbar',   swatch: 'bg-amber-500',  tile: 'bg-amber-900/50 border border-amber-600',   lightTile: 'bg-amber-100 border-2 border-amber-400',  bar: 'bg-amber-500',  text: 'text-amber-400'  },
  cyan:   { name: 'cyan',   label: 'Cian',    swatch: 'bg-cyan-500',   tile: 'bg-cyan-900/50 border border-cyan-600',     lightTile: 'bg-cyan-100 border-2 border-cyan-400',    bar: 'bg-cyan-500',   text: 'text-cyan-400'   },
  pink:   { name: 'pink',   label: 'Rosa',    swatch: 'bg-pink-500',   tile: 'bg-pink-900/50 border border-pink-600',     lightTile: 'bg-pink-100 border-2 border-pink-400',    bar: 'bg-pink-500',   text: 'text-pink-400'   },
  teal:   { name: 'teal',   label: 'Teal',    swatch: 'bg-teal-500',   tile: 'bg-teal-900/50 border border-teal-600',     lightTile: 'bg-teal-100 border-2 border-teal-400',    bar: 'bg-teal-500',   text: 'text-teal-400'   },
};

const RESOLUTION_DEFAULTS: OptionColor[] = ['green', 'red', 'blue', 'violet', 'amber', 'cyan', 'pink', 'teal'];
const POSITION_DEFAULTS: OptionColor[] = ['blue', 'violet', 'amber', 'cyan', 'pink', 'teal'];

export const RESOLUTION_COLORS: OptionColor[] = ['green', 'red', 'blue', 'violet', 'amber', 'cyan', 'pink', 'teal'];
export const POSITION_COLORS: OptionColor[] = ['blue', 'violet', 'amber', 'cyan', 'pink', 'teal'];

export function getDefaultColor(type: 'RESOLUTION' | 'POSITION', index: number): OptionColor {
  if (type === 'RESOLUTION') return RESOLUTION_DEFAULTS[index % RESOLUTION_DEFAULTS.length];
  return POSITION_DEFAULTS[index % POSITION_DEFAULTS.length];
}

export function getColor(colorName: string | null | undefined): ColorDef {
  return COLOR_DEFS[(colorName as OptionColor) ?? 'blue'] ?? COLOR_DEFS.blue;
}

// Legacy helpers (kept for backward compatibility, derive from index)
export function getOptionTileColor(type: 'RESOLUTION' | 'POSITION', index: number): string {
  return getColor(getDefaultColor(type, index)).tile;
}
export function getOptionBarColor(type: 'RESOLUTION' | 'POSITION', index: number): string {
  return getColor(getDefaultColor(type, index)).bar;
}
export function getOptionTextColor(type: 'RESOLUTION' | 'POSITION', index: number): string {
  return getColor(getDefaultColor(type, index)).text;
}
