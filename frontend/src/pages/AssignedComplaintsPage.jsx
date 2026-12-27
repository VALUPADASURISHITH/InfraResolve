import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getDepartmentComplaints } from '../api/departmentApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

const STATUS_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'REOPENED', label: 'Reopened' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'REPORTED', label: 'Reported' },
];

export function AssignedComplaintsPage() {
  const [statusFilter, setStatusFilter] = useState('');
  const [sortOrder, setSortOrder] = useState('newest');
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const requestIdRef = useRef(0);

  async function loadComplaints(status, sort) {
    const reqId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const data = await getDepartmentComplaints({ status, sort });
      if (reqId === requestIdRef.current) {
        setComplaints(Array.isArray(data) ? data : []);
      }
    } catch (err) {
      if (reqId === requestIdRef.current) {
        setError(err.message || 'Unable to load assigned complaints.');
      }
    } finally {
      if (reqId === requestIdRef.current) {
        setLoading(false);
      }
    }
  }

  useEffect(() => {
    const reqId = ++requestIdRef.current;
    async function fetchList() {
      setLoading(true);
      setError(null);
      try {
        const data = await getDepartmentComplaints({
          status: statusFilter,
          sort: sortOrder,
        });
        if (reqId === requestIdRef.current) {
          setComplaints(Array.isArray(data) ? data : []);
        }
      } catch (err) {
        if (reqId === requestIdRef.current) {
          setError(err.message || 'Unable to load assigned complaints.');
        }
      } finally {
        if (reqId === requestIdRef.current) {
          setLoading(false);
        }
      }
    }
    fetchList();
  }, [statusFilter, sortOrder]);

  return (
    <div className="stack-lg">
      <PageHeader
        title="Assigned Complaints"
        subtitle="Manage complaints routed to your department."
        actions={
          <Button
            variant="secondary"
            size="sm"
            onClick={() => loadComplaints(statusFilter, sortOrder)}
            disabled={loading}
          >
            Refresh
          </Button>
        }
      />

      <section className="card">
        <div className="ir-filter-bar">
          <div className="ir-filter-item" style={{ maxWidth: '240px' }}>
            <div className="ir-field">
              <label htmlFor="dept-status-filter" className="ir-label">
                Filter by Status
              </label>
              <select
                id="dept-status-filter"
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
          </div>

          <div className="ir-filter-item" style={{ maxWidth: '220px' }}>
            <div className="ir-field">
              <label htmlFor="dept-sort-order" className="ir-label">
                Sort Order
              </label>
              <select
                id="dept-sort-order"
                className="ir-select"
                value={sortOrder}
                onChange={(e) => setSortOrder(e.target.value)}
              >
                <option value="newest">Newest First</option>
                <option value="most-voted">Most Voted</option>
              </select>
            </div>
          </div>

          {statusFilter && (
            <Button
              variant="secondary"
              size="md"
              onClick={() => setStatusFilter('')}
            >
              Clear Filter
            </Button>
          )}
        </div>
      </section>

      {loading && <LoadingSpinner label="Loading assigned complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load assigned complaints"
          message={error}
          onRetry={() => loadComplaints(statusFilter, sortOrder)}
        />
      )}

      {!loading && !error && complaints.length === 0 && (
        <EmptyState
          title="No assigned complaints found"
          description={
            statusFilter
              ? 'No department complaints match the selected status filter.'
              : 'There are currently no complaints assigned to your department.'
          }
          action={
            statusFilter ? (
              <Button variant="secondary" size="sm" onClick={() => setStatusFilter('')}>
                Show All Statuses
              </Button>
            ) : null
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
                    <span>Priority: {c.priority}</span>
                    <span>Reported: {formatDateTime(c.createdAt)}</span>
                  </div>
                </div>
                <div className="row-wrap">
                  <StatusBadge status={c.status} />
                  <EscalatedBadge escalatedAt={c.escalatedAt} />
                </div>
              </div>

              <div className="ir-complaint-meta">
                <span><strong>Same Issue Votes:</strong> {c.voteCount}</span>
                <span><strong>Affected Users:</strong> {c.affectedUserCount}</span>
                <span>
                  <strong>Expected Resolution:</strong>{' '}
                  {formatDateTime(c.expectedResolutionAt)}
                </span>
              </div>

              <div className="ir-complaint-actions">
                <span className="ir-field-helper">
                  {c.escalatedAt
                    ? `Escalated at ${formatDateTime(c.escalatedAt)}`
                    : 'Standard queue'}
                </span>
                <Link to={`/department/complaints/${c.id}`}>
                  <Button variant="primary" size="sm">View Details</Button>
                </Link>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
