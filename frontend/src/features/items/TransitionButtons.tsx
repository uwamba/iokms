import { Check, Send, Undo2 } from 'lucide-react'
import type { ReactNode } from 'react'

import { Button } from '@/components/ui/button'

import type { ItemTransition } from './api'
import type { ItemAction } from './lifecycle'

const BUTTONS: Readonly<
  Record<ItemTransition, { label: string; icon: ReactNode; variant: 'default' | 'outline' }>
> = {
  submit: { label: 'Submit for review', icon: <Send aria-hidden="true" />, variant: 'default' },
  approve: { label: 'Approve', icon: <Check aria-hidden="true" />, variant: 'default' },
  reject: { label: 'Send back', icon: <Undo2 aria-hidden="true" />, variant: 'outline' },
}

const isTransition = (action: ItemAction): action is ItemTransition => action !== 'edit'

interface TransitionButtonsProps {
  readonly actions: readonly ItemAction[]
  readonly pending: boolean
  readonly onTransition: (action: ItemTransition) => void
  /** Accessible name suffix, so buttons in a table row say which item they act on. */
  readonly itemTitle?: string
}

/** Buttons for the lifecycle moves the API offers (submit, approve, send back). */
export function TransitionButtons({
  actions,
  pending,
  onTransition,
  itemTitle,
}: TransitionButtonsProps) {
  return actions.filter(isTransition).map((action) => {
    const { label, icon, variant } = BUTTONS[action]
    return (
      <Button
        key={action}
        size="sm"
        variant={variant}
        disabled={pending}
        aria-label={itemTitle ? `${label}: ${itemTitle}` : undefined}
        onClick={() => {
          onTransition(action)
        }}
      >
        {icon}
        {label}
      </Button>
    )
  })
}
