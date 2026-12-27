import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  getAdminComplaints,
  getAdminDepartments,
  getAdminUsers,
  getEscalatedComplaints,
} from '../api/adminApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { useAuth } from '../context/useAuth.js';
import { formatDateTime } from '../utils/statusConfig.js';

const ACTIVE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

export function AdminDashboardPage() {
  const { user } = useAuth();
  const [complaints, setComplaints] = useState([]);
  const [escalatedComplaints, setEscalatedComplaints] = useState([]);
  const [users, setUsers] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  async function loadDashboard() {
    setLoading(true);
    setError(null);
    try {
      const [allComplaints, escalated, allUsers, allDepts] = await Promise.all([
        getAdminComplaints({ sort: 'newest' }),
        getEscalatedComplaints(),
        getAdminUsers(),
        getAdminDepartments(),
      ]);
      setComplaints(Array.isArray(allComplaints) ? allComplaints : []);
      setEscalatedComplaints(Array.isArray(escalated) ? escalated : []);
      setUsers(Array.isArray(allUsers) ? allUsers : []);
      setDepartments(Array.isArray(allDepts) ? allDepts : []);
    } catch (err) {
      setError(err.message || 'Unable to load administrator dashboard.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchAll() {
      try {
        const [allComplaints, escalated, allUsers, allDepts] = await Promise.all([
          getAdminComplaints({ sort: 'newest' }),
          getEscalatedComplaints(),
          getAdminUsers(),
          getAdminDepartments(),
        ]);
        if (active) {
          setComplaints(Array.isArray(allComplaints) ? allComplaints : []);
          setEscalatedComplaints(Array.isArray(escalated) ? escalated : []);
          setUsers(Array.isArray(allUsers) ? allUsers : []);
          setDepartments(Array.isArray(allDepts) ? allDepts : []);
          setError(null);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load administrator dashboard.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    fetchAll();
    return () => {
      active = false;
    };
  }, []);

  const totalComplaints = complaints.length;
  const activeComplaints = complaints.filter((c) => ACTIVE_STATUSES.has(c.status)).length;
  const awaitingAck = complaints.filter((c) => c.status === 'ASSIGNED').length;
  const inProgress = complaints.filter((c) => c.status === 'IN_PROGRESS').length;
  const awaitingConfirm = complaints.filter((c) => c.status === 'RESOLVED').length;
  const closedCount = complaints.filter((c) => c.status === 'CLOSED').length;
  const reopenedCount = complaints.filter((c) => c.status === 'REOPENED').length;
  const activeEscalated = escalatedComplaints.filter((c) =>
    ACTIVE_STATUSES.has(c.status),
  ).length;
  const historicalEscalated = escalatedComplaints.length;

  const totalUsers = users.length;
  const activeUsers = users.filter((u) => u.active).length;
  const inactiveUsers = users.filter((u) => !u.active).length;
  const departmentOfficials = users.filter((u) => u.role === 'DEPARTMENT_OFFICIAL').length;

  const recentComplaints = complaints.slice(0, 5);

  const departmentSummary = departments.map((dept) => {
    const deptItems = complaints.filter((c) => c.departmentId === dept.id);
    return {
      id: dept.id,
      name: dept.name,
      total: deptItems.length,
      awaitingAck: deptItems.filter((c) => c.status === 'ASSIGNED').length,
      inProgress: deptItems.filter((c) => c.status === 'IN_PROGRESS').length,
      resolved: deptItems.filter((c) => c.status === 'RESOLVED').length,
      closed: deptItems.filter((c) => c.status === 'CLOSED').length,
      activeEscalated: deptItems.filter(
        (c) => Boolean(c.escalatedAt) && ACTIVE_STATUSES.has(c.status),
      ).length,
    };
  });

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Welcome, ${user.name}`}
        subtitle="System-wide complaint monitoring, escalations, and user management."
        actions={
          <div className="row-wrap">
            <Link to="/admin/complaints">
              <Button variant="primary" size="sm">All Complaints</Button>
            </Link>
            <Link to="/admin/escalated-complaints">
              <Button variant="secondary" size="sm">Escalated</Button>
            </Link>
            <Link to="/admin/users">
              <Button variant="secondary" size="sm">User Management</Button>
            </Link>
          </div>
        }
      />

      {loading && <LoadingSpinner label="Loading system overview..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load administrator dashboard"
          message={error}
          onRetry={loadDashboard}
        />
      )}

      {!loading && !error && (
        <>
          <section className="ir-stats-grid" aria-label="Complaint statistics">
            <div className="ir-stat-card">
              <p className="ir-stat-label">Total Complaints</p>
              <p className="ir-stat-value">{totalComplaints}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Active Complaints</p>
              <p className="ir-stat-value">{activeComplaints}</p>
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
              <p className="ir-stat-label">Awaiting Confirmation</p>
              <p className="ir-stat-value">{awaitingConfirm}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Closed</p>
              <p className="ir-stat-value">{closedCount}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Reopened</p>
              <p className="ir-stat-value">{reopenedCount}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Escalated (Active / Historical)</p>
              <p className="ir-stat-value">{activeEscalated} / {historicalEscalated}</p>
            </div>
          </section>

          <section className="ir-stats-grid" aria-label="User statistics">
            <div className="ir-stat-card">
              <p className="ir-stat-label">Total Users</p>
              <p className="ir-stat-value">{totalUsers}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Active Users</p>
              <p className="ir-stat-value">{activeUsers}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Inactive Users</p>
              <p className="ir-stat-value">{inactiveUsers}</p>
            </div>
            <div className="ir-stat-card">
              <p className="ir-stat-label">Department Officials</p>
              <p className="ir-stat-value">{departmentOfficials}</p>
            </div>
          </section>

          <section className="card stack-md">
            <div>
              <h2 className="card-title">Department-Wise Complaint Summary</h2>
              <p className="card-subtitle" style={{ marginBottom: 0 }}>
                Live distribution across active departments.
              </p>
            </div>
            {departmentSummary.length === 0 ? (
              <EmptyState title="No departments found" description="No active departments are configured." />
            ) : (
              <div className="ir-table-wrap">
                <table className="ir-table">
                  <thead>
                    <tr>
                      <th>Department</th>
                      <th>Total</th>
                      <th>Awaiting Ack</th>
                      <th>In Progress</th>
                      <th>Resolved</th>
                      <th>Closed</th>
                      <th>Active Escalated</th>
                    </tr>
                  </thead>
                  <tbody>
                    {departmentSummary.map((row) => (
                      <tr key={row.id}>
                        <td><strong>{row.name}</strong></td>
                        <td>{row.total}</td>
                        <td>{row.awaitingAck}</td>
                        <td>{row.inProgress}</td>
                        <td>{row.resolved}</td>
                        <td>{row.closed}</td>
                        <td>{row.activeEscalated}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="card stack-md">
            <div className="ir-complaint-top">
              <div>
                <h2 className="card-title">Recent Complaints</h2>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  Newest infrastructure complaints across all departments.
                </p>
              </div>
              {complaints.length > 0 && (
                <Link to="/admin/complaints">
                  <Button variant="ghost" size="sm">View All</Button>
                </Link>
              )}
            </div>

            {recentComplaints.length === 0 ? (
              <EmptyState title="No complaints yet" description="No complaints have been reported in the system." />
            ) : (
              <div className="ir-complaint-list">
                {recentComplaints.map((c) => (
                  <article key={c.id} className="ir-complaint-item">
                    <div className="ir-complaint-top">
                      <div>
                        <Link to={`/admin/complaints/${c.id}`} className="ir-complaint-title">
                          #{c.id} &middot; {c.title}
                        </Link>
                        <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                          <span>Reporter: {c.reporterName}</span>
                          <span>Department: {c.departmentName || 'Unassigned'}</span>
                          <span>Votes: {c.voteCount}</span>
                          <span>Reported: {formatDateTime(c.createdAt)}</span>
                        </div>
                      </div>
                      <div className="row-wrap">
                        <StatusBadge status={c.status} />
                        <EscalatedBadge escalatedAt={c.escalatedAt} />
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
