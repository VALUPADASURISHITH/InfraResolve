import { useEffect, useState } from 'react';
import { getVotedComplaints, removeVote } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

const REMOVABLE_STATUSES = new Set(['REPORTED', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED']);

export function VotedIssuesPage() {
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [actionError, setActionError] = useState('');
  const [removingId, setRemovingId] = useState(null);

  async function loadVoted() {
    setLoading(true);
    setError(null);
    setActionError('');
    try {
      const data = await getVotedComplaints();
      setComplaints(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Unable to load your voted complaints.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchVoted() {
      try {
        const data = await getVotedComplaints();
        if (active) {
          setComplaints(Array.isArray(data) ? data : []);
          setError(null);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load your voted complaints.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    fetchVoted();
    return () => {
      active = false;
    };
  }, []);

  async function handleRemoveVote(complaintId) {
    if (removingId !== null) {
      return;
    }

    setActionError('');
    setRemovingId(complaintId);
    try {
      await removeVote(complaintId);
      setComplaints((prev) => prev.filter((item) => item.id !== complaintId));
    } catch (err) {
      setActionError(err.message || 'Unable to remove vote.');
      if (err.status === 409) {
        await loadVoted();
      }
    } finally {
      setRemovingId(null);
    }
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title="Voted Issues"
        subtitle="Complaints you supported using Same Issue voting, including historical resolved and closed items."
      />

      {actionError && <ErrorMessage title="Vote removal failed" message={actionError} />}

      {loading && <LoadingSpinner label="Loading voted issues..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load voted issues"
          message={error}
          onRetry={loadVoted}
        />
      )}

      {!loading && !error && complaints.length === 0 && (
        <EmptyState
          title="No voted issues"
          description="You have not supported any existing complaints with Same Issue votes yet."
        />
      )}

      {!loading && !error && complaints.length > 0 && (
        <div className="ir-complaint-list">
          {complaints.map((item) => {
            const canRemove = REMOVABLE_STATUSES.has(item.status);
            return (
              <article key={item.id} className="ir-complaint-item">
                <div className="ir-complaint-top">
                  <div>
                    <h2 className="ir-complaint-title">{item.title}</h2>
                    <div className="ir-complaint-meta" style={{ marginTop: '4px' }}>
                      <span>Location: {item.location}</span>
                      <span>Category: {item.categoryName}</span>
                      <span>Department: {item.departmentName || 'Unassigned'}</span>
                      <span>Priority: {item.priority}</span>
                      <span>Reported: {formatDateTime(item.createdAt)}</span>
                    </div>
                  </div>
                  <StatusBadge status={item.status} />
                </div>

                <div className="ir-complaint-actions">
                  <div className="ir-complaint-meta">
                    <span><strong>Same Issue Votes:</strong> {item.voteCount}</span>
                    <span><strong>Affected Users:</strong> {item.affectedUserCount}</span>
                  </div>

                  {canRemove ? (
                    <Button
                      variant="secondary"
                      size="sm"
                      loading={removingId === item.id}
                      disabled={removingId !== null && removingId !== item.id}
                      onClick={() => handleRemoveVote(item.id)}
                    >
                      Remove Vote
                    </Button>
                  ) : (
                    <span className="ir-pill-neutral">
                      Historical vote preserved ({item.status})
                    </span>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
