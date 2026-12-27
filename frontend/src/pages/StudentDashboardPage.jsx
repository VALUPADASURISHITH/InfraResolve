import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMyComplaints } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { useAuth } from '../context/useAuth.js';
import { formatDateTime } from '../utils/statusConfig.js';

const ACTIVE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

export function StudentDashboardPage() {
  const { user } = useAuth();
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  async function loadDashboard() {
    setLoading(true);
    setError(null);
    try {
      const data = await getMyComplaints();
      setComplaints(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Unable to load your complaint summary.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchInitial() {
      try {
        const data = await getMyComplaints();
        if (active) {
          setComplaints(Array.isArray(data) ? data : []);
          setError(null);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load your complaint summary.');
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

  const totalCount = complaints.length;
  const activeCount = complaints.filter((c) => ACTIVE_STATUSES.has(c.status)).length;
  const awaitingCount = complaints.filter((c) => c.status === 'RESOLVED').length;
  const closedCount = complaints.filter((c) => c.status === 'CLOSED').length;
  const recentComplaints = complaints.slice(0, 5);

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Welcome, ${user.name}`}
        subtitle="Track your reported infrastructure issues or discover active issues on campus."
        actions={
          <div className="row-wrap">
            <Link to="/student/report-issue">
              <Button variant="primary">Report Issue</Button>
            </Link>
            <Link to="/student/discover">
              <Button variant="secondary">Discover Issues</Button>
            </Link>
          </div>
        }
      />

      {loading && <LoadingSpinner label="Loading your complaint summary..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load dashboard"
          message={error}
          onRetry={loadDashboard}
        />
      )}

      {!loading && !error && (
        <>
          <section className="ir-stats-grid" aria-label="Complaint summary">
            <div className="ir-stat-card">
              <p className="ir-stat-label">Total Complaints</p>
              <p className="ir-stat-value">{totalCount}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Active Complaints</p>
              <p className="ir-stat-value">{activeCount}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Awaiting Confirmation</p>
              <p className="ir-stat-value">{awaitingCount}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Closed Complaints</p>
              <p className="ir-stat-value">{closedCount}</p>
            </div>
          </section>

          <section className="card stack-md">
            <div className="ir-complaint-top">
              <div>
                <h2 className="card-title">Recent Complaints</h2>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  Your most recently submitted infrastructure complaints.
                </p>
              </div>
              {complaints.length > 0 && (
                <Link to="/student/my-complaints">
                  <Button variant="ghost" size="sm">View All</Button>
                </Link>
              )}
            </div>

            {recentComplaints.length === 0 ? (
              <EmptyState
                title="No complaints reported yet"
                description="Check Discover Issues first to see if someone already reported the problem, or submit a new complaint."
                action={
                  <div className="row-wrap" style={{ justifyContent: 'center' }}>
                    <Link to="/student/report-issue">
                      <Button variant="primary" size="sm">Report Issue</Button>
                    </Link>
                    <Link to="/student/discover">
                      <Button variant="secondary" size="sm">Discover Issues</Button>
                    </Link>
                  </div>
                }
              />
            ) : (
              <div className="ir-complaint-list">
                {recentComplaints.map((complaint) => (
                  <article key={complaint.id} className="ir-complaint-item">
                    <div className="ir-complaint-top">
                      <div>
                        <Link
                          to={`/student/complaints/${complaint.id}`}
                          className="ir-complaint-title"
                        >
                          #{complaint.id} &middot; {complaint.title}
                        </Link>
                        <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                          <span>Location: {complaint.location}</span>
                          <span>Category: {complaint.categoryName}</span>
                          <span>Department: {complaint.departmentName || 'Unassigned'}</span>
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
