import { zodResolver } from '@hookform/resolvers/zod'
import { Info } from 'lucide-react'
import { useState } from 'react'
import { useForm, useWatch, type Resolver } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router'

import { ApiError, type FieldError } from '@/api/ApiError'
import { ErrorMessage } from '@/components/ErrorMessage'
import { NativeSelect } from '@/components/NativeSelect'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { CLASSIFICATIONS, VISIBILITIES, VISIBILITY_LABELS } from '@/lib/access'

import { useTypes, type KnowledgeType } from '../types/api'
import { useCreateItem, useItem, useUpdateItem, type ItemDetail } from './api'
import { DynamicField } from './DynamicField'
import { FormField } from './FormField'
import {
  emptyFields,
  formPathOf,
  itemFormSchema,
  newItemValues,
  toItemInput,
  valuesFromItem,
  type ItemFormValues,
} from './itemForm'

/** /items/new */
export function NewItemPage() {
  const types = useTypes()
  const create = useCreateItem()
  const navigate = useNavigate()

  if (types.isPending) return <TableSkeleton label="Loading types" />
  if (types.isError)
    return <ErrorMessage error={types.error} onRetry={() => void types.refetch()} />

  return (
    <ItemForm
      heading="New knowledge item"
      types={types.data}
      initial={newItemValues()}
      saving={create.isPending}
      onSave={async (values) => {
        const item = await create.mutateAsync({ typeId: values.typeId, ...toItemInput(values) })
        await navigate(`/items/${item.id}`)
      }}
    />
  )
}

/** /items/:id/edit */
export function EditItemPage() {
  const { id = '' } = useParams()
  const item = useItem(id)
  const types = useTypes()

  if (item.isPending || types.isPending) return <TableSkeleton label="Loading item" />
  if (item.isError) return <ErrorMessage error={item.error} onRetry={() => void item.refetch()} />
  if (types.isError)
    return <ErrorMessage error={types.error} onRetry={() => void types.refetch()} />

  return <EditForm item={item.data} types={types.data} />
}

function EditForm({ item, types }: { readonly item: ItemDetail; readonly types: KnowledgeType[] }) {
  const update = useUpdateItem(item.id)
  const navigate = useNavigate()
  const type = types.find((candidate) => candidate.id === item.typeId)
  const startsNewVersion = item.status === 'PUBLISHED'

  return (
    <ItemForm
      heading={startsNewVersion ? `Edit “${item.title}” (new version)` : `Edit “${item.title}”`}
      notice={
        startsNewVersion
          ? `Saving creates draft version ${(item.published?.number ?? 0) + 1}. Version ${item.published?.number ?? 1} stays live until the new one is approved.`
          : undefined
      }
      types={types}
      typeLocked
      initial={valuesFromItem(item, type)}
      saving={update.isPending}
      onSave={async (values) => {
        await update.mutateAsync({ ...toItemInput(values), revision: item.revision })
        await navigate(`/items/${item.id}`)
      }}
    />
  )
}

interface ItemFormProps {
  readonly heading: string
  readonly notice?: string | undefined
  readonly types: readonly KnowledgeType[]
  readonly typeLocked?: boolean
  readonly initial: ItemFormValues
  readonly saving: boolean
  readonly onSave: (values: ItemFormValues) => Promise<void>
}

