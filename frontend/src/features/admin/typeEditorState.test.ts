import { describe, expect, it } from 'vitest'

import { editorReducer, toEditorState, type Action } from './typeEditorState'

const start = () =>
  toEditorState({
    name: 'Policy',
    reviewCycleDays: '365',
    fields: [
      {
        key: 'audience',
        label: 'Audience',
        type: 'CHOICE',
        required: true,
        choices: ['All'],
        locked: true,
      },
    ],
  })
const run = (...actions: Action[]) => actions.reduce(editorReducer, start())

describe('editorReducer', () => {
  it('derives the key of a new field from its label until the key is edited', () => {
    let state = run({ type: 'add' }, { type: 'label', index: 1, value: 'Effective date' })
    expect(state.fields[1]?.key).toBe('effective_date')

    state = editorReducer(state, { type: 'key', index: 1, value: 'starts_on' })
    state = editorReducer(state, { type: 'label', index: 1, value: 'Start date' })
    expect(state.fields[1]).toMatchObject({ key: 'starts_on', label: 'Start date', autoKey: false })
  })

  it('never changes the key of a stored field when its label is renamed', () => {
    const state = run({ type: 'label', index: 0, value: 'Who it is for' })
    expect(state.fields[0]).toMatchObject({ key: 'audience', label: 'Who it is for' })
  })

  it('moves fields up and down, and ignores moves past the ends', () => {
    const state = run({ type: 'add' }, { type: 'label', index: 1, value: 'Owner' })
    const moved = editorReducer(state, { type: 'move', index: 1, by: -1 })
    expect(moved.fields.map((f) => f.label)).toEqual(['Owner', 'Audience'])
    expect(editorReducer(moved, { type: 'move', index: 0, by: -1 })).toBe(moved)
    expect(editorReducer(moved, { type: 'move', index: 1, by: 1 })).toBe(moved)
  })

  it('removes a field and gives new fields fresh ids', () => {
    const state = run({ type: 'add' }, { type: 'remove', index: 0 }, { type: 'add' })
    expect(state.fields).toHaveLength(2)
    expect(new Set(state.fields.map((f) => f.uid)).size).toBe(2)
  })

  it('drops choices when a field stops being a choice field', () => {
    const state = run({ type: 'kind', index: 0, value: 'TEXT' })
    expect(state.fields[0]).toMatchObject({ type: 'TEXT', choices: [] })
    expect(run({ type: 'kind', index: 0, value: 'CHOICE' }).fields[0]?.choices).toEqual(['All'])
  })

  it('updates name, cycle, required and choices', () => {
    const state = run(
      { type: 'name', value: 'Guide' },
      { type: 'cycle', value: '90' },
      { type: 'required', index: 0, value: false },
      { type: 'choices', index: 0, value: ['All', 'Managers'] },
    )
    expect(state).toMatchObject({ name: 'Guide', reviewCycleDays: '90' })
    expect(state.fields[0]).toMatchObject({ required: false, choices: ['All', 'Managers'] })
  })
})
