import { ArrowDown, ArrowLeft, ArrowUp, Eye, Lock, Plus, SearchX, Trash2, X } from 'lucide-react'
import { useId, useReducer, useState, type ComponentProps, type KeyboardEvent } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router'

import { ApiError, type FieldError } from '@/api/ApiError'
import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { NativeSelect } from '@/components/NativeSelect'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { cn } from '@/lib/utils'

import { DynamicField } from '../items/DynamicField'
import { FormField } from '../items/FormField'
import { FIELD_TYPES, useTypes, type KnowledgeType } from '../types/api'
import { useCreateType, useDepartments, useUpdateType, type TypeInput } from './api'
import { isMissingEndpoint, requestIdOf } from './missingEndpoint'
import { editorReducer, toEditorState, type Action, type EditorField } from './typeEditorState'
import {
  draftFromType,
  FIELD_TYPE_LABELS,
  toTypeInput,
  typeErrors,
  type TypeDraft,
} from './typeRules'

/** /admin/departments/:departmentId/types/new */
export function NewTypePage() {
  const { departmentId = '' } = useParams()
  const departments = useDepartments()
  const create = useCreateType(departmentId)
  const name = departments.data?.find((department) => department.id === departmentId)?.name

  return (
    <TypeEditor
      heading="New knowledge type"
      subheading={name ? `For ${name}` : undefined}
      initial={{ name: '', reviewCycleDays: '365', fields: [] }}
      onSave={(input) => create.mutateAsync(input)}
    />
  )
}

/** /admin/types/:typeId */
export function EditTypePage() {
  const { typeId = '' } = useParams()
  const types = useTypes()
  const update = useUpdateType(typeId)

  if (types.isPending) return <TableSkeleton label="Loading type" />
  if (types.isError)
    return <ErrorMessage error={types.error} onRetry={() => void types.refetch()} />
  const type = types.data.find((candidate) => candidate.id === typeId)
  if (!type) {
    return (
      <EmptyState icon={SearchX} title="Type not found">
        It may have been removed. <Link to="/admin/departments">Back to departments</Link>
      </EmptyState>
    )
  }
  return (
    <TypeEditor
      key={type.id}
      heading={`Edit “${type.name}”`}
      subheading="Renaming a field is safe; its stored key stays, so existing items keep their values."
      initial={draftFromType(type)}
      onSave={(input) => update.mutateAsync(input)}
    />
  )
}

interface TypeEditorProps {
  readonly heading: string
  readonly subheading: string | undefined
  readonly initial: TypeDraft
  readonly onSave: (input: TypeInput) => Promise<KnowledgeType>
}