function ItemForm({
  heading,
  notice,
  types,
  typeLocked = false,
  initial,
  saving,
  onSave,
}: ItemFormProps) {
  const typeById = (id: string) => types.find((type) => type.id === id)
  // The rules depend on the chosen type, so the schema is built for each validation.
  const resolver: Resolver<ItemFormValues> = (values, context, options) =>
    zodResolver(itemFormSchema(typeById(values.typeId)))(values, context, options)

  const form = useForm<ItemFormValues>({ defaultValues: initial, resolver })
  const { register, formState, setError, setValue, control } = form
  const [saveError, setSaveError] = useState<unknown>(null)
  const [unplacedErrors, setUnplacedErrors] = useState<FieldError[]>([])

  const type = typeById(useWatch({ control, name: 'typeId' }))
  const visibility = useWatch({ control, name: 'visibility' })
  const errors = formState.errors

  const describedBy = (id: string, hasError: boolean) => ({
    id,
    'aria-invalid': hasError || undefined,
    'aria-describedby': hasError ? `${id}-error` : undefined,
  })

  const submit = form.handleSubmit(async (values) => {
    setSaveError(null)
    setUnplacedErrors([])
    try {
      await onSave(values)
    } catch (error) {
      setSaveError(error)
      if (error instanceof ApiError && error.status === 422) {
        // The server is the final judge: put each of its field errors next to its field.
        const unplaced: FieldError[] = []
        for (const detail of error.details) {
          const path = formPathOf(detail, type)
          if (path) setError(path, { type: 'server', message: detail.reason })
          else unplaced.push(detail)
        }
        setUnplacedErrors(unplaced)
      }
    }
  })

  return (
    <form noValidate onSubmit={(event) => void submit(event)} className="max-w-3xl space-y-6">
      <div className="space-y-3">
        <p className="text-xs font-medium tracking-wider text-brand uppercase">Knowledge</p>
        <h1 className="font-display text-3xl font-semibold tracking-tight">{heading}</h1>
        {notice && (
          <p className="flex gap-2 rounded-xl border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-900 dark:border-sky-400/30 dark:bg-sky-400/10 dark:text-sky-200">
            <Info aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
            {notice}
          </p>
        )}
      </div>

      {saveError !== null && <ErrorMessage error={saveError} />}
      {unplacedErrors.length > 0 && (
        <ul className="list-disc pl-6 text-sm text-destructive">
          {unplacedErrors.map((detail) => (
            <li key={detail.field}>
              {detail.field} {detail.reason}
            </li>
          ))}
        </ul>
      )}

      <section
        aria-labelledby="basics-heading"
        className="space-y-4 rounded-2xl border bg-card p-6 shadow-soft"
      >
        <h2 id="basics-heading" className="font-semibold">
          Basics
        </h2>
        <FormField id="item-type" label="Type" required error={errors.typeId?.message}>
          <NativeSelect
            {...describedBy('item-type', Boolean(errors.typeId))}
            disabled={typeLocked}
            {...register('typeId', {
              onChange: (event: { target: { value: string } }) => {
                setValue('fields', emptyFields(typeById(event.target.value)))
              },
            })}
          >
            <option value="">Choose a type…</option>
            {types.map((candidate) => (
              <option key={candidate.id} value={candidate.id}>
                {candidate.name}
              </option>
            ))}
          </NativeSelect>
        </FormField>

        <FormField id="item-title" label="Title" required error={errors.title?.message}>
          <Input {...describedBy('item-title', Boolean(errors.title))} {...register('title')} />
        </FormField>
      </section>

      {type && type.fields.length > 0 && (
        <div className="rounded-2xl border bg-card p-6 shadow-soft">
          <fieldset className="space-y-4">
            <legend className="mb-4 font-semibold">{type.name} fields</legend>
            {type.fields.map((field) => (
              <DynamicField
                key={`${type.id}-${field.key}`}
                field={field}
                registration={register(`fields.${field.key}`)}
                error={errors.fields?.[field.key]?.message}
              />
            ))}
          </fieldset>
        </div>
      )}

      <div className="rounded-2xl border bg-card p-6 shadow-soft">
        <FormField
          id="item-content"
          label="Content"
          hint="The body text readers see and the assistant can quote."
        >
          <Textarea id="item-content" rows={8} {...register('content')} />
        </FormField>
      </div>

      <div className="rounded-2xl border bg-card p-6 shadow-soft">
        <fieldset className="grid gap-4 sm:grid-cols-2">
          <legend className="mb-4 font-semibold">Who may see it</legend>
          <FormField id="item-visibility" label="Visibility">
            <NativeSelect id="item-visibility" {...register('visibility')}>
              {VISIBILITIES.map((value) => (
                <option key={value} value={value}>
                  {VISIBILITY_LABELS[value]}
                </option>
              ))}
            </NativeSelect>
          </FormField>
          <FormField id="item-classification" label="Classification">
            <NativeSelect id="item-classification" {...register('classification')}>
              {CLASSIFICATIONS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </NativeSelect>
          </FormField>
          {visibility === 'GROUPS' && (
            <div className="sm:col-span-2">
              <FormField
                id="item-groups"
                label="Allowed groups"
                required
                hint="Directory group names, separated by commas"
                error={errors.allowedGroups?.message}
              >
                <Input
                  {...describedBy('item-groups', Boolean(errors.allowedGroups))}
                  {...register('allowedGroups')}
                />
              </FormField>
            </div>
          )}
        </fieldset>
      </div>

      <div className="sticky bottom-4 z-10 flex items-center gap-3 rounded-2xl border bg-card/90 p-3 shadow-lift backdrop-blur">
        <p className="mr-auto hidden px-2 text-sm text-muted-foreground sm:block">
          Saved as a draft; publishing needs a review.
        </p>
        <Button asChild variant="ghost">
          <Link to="/items">Cancel</Link>
        </Button>
        <Button type="submit" disabled={saving || formState.isSubmitting}>
          {saving ? 'Saving…' : 'Save draft'}
        </Button>
      </div>
    </form>
  )
}
