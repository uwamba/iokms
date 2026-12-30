import type { IngestionJob } from '@/features/ingestion/api'
import type { ItemDetail, ItemStatus, ItemSummary, Policy, Version } from '@/features/items/api'
import type { KnowledgeType } from '@/features/types/api'

/** One stored item, shaped like the backend's KnowledgeItem.Snapshot. */
export interface StoredItem {
  id: string
  title: string
  typeId: string
  ownerId: string
  ownerName: string
  status: ItemStatus
  policy: Policy
  versions: Version[]
  /** 0 when never approved. */
  publishedNumber: number
  revision: number
  updatedAt: string
}

export interface MockDb {
  types: KnowledgeType[]
  items: Map<string, StoredItem>
  jobs: Map<string, IngestionJob>
  nextId: () => string
  nextJobId: () => string
}

const HR = 'd-hr'
const IT = 'd-it'

export const SEED_TYPES: KnowledgeType[] = [
  {
    id: 't-policy',
    departmentId: HR,
    name: 'Policy',
    reviewCycleDays: 365,
    fields: [
      { key: 'effective_date', label: 'Effective date', type: 'DATE', required: true, choices: [] },
      {
        key: 'audience',
        label: 'Audience',
        type: 'CHOICE',
        required: true,
        choices: ['All staff', 'Managers'],
      },
      { key: 'policy_owner', label: 'Policy owner', type: 'PERSON', required: false, choices: [] },
    ],
  },
  {
    id: 't-dr',
    departmentId: IT,
    name: 'Disaster recovery',
    reviewCycleDays: 180,
    fields: [
      {
        key: 'recovery_time_hours',
        label: 'Recovery time (hours)',
        type: 'NUMBER',
        required: true,
        choices: [],
      },
      {
        key: 'severity',
        label: 'Severity',
        type: 'CHOICE',
        required: true,
        choices: ['Low', 'Medium', 'High'],
      },
      { key: 'runbook_link', label: 'Runbook', type: 'LINK', required: false, choices: [] },
    ],
  },
]

const version = (number: number, content: string, fieldValues: Record<string, string>) => ({
  number,
  content,
  fieldValues,
})

function seedItems(): StoredItem[] {
  return [
    {
      id: 'i-leave',
      title: 'Annual leave policy',
      typeId: 't-policy',
      ownerId: 'u-carine',
      ownerName: 'Carine Mukamana',
      status: 'PUBLISHED',
      policy: { visibility: 'ORGANIZATION', classification: 'INTERNAL', allowedGroups: [] },
      versions: [
        version(1, 'Staff get 18 working days of paid leave per year.', {
          effective_date: '2026-01-01',
          audience: 'All staff',
        }),
      ],
      publishedNumber: 1,
      revision: 1,
      updatedAt: '2026-11-02T09:30:00Z',
    },
    {
      id: 'i-mail',
      title: 'Mail server recovery',
      typeId: 't-dr',
      ownerId: 'u-eric',
      ownerName: 'Eric Habimana',
      status: 'IN_REVIEW',
      policy: { visibility: 'DEPARTMENT', classification: 'CONFIDENTIAL', allowedGroups: [] },
      versions: [
        version(1, 'Restore from the nightly snapshot, then replay the queue.', {
          recovery_time_hours: '4',
          severity: 'High',
          runbook_link: 'https://wiki.ulk.ac.rw/it/mail-runbook',
        }),
      ],
      publishedNumber: 0,
      revision: 2,
      updatedAt: '2026-12-20T14:05:00Z',
    },
    {
      id: 'i-vpn',
      title: 'VPN outage recovery',
      typeId: 't-dr',
      ownerId: 'u-eric',
      ownerName: 'Eric Habimana',
      status: 'DUE_FOR_REVIEW',
      policy: { visibility: 'ORGANIZATION', classification: 'INTERNAL', allowedGroups: [] },
      versions: [
        version(1, 'Restart the VPN gateway, then reissue the remote access certificates.', {
          recovery_time_hours: '8',
          severity: 'Medium',
        }),
      ],
      publishedNumber: 1,
      revision: 4,
      updatedAt: '2025-03-10T10:00:00Z',
    },
    {
      id: 'i-remote',
      title: 'Remote work guidelines',
      typeId: 't-policy',
      ownerId: 'u-carine',
      ownerName: 'Carine Mukamana',
      status: 'DRAFT',
      policy: { visibility: 'GROUPS', classification: 'INTERNAL', allowedGroups: ['managers'] },
      versions: [version(1, 'Draft text.', { audience: 'Managers' })],
      publishedNumber: 0,
      revision: 1,
      updatedAt: '2026-12-27T08:00:00Z',
    },
  ]
}

function seedJobs(): IngestionJob[] {
  return [
    {
      id: 'j-leave-1',
      itemId: 'i-leave',
      fileName: 'leave-policy-2026.pdf',
      sizeBytes: 182_340,
      status: 'SUCCEEDED',
      step: 'INDEX',
      attempts: 1,
      maxAttempts: 3,
      error: null,
      chunkCount: 14,
      createdAt: '2026-11-02T09:31:00Z',
      updatedAt: '2026-11-02T09:31:40Z',
    },
  ]
}

export function createDb(): MockDb {
  let counter = 0
  let jobCounter = 0
  return {
    types: structuredClone(SEED_TYPES),
    items: new Map(seedItems().map((item) => [item.id, item])),
    jobs: new Map(seedJobs().map((job) => [job.id, job])),
    nextId: () => `i-new-${++counter}`,
    nextJobId: () => `j-new-${++jobCounter}`,
  }
}

export function typeName(db: MockDb, typeId: string): string {
  return db.types.find((type) => type.id === typeId)?.name ?? typeId
}

export function toSummary(db: MockDb, item: StoredItem): ItemSummary {
  return {
    id: item.id,
    title: item.title,
    typeId: item.typeId,
    typeName: typeName(db, item.typeId),
    status: item.status,
    ownerId: item.ownerId,
    ownerName: item.ownerName,
    updatedAt: item.updatedAt,
  }
}

export function toDetail(db: MockDb, item: StoredItem): ItemDetail {
  const latest = item.versions.at(-1) ?? null
  return {
    ...toSummary(db, item),
    revision: item.revision,
    policy: item.policy,
    published: item.versions[item.publishedNumber - 1] ?? null,
    draft: latest && latest.number > item.publishedNumber ? latest : null,
  }
}
