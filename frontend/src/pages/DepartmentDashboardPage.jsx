import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getDepartmentComplaints } from '../api/departmentApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { useAuth } from '../context/useAuth.js';
import { formatDateTime } from '../utils/statusConfig.js';

const ACTIVE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

export function DepartmentDashboardPage() {
  const { user } = useAuth();
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  async function loadDashboard() {
    setLoading(true);
    setError(null);
    try {
      const data = await getDepartmentComplaints({ sort: 'newest' });
      setComplaints(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Unable to load department complaints.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchInitial() {
      try {
        const data = await getDepartmentComplaints({ sort: 'newest' });
        if (active) {
          setComplaints(Array.isArray(data) ? data : []);
          setError(null);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load department complaints.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    fetchInitial();
    return () => {
      active = false;
    };
  }, []);

  const totalAssigned = complaints.length;
  const awaitingAck = complaints.filter((c) => c.status === 'ASSIGNED').length;
  const inProgress = complaints.filter((c) => c.status === 'IN_PROGRESS').length;
  const reopened = complaints.filter((c) => c.status === 'REOPENED').length;
  const resolved = complaints.filter((c) => c.status === 'RESOLVED').length;
  const closed = complaints.filter((c) => c.status === 'CLOSED').length;
  const activeEscalated = complaints.filter(
    (c) => Boolean(c.escalatedAt) && ACTIVE_STATUSES.has(c.status),
  ).length;
  const historicalEscalated = complaints.filter((c) => Boolean(c.escalatedAt)).length;
  const recentComplaints = complaints.slice(0, 5);

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Welcome, ${user.name}`}
        subtitle={`Department Operations · ${user.departmentName || 'Unassigned Department'}`}
        actions={
          <Link to="/department/complaints">
            <Button variant="primary">Assigned Complaints</Button>
          </Link>
        }
      />

      {loading && <LoadingSpinner label="Loading department complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load department dashboard"
          message={error}
          onRetry={loadDashboard}
        />
      )}

      {!loading && !error && (
        <>
          <section className="ir-stats-grid" aria-label="Department complaint summary">
            <div className="ir-stat-card">
              <p className="ir-stat-label">Total Assigned</p>
              <p className="ir-stat-value">{totalAssigned}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Awaiting Acknowledgment</p>
              <p className="ir-stat-value">{awaitingAck}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">In Progress</p>
              <p className="ir-stat-value">{inProgress}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Reopened</p>
              <p className="ir-stat-value">{reopened}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Resolved</p>
              <p className="ir-stat-value">{resolved}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Closed</p>
              <p className="ir-stat-value">{closed}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Active Escalated</p>
              <p className="ir-stat-value">{activeEscalated}</p>
              <p className="ir-field-helper">
                {historicalEscalated} total with historical escalation flag
              </p>
            </div>
          </section>

          <section className="card stack-md">
            <div className="ir-complaint-top">
              <div>
                <h2 className="card-title">Recent Department Complaints</h2>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  Newest complaints assigned to {user.departmentName || 'your department'}.
                </p>
              </div>
              {complaints.length > 0 && (
                <Link to="/department/complaints">
                  <Button variant="ghost" size="sm">View All</Button>
                </Link>
              )}
            </div>

            {recentComplaints.length === 0 ? (
              <EmptyState
                title="No complaints assigned yet"
                description="Complaints mapped to your department will appear here automatically."
              />
            ) : (
              <div className="ir-complaint-list">
                {recentComplaints.map((complaint) => (
                  <article key={complaint.id} className="ir-complaint-item">
                    <div className="ir-complaint-top">
                      <div>
                        <Link
                          to={`/department/complaints/${complaint.id}`}
                          className="ir-complaint-title"
                        >
                          #{complaint.id} &middot; {complaint.title}
                        </Link>
                        <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                          <span>Location: {complaint.location}</span>
                          <span>Category: {complaint.categoryName}</span>
                          <span>Votes: {complaint.voteCount}</span>
                          <span>Reported: {formatDateTime(complaint.createdAt)}</span>
                        </div>
                      </div>
                      <div className="row-wrap">
                        <StatusBadge status={complaint.status} />
                        <EscalatedBadge escalatedAt={complaint.escalatedAt} />
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