function TypeEditor({ heading, subheading, initial, onSave }: TypeEditorProps) {
  const navigate = useNavigate()
  const [state, dispatch] = useReducer(editorReducer, initial, toEditorState)
  const [submitted, setSubmitted] = useState(false)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<unknown>(null)
  const [serverErrors, setServerErrors] = useState<readonly FieldError[]>([])

  const draft: TypeDraft = state
  const clientErrors = submitted ? typeErrors(draft) : []
  const errorAt = (path: string) =>
    (
      clientErrors.find((error) => error.field === path) ??
      serverErrors.find((error) => error.field === path)
    )?.reason

  const save = async () => {
    setSubmitted(true)
    setServerErrors([])
    setSaveError(null)
    if (typeErrors(draft).length > 0) return
    setSaving(true)
    try {
      await onSave(toTypeInput(draft))
      await navigate('/admin/departments')
    } catch (error) {
      setSaveError(error)
      if (error instanceof ApiError && error.status === 422) setServerErrors(error.details)
    } finally {
      setSaving(false)
    }
  }

  const problems = clientErrors.length
  return (
    <form
      noValidate
      onSubmit={(event) => {
        event.preventDefault()
        void save()
      }}
      className="space-y-6"
    >
      <div className="space-y-2">
        <Link
          to="/admin/departments"
          className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Departments & types
        </Link>
        <h1 className="font-display text-3xl font-semibold tracking-tight">{heading}</h1>
        {subheading && <p className="text-muted-foreground">{subheading}</p>}
      </div>

      {saveError !== null &&
        (isMissingEndpoint(saveError) ? (
          <p
            role="alert"
            className="rounded-xl border border-dashed p-4 text-sm text-muted-foreground"
          >
            Saving knowledge types is not available on this server yet, so nothing was saved.
            {requestIdOf(saveError) && ` Reference ${requestIdOf(saveError) ?? ''}.`}
          </p>
        ) : (
          <ErrorMessage error={saveError} />
        ))}
      {problems > 0 && (
        <p role="alert" className="text-sm text-destructive">
          {problems === 1 ? '1 problem needs fixing' : `${problems} problems need fixing`} before
          saving.
        </p>
      )}

      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_22rem]">
        <div className="min-w-0 space-y-6">
          <section className="grid gap-4 rounded-2xl border bg-card p-6 shadow-soft sm:grid-cols-[1fr_12rem]">
            <FormField id="type-name" label="Name" required error={errorAt('name')}>
              <Input
                id="type-name"
                value={state.name}
                placeholder="e.g. Disaster recovery"
                aria-invalid={errorAt('name') ? true : undefined}
                aria-describedby={errorAt('name') ? 'type-name-error' : undefined}
                onChange={(event) => {
                  dispatch({ type: 'name', value: event.target.value })
                }}
              />
            </FormField>
            <FormField
              id="type-cycle"
              label="Review every (days)"
              required
              error={errorAt('reviewCycleDays')}
            >
              <Input
                id="type-cycle"
                inputMode="numeric"
                value={state.reviewCycleDays}
                aria-invalid={errorAt('reviewCycleDays') ? true : undefined}
                aria-describedby={errorAt('reviewCycleDays') ? 'type-cycle-error' : undefined}
                onChange={(event) => {
                  dispatch({ type: 'cycle', value: event.target.value })
                }}
              />
            </FormField>
          </section>

          <section aria-labelledby="fields-heading" className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 id="fields-heading" className="font-semibold">
                Fields
              </h2>
              <span className="text-sm text-muted-foreground">
                {state.fields.length === 1 ? '1 field' : `${state.fields.length} fields`}
              </span>
            </div>
            <ol className="space-y-3">
              {state.fields.map((field, index) => (
                <FieldRow
                  key={field.uid}
                  field={field}
                  index={index}
                  count={state.fields.length}
                  dispatch={dispatch}
                  errorAt={(part) => errorAt(`fields[${index}].${part}`)}
                />
              ))}
            </ol>
            <button
              type="button"
              onClick={() => {
                dispatch({ type: 'add' })
              }}
              className="flex w-full items-center justify-center gap-2 rounded-2xl border-2 border-dashed px-4 py-4 text-sm font-medium text-muted-foreground transition hover:border-primary/50 hover:text-primary"
            >
              <Plus aria-hidden="true" className="size-4" />
              Add field
            </button>
          </section>
        </div>

        <TypePreview name={state.name} fields={state.fields} />
      </div>

      <div className="sticky bottom-4 z-10 flex items-center gap-3 rounded-2xl border bg-card/90 p-3 shadow-lift backdrop-blur">
        <p className="mr-auto hidden px-2 text-sm text-muted-foreground sm:block">
          Authors see the new fields on their next edit.
        </p>
        <Button asChild variant="ghost">
          <Link to="/admin/departments">Cancel</Link>
        </Button>
        <Button type="submit" disabled={saving}>
          {saving ? 'Saving…' : 'Save type'}
        </Button>
      </div>
    </form>
  )
}

interface FieldRowProps {
  readonly field: EditorField
  readonly index: number
  readonly count: number
  readonly dispatch: (action: Action) => void
  readonly errorAt: (part: 'label' | 'key' | 'choices') => string | undefined
}

function FieldRow({ field, index, count, dispatch, errorAt }: FieldRowProps) {
  const id = useId()
  const name = field.label.trim() || `field ${index + 1}`
  const a11y = (part: 'label' | 'key' | 'choices') => ({
    'aria-invalid': errorAt(part) ? true : undefined,
    'aria-describedby': errorAt(part) ? `${id}-${part}-error` : undefined,
  })

  return (
    <li className="space-y-4 rounded-2xl border bg-card p-5 shadow-soft">
      <div className="flex items-center gap-2">
        <span className="grid size-7 place-items-center rounded-lg bg-secondary font-mono text-xs font-semibold text-secondary-foreground">
          {index + 1}
        </span>
        <span className="mr-auto truncate text-sm font-medium">{field.label || 'New field'}</span>
        <IconButton
          label={`Move ${name} up`}
          disabled={index === 0}
          onClick={() => {
            dispatch({ type: 'move', index, by: -1 })
          }}
        >
          <ArrowUp aria-hidden="true" className="size-4" />
        </IconButton>
        <IconButton
          label={`Move ${name} down`}
          disabled={index === count - 1}
          onClick={() => {
            dispatch({ type: 'move', index, by: 1 })
          }}
        >
          <ArrowDown aria-hidden="true" className="size-4" />
        </IconButton>
        <IconButton
          label={`Remove ${name}`}
          onClick={() => {
            dispatch({ type: 'remove', index })
          }}
          className="hover:bg-destructive/10 hover:text-destructive"
        >
          <Trash2 aria-hidden="true" className="size-4" />
        </IconButton>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <FormField id={`${id}-label`} label="Label" required error={errorAt('label')}>
          <Input
            id={`${id}-label`}
            value={field.label}
            placeholder="e.g. Recovery time (hours)"
            {...a11y('label')}
            onChange={(event) => {
              dispatch({ type: 'label', index, value: event.target.value })
            }}
          />
        </FormField>
        <FormField
          id={`${id}-key`}
          label="Stored key"
          error={errorAt('key')}
          hint={
            field.locked
              ? 'Fixed: items may already use it'
              : field.autoKey
                ? 'Follows the label; edit to choose your own'
                : 'snake_case, never shown to readers'
          }
        >
          <div className="relative">
            <Input
              id={`${id}-key`}
              value={field.key}
              readOnly={field.locked}
              className={cn('font-mono text-sm', field.locked && 'bg-muted pr-8')}
              {...a11y('key')}
              onChange={(event) => {
                dispatch({ type: 'key', index, value: event.target.value })
              }}
            />
            {field.locked && (
              <Lock
                aria-hidden="true"
                className="absolute top-1/2 right-3 size-3.5 -translate-y-1/2 text-muted-foreground"
              />
            )}
          </div>
        </FormField>
        <FormField id={`${id}-type`} label="Kind">
          <NativeSelect
            id={`${id}-type`}
            value={field.type}
            onChange={(event) => {
              const value = FIELD_TYPES.find((type) => type === event.target.value)
              if (value) dispatch({ type: 'kind', index, value })
            }}
          >
            {FIELD_TYPES.map((type) => (
              <option key={type} value={type}>
                {FIELD_TYPE_LABELS[type]}
              </option>
            ))}
          </NativeSelect>
        </FormField>
        <label className="flex items-center gap-3 self-end rounded-xl border px-4 py-2.5 text-sm">
          <input
            type="checkbox"
            checked={field.required}
            onChange={(event) => {
              dispatch({ type: 'required', index, value: event.target.checked })
            }}
            className="size-4 accent-primary"
          />
          Required
        </label>
      </div>

      {field.type === 'CHOICE' && (
        <ChoicesInput
          id={`${id}-choices`}
          fieldName={name}
          choices={field.choices}
          error={errorAt('choices')}
          onChange={(value) => {
            dispatch({ type: 'choices', index, value })
          }}
        />
      )}
    </li>
  )
}

