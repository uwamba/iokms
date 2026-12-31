import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'

import { DIANE, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

import type { Analytics } from './api'

/** The element at a position, or a clear failure instead of a type cast. */
function nth(elements: HTMLElement[], index: number): HTMLElement {
  const element = elements[index]
  if (!element) throw new Error(`no element at ${String(index)}`)
  return element
}

describe('admin access', () => {
  it('shows "Administrators only" to someone without the admin role', async () => {
    renderRoute('/admin/audit')
    expect(await screen.findByText('Administrators only')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Audit log' })).not.toBeInTheDocument()
  })

  it('shows the administration links to an administrator', () => {
    signInAs(DIANE)
    renderRoute('/')
    const nav = screen.getByRole('navigation', { name: 'Main' })
    for (const name of ['Departments & types', 'Audit log', 'Analytics']) {
      expect(within(nav).getByRole('link', { name })).toBeInTheDocument()
    }
  })
})

describe('departments and types', () => {
  beforeEach(() => {
    signInAs(DIANE)
  })

  it('lists each department with its types', async () => {
    renderRoute('/admin/departments')

    const hr = await screen.findByRole('region', { name: 'Human Resources' })
    expect(within(hr).getByRole('link', { name: /Policy/ })).toHaveAttribute(
      'href',
      '/admin/types/t-policy',
    )
    expect(within(hr).getByText('Review every 365 days')).toBeInTheDocument()
    const finance = screen.getByRole('region', { name: 'Finance' })
    expect(within(finance).getByText(/No types yet/)).toBeInTheDocument()
  })

  it('creates a type with generated keys, choices and a live preview', async () => {
    const { user, router } = renderRoute('/admin/departments/d-fin/types/new')

    await user.type(await screen.findByLabelText(/^Name/), 'Expense rule')
    await user.click(screen.getByRole('button', { name: 'Add field' }))
    await user.type(screen.getByLabelText(/^Label/), 'Maximum amount (RWF)')
    expect(screen.getByLabelText('Stored key')).toHaveValue('maximum_amount_rwf')
    await user.selectOptions(screen.getByLabelText('Kind'), 'NUMBER')

    await user.click(screen.getByRole('button', { name: 'Add field' }))
    const labels = screen.getAllByLabelText(/^Label/)
    await user.type(nth(labels, 1), 'Category')
    await user.selectOptions(nth(screen.getAllByLabelText('Kind'), 1), 'CHOICE')
    await user.type(screen.getByLabelText(/^Choices/), 'Travel{Enter}Meals{Enter}')
    expect(
      within(screen.getByRole('list', { name: 'Choices of Category' })).getAllByRole('listitem'),
    ).toHaveLength(2)

    const preview = screen.getByRole('complementary', { name: 'Preview: what authors see' })
    expect(within(preview).getByText('Expense rule fields')).toBeInTheDocument()
    expect(within(preview).getByText('Maximum amount (RWF)')).toBeInTheDocument()
    expect(within(preview).getByRole('option', { name: 'Meals' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Save type' }))

    const finance = await screen.findByRole('region', { name: 'Finance' })
    expect(within(finance).getByRole('link', { name: /Expense rule/ })).toBeInTheDocument()
    expect(within(finance).getByText('2 fields')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/admin/departments')
  })

  it('shows every problem, in the backend words, before sending anything', async () => {
    let posted = 0
    server.use(
      http.post('*/api/departments/:id/types', () => {
        posted += 1
        return HttpResponse.json({}, { status: 500 })
      }),
    )
    const { user } = renderRoute('/admin/departments/d-fin/types/new')
    await user.clear(await screen.findByLabelText(/^Review every/))
    await user.click(screen.getByRole('button', { name: 'Add field' }))
    await user.selectOptions(screen.getByLabelText('Kind'), 'CHOICE')
    await user.click(screen.getByRole('button', { name: 'Save type' }))

    expect(screen.getByRole('alert')).toHaveTextContent('4 problems need fixing before saving.')
    expect(screen.getByText('Name is required')).toBeInTheDocument()
    expect(screen.getByText('Review every (days) must be at least 1 day')).toBeInTheDocument()
    expect(screen.getByText('Label is required')).toBeInTheDocument()
    expect(screen.getByText('Choices needs at least one choice')).toBeInTheDocument()
    expect(posted).toBe(0)
  })

  it('edits a type: stored keys stay fixed, fields can be renamed and reordered', async () => {
    let sent: unknown = null
    server.use(
      http.put('*/api/types/:id', async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json({ id: 't-dr', departmentId: 'd-it', ...(sent as object) })
      }),
    )
    const { user } = renderRoute('/admin/types/t-dr')

    const keys = await screen.findAllByLabelText('Stored key')
    keys.forEach((key) => {
      expect(key).toHaveAttribute('readonly')
    })
    const firstLabel = nth(screen.getAllByLabelText(/^Label/), 0)
    await user.clear(firstLabel)
    await user.type(firstLabel, 'Hours to recover')
    await user.click(screen.getByRole('button', { name: 'Move Severity up' }))
    await user.click(screen.getByRole('button', { name: 'Save type' }))

    await screen.findByRole('heading', { name: 'Departments & types' })
    expect(sent).toMatchObject({
      name: 'Disaster recovery',
      reviewCycleDays: 180,
      fields: [
        { key: 'severity' },
        { key: 'recovery_time_hours', label: 'Hours to recover' },
        { key: 'runbook_link' },
      ],
    })
  })

  it('puts the server 422 errors on the right field', async () => {
    server.use(
      http.put('*/api/types/:id', () =>
        HttpResponse.json(
          {
            code: 'FIELD_INVALID',
            message: 'The type is not valid.',
            details: [{ field: 'fields[1].key', reason: 'cannot change once items may use it' }],
          },
          { status: 422 },
        ),
      ),
    )
    const { user } = renderRoute('/admin/types/t-dr')
    await user.click(await screen.findByRole('button', { name: 'Save type' }))

    expect(
      await screen.findByText('Stored key cannot change once items may use it'),
    ).toBeInTheDocument()
    const keys = screen.getAllByLabelText('Stored key')
    expect(keys[1]).toHaveAttribute('aria-invalid', 'true')
  })

  it('says when a type does not exist', async () => {
    renderRoute('/admin/types/nope')
    expect(await screen.findByText('Type not found')).toBeInTheDocument()
  })
})

describe('audit log', () => {
  beforeEach(() => {
    signInAs(DIANE)
  })

  it('lists events newest first and finds the tampered event', async () => {
    const { user } = renderRoute('/admin/audit')

    const table = await screen.findByRole('table', { name: 'Audit events, newest first' })
    const firstRow = nth(within(table).getAllByRole('row'), 1)
    expect(within(firstRow).getByText('14')).toBeInTheDocument()
    expect(screen.getByText('14 events · page 1 of 1')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Verify chain' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Chain broken at event #9')
    expect(alert).toHaveTextContent('Event #9 was changed after it was written')
    expect(within(table).getByText('first break')).toBeInTheDocument()
  })

  it('reports an intact chain', async () => {
    server.use(
      http.get('*/api/audit/check', () =>
        HttpResponse.json({ eventsChecked: 14, intact: true, firstBreakAt: 0, reason: null }),
      ),
    )
    const { user } = renderRoute('/admin/audit')
    await user.click(await screen.findByRole('button', { name: 'Verify chain' }))
    expect(await screen.findByText('Chain intact')).toBeInTheDocument()
    expect(screen.getByText(/All 14 events verified/)).toBeInTheDocument()
  })

  it('filters by action and clears the filter', async () => {
    const { user, router } = renderRoute('/admin/audit')
    await screen.findByRole('table')

    await user.type(screen.getByLabelText('Filter by action'), 'question_asked{Enter}')
    expect(await screen.findByText('3 events · page 1 of 1')).toBeInTheDocument()
    expect(router.state.location.search).toBe('?action=QUESTION_ASKED')

    await user.click(screen.getByRole('button', { name: 'Clear' }))
    expect(await screen.findByText('14 events · page 1 of 1')).toBeInTheDocument()
  })

  it('says when no event matches', async () => {
    renderRoute('/admin/audit?action=NOTHING_LIKE_THIS')
    expect(await screen.findByText('No events match')).toBeInTheDocument()
  })
})

describe('analytics', () => {
  beforeEach(() => {
    signInAs(DIANE)
  })

  it('shows figures, the charts with text alternatives, and overdue items', async () => {
    renderRoute('/admin/analytics')

    const figures = await screen.findByRole('region', { name: 'Key figures' })
    expect(within(figures).getByText('Questions, last 30 days')).toBeInTheDocument()
    expect(within(figures).getByText('Overdue for review')).toBeInTheDocument()

    expect(
      screen.getByRole('img', {
        name: /^Bar chart of questions per day\. \d+ questions over 30 days; busiest day/,
      }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('img', { name: /^Answer outcomes: Answered \d+ \(\d+%\)/ }),
    ).toBeInTheDocument()
    expect(screen.getByRole('table', { name: 'Questions per day' })).toBeInTheDocument()

    const trust = screen.getByRole('list', { name: 'Published items by trust' })
    expect(within(trust).getByText('Low trust').closest('li')).toHaveTextContent('1')

    const overdue = screen.getByRole('table', {
      name: 'Items overdue for review, most overdue first',
    })
    expect(within(overdue).getByRole('link', { name: 'VPN outage recovery' })).toBeInTheDocument()
  })

  it('handles a quiet period without data', async () => {
    const empty: Analytics = {
      periodDays: 7,
      questionsPerDay: Array.from({ length: 7 }, (_, i) => ({
        date: `2026-12-0${i + 1}`,
        count: 0,
      })),
      outcomes: { answered: 0, nothingFound: 0, failed: 0 },
      itemsByStatus: { DRAFT: 0, IN_REVIEW: 0, PUBLISHED: 0, DUE_FOR_REVIEW: 0, ARCHIVED: 0 },
      trustBadges: { HIGH: 0, MEDIUM: 0, LOW: 0 },
      overdueItems: [],
    }
    server.use(http.get('*/api/analytics', () => HttpResponse.json(empty)))
    renderRoute('/admin/analytics')

    expect(await screen.findByText('No questions in this period.')).toBeInTheDocument()
    expect(screen.getByText('Every published item is within its review cycle.')).toBeInTheDocument()
    expect(screen.getByText('Answered with sources').previousSibling).toHaveTextContent('–')
  })
})

describe('when the server does not offer an admin feature yet (404)', () => {
  const missing = () =>
    HttpResponse.json(
      { code: 'NOT_FOUND', message: 'Not Found', requestId: 'req-404', details: [] },
      { status: 404 },
    )

  beforeEach(() => {
    signInAs(DIANE)
  })

  it('analytics explains that the feature is not available yet', async () => {
    server.use(http.get('*/api/analytics', missing))
    renderRoute('/admin/analytics')
    expect(
      await screen.findByText('Analytics is not available on this server yet'),
    ).toBeInTheDocument()
    expect(screen.getByText('GET /api/analytics → 404 · reference req-404')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('the audit log and its tamper check explain it too', async () => {
    server.use(http.get('*/api/audit', missing), http.get('*/api/audit/check', missing))
    const { user } = renderRoute('/admin/audit')
    expect(
      await screen.findByText('The audit log is not available on this server yet'),
    ).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Verify chain' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'The tamper check is not available on this server yet',
    )
  })

  it('departments still lists the types, grouped by department id', async () => {
    server.use(http.get('*/api/departments', missing))
    renderRoute('/admin/departments')
    expect(await screen.findByRole('note')).toHaveTextContent(
      'Department names are not available on this server yet',
    )
    const hr = screen.getByRole('region', { name: 'Department …d-hr' })
    expect(within(hr).getByRole('link', { name: /Policy/ })).toBeInTheDocument()
  })

  it('saving a type says that saving is not available yet', async () => {
    server.use(http.put('*/api/types/:id', missing))
    const { user } = renderRoute('/admin/types/t-dr')
    await user.click(await screen.findByRole('button', { name: 'Save type' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Saving knowledge types is not available on this server yet, so nothing was saved. Reference req-404.',
    )
  })
})
