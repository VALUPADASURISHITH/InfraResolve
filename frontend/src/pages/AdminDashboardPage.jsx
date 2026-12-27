import { PageHeader } from '../components/PageHeader.jsx';
import { useAuth } from '../context/useAuth.js';
import { getRoleLabel } from '../utils/roleConfig.js';

export function AdminDashboardPage() {
  const { user } = useAuth();

  return (
    <div className="stack-lg">
      <PageHeader
        title="Administrator Dashboard"
        subtitle="Authenticated system administration workspace."
      />

      <div className="grid-2">
        <section className="card stack-sm">
          <h2 className="card-title">Authenticated Administrator</h2>
          <p><strong>Name:</strong> {user.name}</p>
          <p><strong>Email:</strong> {user.email}</p>
          <p><strong>Role:</strong> {getRoleLabel(user.role)}</p>
          <p><strong>Status:</strong> {user.active ? 'Active' : 'Inactive'}</p>
        </section>

        <section className="card stack-sm">
          <h2 className="card-title">Upcoming Administration Workflows</h2>
          <p className="card-subtitle">
            Global complaint monitoring, 48-hour escalation tracking, and user account management will be added in upcoming phases.
          </p>
          <p>All Complaints &middot; Escalated Complaints &middot; User Management</p>
        </section>
      </div>
    </div>
  );
}
