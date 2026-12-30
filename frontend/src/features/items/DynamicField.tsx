import type { UseFormRegisterReturn } from 'react-hook-form'

import { NativeSelect } from '@/components/NativeSelect'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'

import type { FieldDefinition } from '../types/api'
import { FormField } from './FormField'

const HINTS: Partial<Record<FieldDefinition['type'], string>> = {
  NUMBER: 'A number, e.g. 4 or 2.5',
  LINK: 'An http or https address',
  PERSON: 'User id, e.g. jdoe',
  FILE: 'Stored file id (file upload arrives in a later step)',
}

interface DynamicFieldProps {
  readonly field: FieldDefinition
  readonly registration: UseFormRegisterReturn
  readonly error: string | undefined
}

/** One department-defined field, drawn from its type (spec D2 §3). */
export function DynamicField({ field, registration, error }: DynamicFieldProps) {
  const id = `field-${field.key}`
  const a11y = {
    id,
    'aria-invalid': error ? true : undefined,
    'aria-describedby': error ? `${id}-error` : undefined,
    'aria-required': field.required || undefined,
  }

  return (
    <FormField
      id={id}
      label={field.label}
      required={field.required}
      error={error}
      {...(HINTS[field.type] ? { hint: HINTS[field.type] } : {})}
    >
      {renderControl(field, registration, a11y)}
    </FormField>
  )
}

function renderControl(
  field: FieldDefinition,
  registration: UseFormRegisterReturn,
  a11y: Record<string, unknown>,
) {
  switch (field.type) {
    case 'TEXT':
      return <Textarea rows={3} {...a11y} {...registration} />
    case 'DATE':
      return <Input type="date" {...a11y} {...registration} />
    case 'LINK':
      return <Input type="url" placeholder="https://" {...a11y} {...registration} />
    case 'CHOICE':
      return (
        <NativeSelect {...a11y} {...registration}>
          <option value="">Choose…</option>
          {field.choices.map((choice) => (
            <option key={choice} value={choice}>
              {choice}
            </option>
          ))}
        </NativeSelect>
      )
    case 'NUMBER':
      return <Input inputMode="decimal" {...a11y} {...registration} />
    case 'PERSON':
    case 'FILE':
      return <Input autoComplete="off" {...a11y} {...registration} />
  }
}
