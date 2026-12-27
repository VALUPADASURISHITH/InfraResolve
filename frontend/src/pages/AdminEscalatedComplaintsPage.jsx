import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getEscalatedComplaints } from '../api/adminApi.js';
import { getCategories } from '../api/complaintApi.js';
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

export function AdminEscalatedComplaintsPage() {
  const [categories, setCategories] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');

  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const requestIdRef = useRef(0);

  useEffect(() => {
    let active = true;
    async function loadCategories() {
      try {
        const cats = await getCategories();
        if (active) {
          setCategories(Array.isArray(cats) ? cats : []);
        }
      } catch {
        // Ignore secondary metadata failure
      }
    }
    loadCategories();
    return () => {
      active = false;
    };
  }, []);

  async function loadEscalated(status, categoryId) {
    const reqId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const data = await getEscalatedComplaints({ status, categoryId });
      if (reqId === requestIdRef.current) {
        setComplaints(Array.isArray(data) ? data : []);
      }
    } catch (err) {
      if (reqId === requestIdRef.current) {
        setError(err.message || 'Unable to load escalated complaints.');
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
        const data = await getEscalatedComplaints({
          status: statusFilter,
          categoryId: categoryFilter,
        });
        if (reqId === requestIdRef.current) {
          setComplaints(Array.isArray(data) ? data : []);
        }
      } catch (err) {
        if (reqId === requestIdRef.current) {
          setError(err.message || 'Unable to load escalated complaints.');
        }
      } finally {
        if (reqId === requestIdRef.current) {
          setLoading(false);
        }
      }
    }
    fetchFiltered();
  }, [statusFilter, categoryFilter]);

  return (
    <div className="stack-lg">
      <PageHeader
        title="Escalated Complaints"
        subtitle="Complaints automatically flagged after 48 hours without an official department response."
        actions={
          <Button
            variant="secondary"
            size="sm"
            onClick={() => loadEscalated(statusFilter, categoryFilter)}
            disabled={loading}
          >
            Refresh
          </Button>
        }
      />

      <div className="ir-info-banner" role="note">
        Escalation is a separate oversight flag, not a complaint lifecycle status. Escalated complaints remain assigned to their department and may subsequently move to In Progress, Resolved, or Closed.
      </div>

      <section className="card">
        <div className="ir-filter-bar">
          <div className="ir-filter-item" style={{ maxWidth: '240px' }}>
            <div className="ir-field">
              <label htmlFor="esc-status-filter" className="ir-label">Status</label>
              <select
                id="esc-status-filter"
                className="ir-select"
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
              >
                {STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value || 'ALL'} value={opt.value}>{opt.label}</option>
                ))}
              </select>
            </div>
          </div>

          <div className="ir-filter-item" style={{ maxWidth: '240px' }}>
            <div className="ir-field">
              <label htmlFor="esc-category-filter" className="ir-label">Category</label>
              <select
                id="esc-category-filter"
                className="ir-select"
                value={categoryFilter}
                onChange={(e) => setCategoryFilter(e.target.value)}
              >
                <option value="">All Categories</option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>{cat.name}</option>
                ))}
              </select>
            </div>
          </div>

          {(statusFilter || categoryFilter) && (
            <Button
              variant="secondary"
              size="md"
              onClick={() => {
                setStatusFilter('');
                setCategoryFilter('');
              }}
            >
              Clear Filters
            </Button>
          )}
        </div>
      </section>

      {loading && <LoadingSpinner label="Loading escalated complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load escalated complaints"
          message={error}
          onRetry={() => loadEscalated(statusFilter, categoryFilter)}
        />
      )}

      {!loading && !error && complaints.length === 0 && (
        <EmptyState
          title="No escalated complaints"
          description="No complaints have been escalated under the 48-hour response rule matching your filters."
        />
      )}

      {!loading && !error && complaints.length > 0 && (
        <div className="ir-complaint-list">
          {complaints.map((c) => {
            const needsAttention =
              (c.status === 'REPORTED' || c.status === 'ASSIGNED') && !c.firstResponseAt;

            return (
              <article key={c.id} className="ir-complaint-item">
                <div className="ir-complaint-top">
                  <div>
                    <h2 className="ir-complaint-title">
                      #{c.id} &middot; {c.title}
                    </h2>
                    <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                      <span>Reporter: {c.reporterName}</span>
                      <span>Department: {c.departmentName || 'Unassigned'}</span>
                      <span>Location: {c.location}</span>
                    </div>
                  </div>
                  <div className="row-wrap">
                    <StatusBadge status={c.status} />
                    <EscalatedBadge escalatedAt={c.escalatedAt} />
                  </div>
                </div>

                <div className="ir-complaint-meta">
                  <span><strong>Reported:</strong> {formatDateTime(c.createdAt)}</span>
                  <span><strong>Escalated:</strong> {formatDateTime(c.escalatedAt)}</span>
                  <span><strong>First Response:</strong> {formatDateTime(c.firstResponseAt)}</span>
                  <span><strong>Expected Resolution:</strong> {formatDateTime(c.expectedResolutionAt)}</span>
                  <span><strong>Votes:</strong> {c.voteCount} ({c.affectedUserCount} affected)</span>
                </div>

                <div className="ir-complaint-actions">
                  <span className="ir-pill-neutral">
                    {needsAttention
                      ? 'Still awaiting initial official response'
                      : 'Historical escalation (department responded)'}
                  </span>
                  <Link to={`/admin/complaints/${c.id}`}>
                    <Button variant="secondary" size="sm">View Details</Button>
                  </Link>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
