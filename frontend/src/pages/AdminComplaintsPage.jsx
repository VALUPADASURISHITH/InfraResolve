import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getAdminComplaints, getAdminDepartments } from '../api/adminApi.js';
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
  { value: 'REPORTED', label: 'Reported' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'REOPENED', label: 'Reopened' },
];

export function AdminComplaintsPage() {
  const [categories, setCategories] = useState([]);
  const [departments, setDepartments] = useState([]);

  const [statusFilter, setStatusFilter] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [sortOrder, setSortOrder] = useState('newest');

  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const requestIdRef = useRef(0);

  useEffect(() => {
    let active = true;
    async function loadMeta() {
      try {
        const [cats, depts] = await Promise.all([getCategories(), getAdminDepartments()]);
        if (active) {
          setCategories(Array.isArray(cats) ? cats : []);
          setDepartments(Array.isArray(depts) ? depts : []);
        }
      } catch {
        // Metadata errors will be surfaced by main complaint fetch if backend is down
      }
    }
    loadMeta();
    return () => {
      active = false;
    };
  }, []);

  async function loadComplaints(status, categoryId, sort) {
    const reqId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const data = await getAdminComplaints({ status, categoryId, sort });
      if (reqId === requestIdRef.current) {
        setComplaints(Array.isArray(data) ? data : []);
      }
    } catch (err) {
      if (reqId === requestIdRef.current) {
        setError(err.message || 'Unable to load complaints.');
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
        const data = await getAdminComplaints({
          status: statusFilter,
          categoryId: categoryFilter,
          sort: sortOrder,
        });
        if (reqId === requestIdRef.current) {
          setComplaints(Array.isArray(data) ? data : []);
        }
      } catch (err) {
        if (reqId === requestIdRef.current) {
          setError(err.message || 'Unable to load complaints.');
        }
      } finally {
        if (reqId === requestIdRef.current) {
          setLoading(false);
        }
      }
    }
    fetchFiltered();
  }, [statusFilter, categoryFilter, sortOrder]);

  const visibleComplaints = departmentFilter
    ? complaints.filter((c) => String(c.departmentId) === departmentFilter)
    : complaints;

  function handleClear() {
    setStatusFilter('');
    setCategoryFilter('');
    setDepartmentFilter('');
    setSortOrder('newest');
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title="All Complaints"
        subtitle="System-wide complaint monitoring across all departments."
        actions={
          <Button
            variant="secondary"
            size="sm"
            onClick={() => loadComplaints(statusFilter, categoryFilter, sortOrder)}
            disabled={loading}
          >
            Refresh
          </Button>
        }
      />

      <section className="card">
        <div className="ir-filter-bar">
          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-status-filter" className="ir-label">Status</label>
              <select
                id="admin-status-filter"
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

          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-category-filter" className="ir-label">Category</label>
              <select
                id="admin-category-filter"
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

          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-dept-filter" className="ir-label">Department</label>
              <select
                id="admin-dept-filter"
                className="ir-select"
                value={departmentFilter}
                onChange={(e) => setDepartmentFilter(e.target.value)}
              >
                <option value="">All Departments</option>
                {departments.map((dept) => (
                  <option key={dept.id} value={dept.id}>{dept.name}</option>
                ))}
              </select>
            </div>
          </div>

          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-sort-order" className="ir-label">Sort</label>
              <select
                id="admin-sort-order"
                className="ir-select"
                value={sortOrder}
                onChange={(e) => setSortOrder(e.target.value)}
              >
                <option value="newest">Newest First</option>
                <option value="most-voted">Most Voted</option>
              </select>
            </div>
          </div>

          {(statusFilter || categoryFilter || departmentFilter || sortOrder !== 'newest') && (
            <Button variant="secondary" size="md" onClick={handleClear}>
              Clear Filters
            </Button>
          )}
        </div>
      </section>

      {loading && <LoadingSpinner label="Loading all complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load complaints"
          message={error}
          onRetry={() => loadComplaints(statusFilter, categoryFilter, sortOrder)}
        />
      )}

      {!loading && !error && visibleComplaints.length === 0 && (
        <EmptyState
          title="No matching complaints"
          description="No complaints match the current filter selection."
        />
      )}

      {!loading && !error && visibleComplaints.length > 0 && (
        <div className="ir-complaint-list">
          {visibleComplaints.map((c) => (
            <article key={c.id} className="ir-complaint-item">
              <div className="ir-complaint-top">
                <div>
                  <h2 className="ir-complaint-title">
                    #{c.id} &middot; {c.title}
                  </h2>
                  <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                    <span>Reporter: {c.reporterName}</span>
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
                <span><strong>Votes:</strong> {c.voteCount}</span>
                <span><strong>Affected Users:</strong> {c.affectedUserCount}</span>
                <span><strong>Reported:</strong> {formatDateTime(c.createdAt)}</span>
                <span><strong>Expected Resolution:</strong> {formatDateTime(c.expectedResolutionAt)}</span>
              </div>

              <div className="ir-complaint-actions">
                <span className="ir-field-helper">
                  {c.escalatedAt ? `Escalated at ${formatDateTime(c.escalatedAt)}` : 'Not escalated'}
                </span>
                <Link to={`/admin/complaints/${c.id}`}>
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
