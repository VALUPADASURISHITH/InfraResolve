import { PageHeader } from '../components/PageHeader.jsx';
import { useAuth } from '../context/useAuth.js';
import { getRoleLabel } from '../utils/roleConfig.js';

export function DepartmentDashboardPage() {
  const { user } = useAuth();

  return (
    <div className="stack-lg">
      <PageHeader
        title="Department Official Dashboard"
        subtitle="Authenticated department operations workspace."
      />

      <div className="grid-2">
        <section className="card stack-sm">
          <h2 className="card-title">Authenticated Official</h2>
          <p><strong>Name:</strong> {user.name}</p>
          <p><strong>Email:</strong> {user.email}</p>
          <p><strong>Role:</strong> {getRoleLabel(user.role)}</p>
          <p><strong>Department:</strong> {user.departmentName || 'Unassigned'}</p>
          <p><strong>Status:</strong> {user.active ? 'Active' : 'Inactive'}</p>
        </section>

        <section className="card stack-sm">
          <h2 className="card-title">Upcoming Department Workflows</h2>
          <p className="card-subtitle">
            Assigned complaint queues, acknowledgment, expected resolution dates, and after-photo proof uploads will be added in upcoming phases.
          </p>
          <p>Assigned Complaints</p>
        </section>
      </div>
    </div>
  );
}