function ChoicesInput({
  id,
  fieldName,
  choices,
  error,
  onChange,
}: {
  readonly id: string
  readonly fieldName: string
  readonly choices: readonly string[]
  readonly error: string | undefined
  readonly onChange: (choices: readonly string[]) => void
}) {
  const [text, setText] = useState('')
  const add = () => {
    if (!text.trim()) return
    onChange([...choices, text.trim()])
    setText('')
  }
  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Enter') {
      event.preventDefault()
      add()
    }
  }

  return (
    <FormField id={id} label="Choices" required error={error} hint="Press Enter to add each choice">
      <div className="space-y-2">
        {choices.length > 0 && (
          <ul aria-label={`Choices of ${fieldName}`} className="flex flex-wrap gap-1.5">
            {choices.map((choice, index) => (
              <li
                key={`${choice}-${String(index)}`}
                className="flex items-center gap-1 rounded-full bg-secondary py-0.5 pr-1 pl-3 text-sm text-secondary-foreground"
              >
                {choice}
                <button
                  type="button"
                  aria-label={`Remove choice ${choice}`}
                  onClick={() => {
                    onChange(choices.filter((_, i) => i !== index))
                  }}
                  className="grid size-5 place-items-center rounded-full hover:bg-background/60"
                >
                  <X aria-hidden="true" className="size-3" />
                </button>
              </li>
            ))}
          </ul>
        )}
        <div className="flex gap-2">
          <Input
            id={id}
            value={text}
            placeholder="e.g. High"
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? `${id}-error` : undefined}
            onChange={(event) => {
              setText(event.target.value)
            }}
            onKeyDown={onKeyDown}
          />
          <Button type="button" variant="outline" onClick={add}>
            Add
          </Button>
        </div>
      </div>
    </FormField>
  )
}

function IconButton({
  label,
  className,
  ...props
}: ComponentProps<'button'> & { readonly label: string }) {
  return (
    <button
      type="button"
      aria-label={label}
      title={label}
      className={cn(
        'grid size-8 place-items-center rounded-lg text-muted-foreground transition hover:bg-muted hover:text-foreground disabled:pointer-events-none disabled:opacity-30',
        className,
      )}
      {...props}
    />
  )
}

/** The form authors will see, drawn with the item editor's own field components. */
function TypePreview({
  name,
  fields,
}: {
  readonly name: string
  readonly fields: readonly EditorField[]
}) {
  const form = useForm()
  const shown = fields.filter((field) => field.label.trim() !== '')

  return (
    <aside
      aria-labelledby="preview-heading"
      className="space-y-4 rounded-2xl border bg-muted/40 p-5 lg:sticky lg:top-6"
    >
      <h2
        id="preview-heading"
        className="flex items-center gap-2 text-xs font-medium tracking-wider text-muted-foreground uppercase"
      >
        <Eye aria-hidden="true" className="size-4" />
        Preview: what authors see
      </h2>
      <div className="space-y-4 rounded-xl border bg-card p-4" inert>
        <p className="font-semibold">{name.trim() || 'Untitled type'} fields</p>
        {shown.length === 0 ? (
          <p className="text-sm text-muted-foreground">Add a field to see it here.</p>
        ) : (
          shown.map((field) => (
            <DynamicField
              key={field.uid}
              field={{
                key: `preview-${field.uid}`,
                label: field.label.trim(),
                type: field.type,
                required: field.required,
                choices: [...field.choices],
              }}
              registration={form.register(field.uid)}
              error={undefined}
            />
          ))
        )}
      </div>
    </aside>
  )
}
