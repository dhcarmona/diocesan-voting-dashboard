import { describe, it, expect } from 'vitest'
import {
  getColor,
  getDefaultColor,
  RESOLUTION_COLORS,
  POSITION_COLORS,
  COLOR_DEFS,
} from '../optionColors'

describe('getColor', () => {
  it('returns correct definition for each known color name', () => {
    const colors = ['green', 'red', 'blue', 'violet', 'amber', 'cyan', 'pink', 'teal'] as const
    for (const name of colors) {
      const def = getColor(name)
      expect(def.name).toBe(name)
      expect(def.swatch).toBeTruthy()
      expect(def.tile).toBeTruthy()
      expect(def.lightTile).toBeTruthy()
      expect(def.bar).toBeTruthy()
      expect(def.text).toBeTruthy()
      expect(def.label).toBeTruthy()
    }
    expect(getColor('green').swatch).toContain('green')
    expect(getColor('red').bar).toContain('red')
  })

  it('falls back to blue for unknown, null, or undefined', () => {
    expect(getColor(null).name).toBe('blue')
    expect(getColor(undefined).name).toBe('blue')
    expect(getColor('unknown').name).toBe('blue')
  })
})

describe('getDefaultColor', () => {
  it('returns green for RESOLUTION index 0 and red for index 1', () => {
    expect(getDefaultColor('RESOLUTION', 0)).toBe('green')
    expect(getDefaultColor('RESOLUTION', 1)).toBe('red')
  })

  it('does not return green or red for RESOLUTION indices beyond 1', () => {
    expect(getDefaultColor('RESOLUTION', 2)).not.toBe('green')
    expect(getDefaultColor('RESOLUTION', 2)).not.toBe('red')
    expect(getDefaultColor('RESOLUTION', 3)).not.toBe('green')
    expect(getDefaultColor('RESOLUTION', 3)).not.toBe('red')
  })

  it('never returns green or red for POSITION type at any index', () => {
    for (let i = 0; i < 8; i++) {
      const color = getDefaultColor('POSITION', i)
      expect(color).not.toBe('green')
      expect(color).not.toBe('red')
    }
  })

  it('returns blue for POSITION index 0', () => {
    expect(getDefaultColor('POSITION', 0)).toBe('blue')
  })
})

describe('RESOLUTION_COLORS', () => {
  it('includes green and red', () => {
    expect(RESOLUTION_COLORS).toContain('green')
    expect(RESOLUTION_COLORS).toContain('red')
  })
})

describe('POSITION_COLORS', () => {
  it('never contains green or red', () => {
    expect(POSITION_COLORS).not.toContain('green')
    expect(POSITION_COLORS).not.toContain('red')
  })
})

describe('COLOR_DEFS', () => {
  it('each color has a non-empty lightTile containing border', () => {
    for (const def of Object.values(COLOR_DEFS)) {
      expect(def.lightTile).toBeTruthy()
      expect(def.lightTile).toContain('border')
    }
  })

  it('lightTile is distinct from tile (light vs dark shades)', () => {
    const green = getColor('green')
    expect(green.lightTile).not.toBe(green.tile)
    expect(green.lightTile).toContain('bg-green-100')
    expect(green.tile).toContain('bg-green-900')
  })
})
