import { useState } from 'react';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';

const ALL_STATUSES = [
  'REPORTED',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'CLOSED',
  'REOPENED',
];

export function UiDesignSystemPage() {
  const [sampleInput, setSampleInput] = useState('');

  return (
    <div className="stack-lg">
      <PageHeader
        title="UI Design System"
        subtitle="Reusable enterprise components and complaint status indicators for InfraResolve."
      />

      <section className="card stack-md">
        <div>
          <h2 className="card-title">Complaint Statuses &amp; Escalation</h2>
          <p className="card-subtitle">
            All six complaint lifecycle statuses plus the separate Escalated indicator.
          </p>
        </div>
        <div className="row-wrap">
          {ALL_STATUSES.map((status) => (
            <StatusBadge key={status} status={status} />
          ))}
          <EscalatedBadge escalatedAt="2026-12-27T09:00:00Z" />
        </div>
      </section>

      <div className="grid-2">
        <section className="card stack-md">
          <div>
            <h2 className="card-title">Buttons</h2>
            <p className="card-subtitle">Standard action variants and disabled/loading states.</p>
          </div>
          <div className="row-wrap">
            <Button variant="primary">Primary Action</Button>
            <Button variant="secondary">Secondary</Button>
            <Button variant="danger">Danger</Button>
            <Button variant="ghost">Ghost</Button>
            <Button variant="primary" loading>
              Submitting
            </Button>
          </div>
        </section>

        <section className="card stack-md">
          <div>
            <h2 className="card-title">Accessible Inputs</h2>
            <p className="card-subtitle">Label association, helper text, and validation feedback.</p>
          </div>
          <Input
            id="demo-location"
            label="Location"
            placeholder="e.g., Hostel Block A, Room 204"
            value={sampleInput}
            onChange={(e) => setSampleInput(e.target.value)}
            helperText="Enter the building, floor, or room number."
            required
          />
          <Input
            id="demo-error"
            label="Validation Example"
            defaultValue=""
            error="This field is required."
          />
        </section>
      </div>

      <div className="grid-2">
        <section className="card stack-md">
          <h2 className="card-title">Loading &amp; Error States</h2>
          <LoadingSpinner label="Loading complaint records..." />
          <ErrorMessage
            title="Validation failed"
            message="Please review the highlighted fields."
            errors={{ title: 'Title is required' }}
          />
        </section>

        <section className="card stack-md">
          <h2 className="card-title">Empty State</h2>
          <EmptyState
            title="No complaints to display"
            description="Role-specific complaint lists will populate here once connected in Phase 10B+."
          />
        </section>
      </div>
    </div>
  );
}
