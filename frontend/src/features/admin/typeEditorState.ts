import type { FieldType } from '../types/api'
import { keyFromLabel, type FieldDraft, type TypeDraft } from './typeRules'

/** A field in the editor: the draft plus a stable id and whether its key follows the label. */
export interface EditorField extends FieldDraft {
  readonly uid: string
  readonly autoKey: boolean
}

export interface EditorState {
  readonly name: string
  readonly reviewCycleDays: string
  readonly fields: readonly EditorField[]
  readonly nextUid: number
}

export type Action =
  | { type: 'name'; value: string }
  | { type: 'cycle'; value: string }
  | { type: 'add' }
  | { type: 'remove'; index: number }
  | { type: 'move'; index: number; by: -1 | 1 }
  | { type: 'label'; index: number; value: string }
  | { type: 'key'; index: number; value: string }
  | { type: 'kind'; index: number; value: FieldType }
  | { type: 'required'; index: number; value: boolean }
  | { type: 'choices'; index: number; value: readonly string[] }

function update(fields: readonly EditorField[], index: number, patch: Partial<EditorField>) {
  return fields.map((field, i) => (i === index ? { ...field, ...patch } : field))
}

export function editorReducer(state: EditorState, action: Action): EditorState {
  switch (action.type) {
    case 'name':
      return { ...state, name: action.value }
    case 'cycle':
      return { ...state, reviewCycleDays: action.value }
    case 'add':
      return {
        ...state,
        nextUid: state.nextUid + 1,
        fields: [
          ...state.fields,
          {
            uid: `f${state.nextUid}`,
            key: '',
            label: '',
            type: 'TEXT',
            required: false,
            choices: [],
            locked: false,
            autoKey: true,
          },
        ],
      }
    case 'remove':
      return { ...state, fields: state.fields.filter((_, i) => i !== action.index) }
    case 'move': {
      const target = action.index + action.by
      if (target < 0 || target >= state.fields.length) return state
      const fields = [...state.fields]
      const [moved] = fields.splice(action.index, 1)
      if (moved) fields.splice(target, 0, moved)
      return { ...state, fields }
    }
    case 'label': {
      const field = state.fields[action.index]
      if (!field) return state
      const follow = field.autoKey && !field.locked
      return {
        ...state,
        fields: update(state.fields, action.index, {
          label: action.value,
          ...(follow ? { key: keyFromLabel(action.value) } : {}),
        }),
      }
    }
    case 'key':
      return {
        ...state,
        fields: update(state.fields, action.index, { key: action.value, autoKey: false }),
      }
    case 'kind':
      return {
        ...state,
        fields: update(state.fields, action.index, {
          type: action.value,
          // Choices belong to choice fields only (FieldDefinition rule).
          ...(action.value === 'CHOICE' ? {} : { choices: [] }),
        }),
      }
    case 'required':
      return { ...state, fields: update(state.fields, action.index, { required: action.value }) }
    case 'choices':
      return { ...state, fields: update(state.fields, action.index, { choices: action.value }) }
  }
}

export function toEditorState(draft: TypeDraft): EditorState {
  return {
    name: draft.name,
    reviewCycleDays: draft.reviewCycleDays,
    fields: draft.fields.map((field, index) => ({ ...field, uid: `f${index}`, autoKey: false })),
    nextUid: draft.fields.length,
  }
}
