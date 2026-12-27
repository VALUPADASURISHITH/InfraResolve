import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getMyComplaints } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ComplaintProgress } from '../components/ComplaintProgress.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

const ACTIVE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

const STATUS_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active (All Open)' },
  { value: 'REPORTED', label: 'Reported' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'REOPENED', label: 'Reopened' },
];

const VALID_STATUS_VALUES = new Set(STATUS_OPTIONS.map((opt) => opt.value));

export function MyComplaintsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const rawParam = searchParams.get('status') || '';
  const statusFilter = VALID_STATUS_VALUES.has(rawParam) ? rawParam : '';

  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const requestIdRef = useRef(0);

  async function loadComplaints(selectedStatus) {
    const reqId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const apiStatus = selectedStatus === 'ACTIVE' ? '' : selectedStatus;
      const data = await getMyComplaints(apiStatus);
      const list = Array.isArray(data) ? data : [];
      const filtered =
        selectedStatus === 'ACTIVE'
          ? list.filter((item) => ACTIVE_STATUSES.has(item.status))
          : list;
      if (reqId === requestIdRef.current) {
        setComplaints(filtered);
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
        const apiStatus = statusFilter === 'ACTIVE' ? '' : statusFilter;
        const data = await getMyComplaints(apiStatus);
        const list = Array.isArray(data) ? data : [];
        const filtered =
          statusFilter === 'ACTIVE'
            ? list.filter((item) => ACTIVE_STATUSES.has(item.status))
            : list;
        if (reqId === requestIdRef.current) {
          setComplaints(filtered);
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

  function handleStatusChange(nextStatus) {
    if (nextStatus) {
      setSearchParams({ status: nextStatus });
    } else {
      setSearchParams({});
    }
  }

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
              onChange={(e) => handleStatusChange(e.target.value)}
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
              onClick={() => handleStatusChange('')}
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
              : 'You have not submitted any complaints yet.'
          }
          action={
            statusFilter ? (
              <Button variant="secondary" size="sm" onClick={() => handleStatusChange('')}>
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

              {c.status !== 'CLOSED' && <ComplaintProgress status={c.status} compact />}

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
