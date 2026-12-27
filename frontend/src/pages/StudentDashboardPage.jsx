import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  castVote,
  discoverComplaints,
  getMyComplaints,
  removeVote,
} from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ComplaintProgress } from '../components/ComplaintProgress.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { StatCard } from '../components/StatCard.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { useAuth } from '../context/useAuth.js';
import { formatDateTime } from '../utils/statusConfig.js';

const ACTIVE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

function sortTrending(items) {
  return [...items]
    .sort((a, b) => {
      if ((b.voteCount || 0) !== (a.voteCount || 0)) {
        return (b.voteCount || 0) - (a.voteCount || 0);
      }
      const timeDiff = new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
      if (timeDiff !== 0) {
        return timeDiff;
      }
      return b.id - a.id;
    })
    .slice(0, 5);
}

export function StudentDashboardPage() {
  const { user } = useAuth();
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [trending, setTrending] = useState([]);
  const [trendingLoading, setTrendingLoading] = useState(true);
  const [trendingError, setTrendingError] = useState(null);
  const [voteError, setVoteError] = useState('');
  const [votingId, setVotingId] = useState(null);

  async function loadTrending() {
    setTrendingLoading(true);
    setTrendingError(null);
    setVoteError('');
    try {
      const data = await discoverComplaints();
      const list = Array.isArray(data) ? data : [];
      setTrending(sortTrending(list));
    } catch (err) {
      setTrendingError(err.message || 'Unable to load trending campus issues.');
    } finally {
      setTrendingLoading(false);
    }
  }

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
      const [myResult, discoverResult] = await Promise.allSettled([
        getMyComplaints(),
        discoverComplaints(),
      ]);

      if (!active) {
        return;
      }

      if (myResult.status === 'fulfilled') {
        setComplaints(Array.isArray(myResult.value) ? myResult.value : []);
        setError(null);
      } else {
        setError(myResult.reason?.message || 'Unable to load your complaint summary.');
      }
      setLoading(false);

      if (discoverResult.status === 'fulfilled') {
        const list = Array.isArray(discoverResult.value) ? discoverResult.value : [];
        setTrending(sortTrending(list));
        setTrendingError(null);
      } else {
        setTrendingError(
          discoverResult.reason?.message || 'Unable to load trending campus issues.',
        );
      }
      setTrendingLoading(false);
    }
    fetchInitial();
    return () => {
      active = false;
    };
  }, []);

  async function handleToggleVote(complaint) {
    if (votingId !== null || complaint.reportedByMe) {
      return;
    }

    setVoteError('');
    setVotingId(complaint.id);
    try {
      const updated = complaint.votedByMe
        ? await removeVote(complaint.id)
        : await castVote(complaint.id);

      setTrending((prev) =>
        sortTrending(
          prev.map((item) =>
            item.id === complaint.id
              ? {
                  ...item,
                  voteCount: updated.voteCount,
                  affectedUserCount: updated.affectedUserCount,
                  votedByMe: updated.votedByMe,
                }
              : item,
          ),
        ),
      );
    } catch (err) {
      setVoteError(err.message || 'Unable to update vote.');
      if (err.status === 409) {
        await loadTrending();
      }
    } finally {
      setVotingId(null);
    }
  }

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
            <StatCard
              label="Total Complaints"
              value={totalCount}
              icon="total"
              tone="navy"
              to="/student/my-complaints"
            />
            <StatCard
              label="Active Complaints"
              value={activeCount}
              icon="active"
              tone="blue"
              to="/student/my-complaints?status=ACTIVE"
            />
            <StatCard
              label="Awaiting Confirmation"
              value={awaitingCount}
              icon="clock"
              tone="amber"
              to="/student/my-complaints?status=RESOLVED"
            />
            <StatCard
              label="Closed Complaints"
              value={closedCount}
              icon="closed"
              tone="green"
              to="/student/my-complaints?status=CLOSED"
            />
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
                    {complaint.status !== 'CLOSED' && (
                      <ComplaintProgress status={complaint.status} compact />
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          <section className="card stack-md">
            <div className="ir-complaint-top">
              <div>
                <h2 className="card-title">Trending Issues on Campus</h2>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  Top active issues from recent discovery results, ordered by Same Issue votes.
                </p>
              </div>
              <Link to="/student/discover">
                <Button variant="ghost" size="sm">View All</Button>
              </Link>
            </div>

            {voteError && <ErrorMessage title="Vote error" message={voteError} />}

            {trendingLoading && <LoadingSpinner label="Loading trending issues..." />}

            {!trendingLoading && trendingError && (
              <ErrorMessage
                title="Unable to load trending issues"
                message={trendingError}
                onRetry={loadTrending}
              />
            )}

            {!trendingLoading && !trendingError && trending.length === 0 && (
              <EmptyState
                title="No active campus issues"
                description="There are currently no active issues open for Same Issue voting."
                action={
                  <Link to="/student/report-issue">
                    <Button variant="primary" size="sm">Report Issue</Button>
                  </Link>
                }
              />
            )}

            {!trendingLoading && !trendingError && trending.length > 0 && (
              <div className="ir-complaint-list">
                {trending.map((item) => (
                  <article key={item.id} className="ir-complaint-item">
                    <div className="ir-complaint-top">
                      <div>
                        <h3 className="ir-complaint-title">
                          #{item.id} &middot; {item.title}
                        </h3>
                        <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                          <span>Location: {item.location}</span>
                          <span>Category: {item.categoryName}</span>
                          <span>Department: {item.departmentName || 'Unassigned'}</span>
                          <span>Reported: {formatDateTime(item.createdAt)}</span>
                        </div>
                      </div>
                      <StatusBadge status={item.status} />
                    </div>

                    <div className="ir-complaint-actions">
                      <span className="ir-pill-neutral">
                        Same Issue Votes: {item.voteCount}
                      </span>

                      {item.reportedByMe ? (
                        <span className="ir-field-helper">Reported by you</span>
                      ) : (
                        <Button
                          variant={item.votedByMe ? 'secondary' : 'primary'}
                          size="sm"
                          loading={votingId === item.id}
                          disabled={votingId !== null && votingId !== item.id}
                          onClick={() => handleToggleVote(item)}
                        >
                          {item.votedByMe ? 'Remove Vote' : 'Same Issue'}
                        </Button>
                      )}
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
