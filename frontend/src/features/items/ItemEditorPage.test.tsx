import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { fieldViolation } from '@/features/types/fieldRules'
import { SEED_TYPES } from '@/mocks/db'
import { CARINE, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

const drFields = SEED_TYPES[1]?.fields ?? []
const field = (key: string) => {
  const found = drFields.find((candidate) => candidate.key === key)
  if (!found) throw new Error(key)
  return found
}

async function openNewDisasterRecovery() {
  const view = renderRoute('/items/new')
  await view.user.selectOptions(await screen.findByLabelText(/^Type/), 'Disaster recovery')
  return view
}

describe('NewItemPage', () => {
  it('draws the fields of the chosen type', async () => {
    await openNewDisasterRecovery()

    const group = screen.getByRole('group', { name: 'Disaster recovery fields' })
    expect(within(group).getByLabelText(/Recovery time \(hours\)/)).toBeInTheDocument()
    expect(within(group).getByLabelText(/Severity/)).toHaveRole('combobox')
    expect(within(group).getByLabelText(/Runbook/)).toHaveAttribute('type', 'url')
    expect(within(group).getByLabelText(/Severity/)).toHaveAttribute('aria-required', 'true')
  })

  it('shows the same messages the backend would answer with 422', async () => {
    const { user } = await openNewDisasterRecovery()

    await user.type(screen.getByLabelText(/Recovery time/), 'four')
    await user.type(screen.getByLabelText(/Runbook/), 'ftp://files')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    const numberReason = fieldViolation(field('recovery_time_hours'), 'four') ?? ''
    expect(numberReason).toBe('must be a number')
    expect(await screen.findByText('Title is required')).toBeInTheDocument()
    expect(screen.getByText(`Recovery time (hours) ${numberReason}`)).toBeInTheDocument()
    expect(screen.getByText('Severity is required')).toBeInTheDocument()
    expect(screen.getByText('Runbook must be an http or https link')).toBeInTheDocument()
    expect(screen.getByLabelText(/Recovery time/)).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByLabelText(/Recovery time/)).toHaveAccessibleDescription(
      'Recovery time (hours) must be a number',
    )
  })

  it('saves a valid draft and opens it', async () => {
    const { user, router } = await openNewDisasterRecovery()

    await user.type(screen.getByLabelText(/^Title/), 'Database failover')
    await user.type(screen.getByLabelText(/Recovery time/), '2.5')
    await user.selectOptions(screen.getByLabelText(/Severity/), 'Medium')
    await user.type(screen.getByLabelText('Content'), 'Promote the replica.')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    expect(await screen.findByRole('heading', { name: 'Database failover' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/items/i-new-1')
    expect(screen.getByText('Draft')).toBeInTheDocument()
    const draft = screen.getByRole('heading', { name: 'Draft · version 1' })
    expect(draft).toBeInTheDocument()
    expect(screen.getByText('Recovery time (hours)')).toBeInTheDocument()
    expect(screen.getByText('2.5')).toBeInTheDocument()
    expect(screen.getByText('Promote the replica.')).toBeInTheDocument()
  })

  it('asks for groups when visibility is GROUPS', async () => {
    const { user } = await openNewDisasterRecovery()

    await user.selectOptions(screen.getByLabelText('Visibility'), 'GROUPS')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    expect(await screen.findByText('Allowed groups needs at least one group')).toBeInTheDocument()
  })

  it('puts the server 422 errors next to their fields, and lists the others', async () => {
    server.use(
      http.post('*/api/items', () =>
        HttpResponse.json(
          {
            code: 'FIELD_INVALID',
            message: 'Some field values are not valid.',
            requestId: 'req-422',
            details: [
              { field: 'severity', reason: 'must be one of: Low, Medium, High' },
              { field: 'legacy_code', reason: 'is not a field of Disaster recovery' },
            ],
          },
          { status: 422 },
        ),
      ),
    )
    const { user } = await openNewDisasterRecovery()
    await user.type(screen.getByLabelText(/^Title/), 'X')
    await user.type(screen.getByLabelText(/Recovery time/), '1')
    await user.selectOptions(screen.getByLabelText(/Severity/), 'Low')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('req-422')
    expect(screen.getByText('Severity must be one of: Low, Medium, High')).toBeInTheDocument()
    expect(screen.getByText('legacy_code is not a field of Disaster recovery')).toBeInTheDocument()
  })

  it('clears the old fields when the type changes', async () => {
    const { user } = await openNewDisasterRecovery()
    await user.selectOptions(screen.getByLabelText(/^Type/), 'Policy')

    expect(screen.queryByLabelText(/Recovery time/)).not.toBeInTheDocument()
    expect(screen.getByRole('group', { name: 'Policy fields' })).toBeInTheDocument()
  })
})

describe('EditItemPage', () => {
  it('editing a published item starts a new version while the old one stays live', async () => {
    const { user } = renderRoute('/items/i-leave/edit')

    expect(
      await screen.findByText(/Saving creates draft version 2\. Version 1 stays live/),
    ).toBeInTheDocument()
    expect(screen.getByLabelText(/^Type/)).toBeDisabled()
    expect(screen.getByLabelText(/Effective date/)).toHaveValue('2026-01-01')

    await user.selectOptions(screen.getByLabelText(/Audience/), 'Managers')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    expect(await screen.findByRole('heading', { name: 'Draft · version 2' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Published · version 1' })).toBeInTheDocument()
    expect(screen.getByText('Managers')).toBeInTheDocument()
    expect(screen.getByText('All staff')).toBeInTheDocument()
  })

  it('shows a conflict when someone else saved first (409)', async () => {
    signInAs(CARINE)
    server.use(
      http.put('*/api/items/:id', () =>
        HttpResponse.json(
          { code: 'STALE_ITEM', message: 'Someone else changed this item.', requestId: 'r-409' },
          { status: 409 },
        ),
      ),
    )
    const { user } = renderRoute('/items/i-remote/edit')
    // The seeded draft lacks its required date; fill it so the browser check passes.
    await user.type(await screen.findByLabelText(/Effective date/), '2026-12-01')
    await user.click(screen.getByRole('button', { name: 'Save draft' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('This action is not possible now')
    expect(alert).toHaveTextContent('Someone else changed this item.')
  })

  it('shows 404 for an item that is missing or hidden', async () => {
    renderRoute('/items/nope/edit')
    expect(await screen.findByRole('alert')).toHaveTextContent('Not found')
  })
})
