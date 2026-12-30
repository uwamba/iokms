import { describe, expect, it } from 'vitest'

import { formatDateTime, greetingFor, initialsOf } from './format'

describe('initialsOf', () => {
  it.each([
    ['Alice Uwase', 'AU'],
    ['Jean Bosco Habimana', 'JH'],
    ['carine', 'CA'],
    ['  ', '?'],
  ])('%j → %s', (name, initials) => {
    expect(initialsOf(name)).toBe(initials)
  })
})

describe('greetingFor', () => {
  it.each([
    [0, 'Good morning'],
    [11, 'Good morning'],
    [12, 'Good afternoon'],
    [17, 'Good afternoon'],
    [18, 'Good evening'],
    [23, 'Good evening'],
  ])('%i h → %s', (hour, greeting) => {
    expect(greetingFor(hour)).toBe(greeting)
  })
})

describe('formatDateTime', () => {
  it('keeps text that is not a date', () => {
    expect(formatDateTime('soon')).toBe('soon')
  })
})
