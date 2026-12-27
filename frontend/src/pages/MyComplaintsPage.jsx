import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMyComplaints } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

const STATUS_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'REPORTED', label: 'Reported' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'REOPENED', label: 'Reopened' },
];

export function MyComplaintsPage() {
  const [statusFilter, setStatusFilter] = useState('');
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const requestIdRef = useRef(0);

  async function loadComplaints(selectedStatus) {
    const reqId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const data = await getMyComplaints(selectedStatus);
      if (reqId === requestIdRef.current) {
        setComplaints(Array.isArray(data) ? data : []);
      }
    } catch (err) {
      if (reqId === requestIdRef.current) {
        setError(err.message || 'Unable to load your complaints.');
      }
    } finally {
      if (reqId === requestIdRef.current) {
        setLoading(false);
      }
    }
  }

  useEffect(() => {
    const reqId = ++requestIdRef.current;
    async function fetchFiltered() {
      setLoading(true);
      setError(null);
      try {
        const data = await getMyComplaints(statusFilter);
        if (reqId === requestIdRef.current) {
          setComplaints(Array.isArray(data) ? data : []);
        }
      } catch (err) {
        if (reqId === requestIdRef.current) {
          setError(err.message || 'Unable to load your complaints.');
        }
      } finally {
        if (reqId === requestIdRef.current) {
          setLoading(false);
        }
      }
    }
    fetchFiltered();
  }, [statusFilter]);

  return (
    <div className="stack-lg">
      <PageHeader
        title="My Complaints"
        subtitle="Complaints you have reported, sorted newest first."
        actions={
          <Link to="/student/report-issue">
            <Button variant="primary" size="sm">Report Issue</Button>
          </Link>
        }
      />

      <section className="card">
        <div className="ir-filter-bar">
          <div className="ir-field" style={{ maxWidth: '240px', width: '100%' }}>
            <label htmlFor="my-status-filter" className="ir-label">
              Filter by Status
            </label>
            <select
              id="my-status-filter"
              className="ir-select"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              {STATUS_OPTIONS.map((opt) => (
                <option key={opt.value || 'ALL'} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>
          {statusFilter && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setStatusFilter('')}
            >
              Clear Filter
            </Button>
          )}
        </div>
      </section>

      {loading && <LoadingSpinner label="Loading your complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load complaints"
          message={error}
          onRetry={() => loadComplaints(statusFilter)}
        />
      )}

      {!loading && !error && complaints.length === 0 && (
        <EmptyState
          title="No complaints found"
          description={
            statusFilter
              ? 'No complaints match the selected status filter.'
              : 'You have not reported any infrastructure issues yet.'
          }
          action={
            statusFilter ? (
              <Button variant="secondary" size="sm" onClick={() => setStatusFilter('')}>
                Show All Complaints
              </Button>
            ) : (
              <Link to="/student/report-issue">
                <Button variant="primary" size="sm">Report Issue</Button>
              </Link>
            )
          }
        />
      )}

      {!loading && !error && complaints.length > 0 && (
        <div className="ir-complaint-list">
          {complaints.map((c) => (
            <article key={c.id} className="ir-complaint-item">
              <div className="ir-complaint-top">
                <div>
                  <h2 className="ir-complaint-title">
                    #{c.id} &middot; {c.title}
                  </h2>
                  <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                    <span>Location: {c.location}</span>
                    <span>Category: {c.categoryName}</span>
                    <span>Department: {c.departmentName || 'Unassigned'}</span>
                    <span>Priority: {c.priority}</span>
                  </div>
                </div>
                <div className="row-wrap">
                  <StatusBadge status={c.status} />
                  <EscalatedBadge escalatedAt={c.escalatedAt} />
                </div>
              </div>

              <div className="ir-complaint-meta">
                <span>Votes: {c.voteCount}</span>
                <span>Affected Users: {c.affectedUserCount}</span>
                <span>Reported: {formatDateTime(c.createdAt)}</span>
                {c.expectedResolutionAt && (
                  <span>Expected Resolution: {formatDateTime(c.expectedResolutionAt)}</span>
                )}
              </div>

              <div className="ir-complaint-actions">
                <span className="ir-field-helper">
                  {c.escalatedAt
                    ? `Escalated at ${formatDateTime(c.escalatedAt)}`
                    : 'Standard tracking'}
                </span>
                <Link to={`/student/complaints/${c.id}`}>
                  <Button variant="secondary" size="sm">View Details</Button>
                </Link>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
