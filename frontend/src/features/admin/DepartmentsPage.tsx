import { Building2, CalendarClock, ChevronRight, ListChecks, Plus } from 'lucide-react'
import { Link } from 'react-router'

import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'

import { useTypes, type KnowledgeType } from '../types/api'
import { useDepartments, type Department } from './api'
import { isMissingEndpoint } from './missingEndpoint'

/** Departments and the knowledge types each one defines (spec D2 §3: types are data). */
export function DepartmentsPage() {
  const departments = useDepartments()
  const types = useTypes()

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Administration"
        title="Departments & types"
        description="Each department defines its own kinds of knowledge, their fields and how often they are reviewed. No code change is needed."
      />
      {(departments.isPending || types.isPending) && <TableSkeleton label="Loading departments" />}
      {departments.isError && !isMissingEndpoint(departments.error) && (
        <ErrorMessage error={departments.error} onRetry={() => void departments.refetch()} />
      )}
      {departments.isError && isMissingEndpoint(departments.error) && types.isSuccess && (
        <TypesWithoutDepartments types={types.data} />
      )}
      {types.isError && <ErrorMessage error={types.error} onRetry={() => void types.refetch()} />}
      {departments.isSuccess &&
        types.isSuccess &&
        (departments.data.length === 0 ? (
          <EmptyState icon={Building2} title="No departments yet">
            Departments come from the directory; they appear here once synchronised.
          </EmptyState>
        ) : (
          <div className="grid gap-6 xl:grid-cols-2">
            {departments.data.map((department) => (
              <DepartmentCard
                key={department.id}
                department={department}
                types={types.data.filter((type) => type.departmentId === department.id)}
              />
            ))}
          </div>
        ))}
    </div>
  )
}

function DepartmentCard({
  department,
  types,
}: {
  readonly department: Department
  readonly types: readonly KnowledgeType[]
}) {
  const headingId = `department-${department.id}`
  return (
    <section
      aria-labelledby={headingId}
      className="flex flex-col rounded-2xl border bg-card shadow-soft"
    >
      <div className="flex items-center gap-3 border-b px-5 py-4">
        <span className="grid size-10 place-items-center rounded-xl bg-secondary text-secondary-foreground">
          <Building2 aria-hidden="true" className="size-5" />
        </span>
        <div className="mr-auto">
          <h2 id={headingId} className="font-semibold">
            {department.name}
          </h2>
          <p className="text-xs text-muted-foreground">
            {department.typeCount === 1 ? '1 type' : `${department.typeCount} types`}
          </p>
        </div>
        <Button asChild size="sm" variant="outline">
          <Link to={`/admin/departments/${department.id}/types/new`}>
            <Plus aria-hidden="true" />
            New type
            <span className="sr-only"> for {department.name}</span>
          </Link>
        </Button>
      </div>
      {types.length === 0 ? (
        <p className="px-5 py-8 text-center text-sm text-muted-foreground">
          No types yet. Create the first one to let authors write this kind of knowledge.
        </p>
      ) : (
        <ul className="divide-y">
          {types.map((type) => (
            <li key={type.id}>
              <Link
                to={`/admin/types/${type.id}`}
                className="group flex items-center gap-4 px-5 py-3.5 transition-colors hover:bg-muted/50"
              >
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{type.name}</span>
                  <span className="mt-0.5 flex flex-wrap gap-x-4 text-xs text-muted-foreground">
                    <span className="flex items-center gap-1">
                      <ListChecks aria-hidden="true" className="size-3.5" />
                      {type.fields.length === 1 ? '1 field' : `${type.fields.length} fields`}
                    </span>
                    <span className="flex items-center gap-1">
                      <CalendarClock aria-hidden="true" className="size-3.5" />
                      Review every {type.reviewCycleDays} days
                    </span>
                  </span>
                </span>
                <ChevronRight
                  aria-hidden="true"
                  className="size-4 text-muted-foreground transition group-hover:translate-x-0.5"
                />
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

/**
 * The server has GET /api/types but not GET /api/departments yet: still show the types,
 * grouped by their department id, so the page is useful and says what is missing.
 */
function TypesWithoutDepartments({ types }: { readonly types: readonly KnowledgeType[] }) {
  const groups = new Map<string, KnowledgeType[]>()
  for (const type of types) {
    groups.set(type.departmentId, [...(groups.get(type.departmentId) ?? []), type])
  }
  return (
    <div className="space-y-4">
      <p
        role="note"
        className="rounded-xl border border-dashed px-4 py-3 text-sm text-muted-foreground"
      >
        Department names are not available on this server yet (GET /api/departments → 404), so types
        are grouped by department id. Creating and saving types also needs the server.
      </p>
      {groups.size === 0 ? (
        <EmptyState icon={Building2} title="No knowledge types yet" />
      ) : (
        <div className="grid gap-6 xl:grid-cols-2">
          {[...groups].map(([departmentId, departmentTypes]) => (
            <DepartmentCard
              key={departmentId}
              department={{
                id: departmentId,
                name: `Department …${departmentId.slice(-4)}`,
                typeCount: departmentTypes.length,
              }}
              types={departmentTypes}
            />
          ))}
        </div>
      )}
    </div>
  )
}
