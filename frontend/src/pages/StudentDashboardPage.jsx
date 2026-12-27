import { PageHeader } from '../components/PageHeader.jsx';
import { useAuth } from '../context/useAuth.js';
import { getRoleLabel } from '../utils/roleConfig.js';

export function StudentDashboardPage() {
  const { user } = useAuth();

  return (
    <div className="stack-lg">
      <PageHeader
        title="Student & Staff Dashboard"
        subtitle="Authenticated reporter workspace."
      />

      <div className="grid-2">
        <section className="card stack-sm">
          <h2 className="card-title">Authenticated Account</h2>
          <p><strong>Name:</strong> {user.name}</p>
          <p><strong>Email:</strong> {user.email}</p>
          <p><strong>Role:</strong> {getRoleLabel(user.role)}</p>
          <p><strong>Status:</strong> {user.active ? 'Active' : 'Inactive'}</p>
        </section>

        <section className="card stack-sm">
          <h2 className="card-title">Upcoming Reporter Workflows</h2>
          <p className="card-subtitle">
            Complaint reporting, discovery, voting, and verification pages will be added in upcoming phases.
          </p>
          <p>Report Issue &middot; My Complaints &middot; Discover Issues &middot; Voted Issues</p>
        </section>
      </div>
    </div>
  );
}
