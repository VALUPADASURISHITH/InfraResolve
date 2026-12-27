import { useEffect, useRef, useState } from 'react';
import {
  castVote,
  discoverComplaints,
  getCategories,
  removeVote,
} from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

export function DiscoverIssuesPage() {
  const [categories, setCategories] = useState([]);
  const [keyword, setKeyword] = useState('');
  const [location, setLocation] = useState('');
  const [categoryId, setCategoryId] = useState('');

  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [voteError, setVoteError] = useState('');
  const [votingId, setVotingId] = useState(null);

  const searchRequestRef = useRef(0);

  async function runSearch(filters) {
    const reqId = ++searchRequestRef.current;
    setLoading(true);
    setError(null);
    setVoteError('');
    try {
      const data = await discoverComplaints(filters);
      if (reqId === searchRequestRef.current) {
        setResults(Array.isArray(data) ? data : []);
      }
    } catch (err) {
      if (reqId === searchRequestRef.current) {
        setError(err.message || 'Unable to search active complaints.');
      }
    } finally {
      if (reqId === searchRequestRef.current) {
        setLoading(false);
      }
    }
  }

  useEffect(() => {
    let active = true;
    const reqId = ++searchRequestRef.current;

    async function loadInitial() {
      try {
        const [cats, initialResults] = await Promise.all([
          getCategories(),
          discoverComplaints(),
        ]);
        if (active && reqId === searchRequestRef.current) {
          setCategories(Array.isArray(cats) ? cats : []);
          setResults(Array.isArray(initialResults) ? initialResults : []);
          setError(null);
        }
      } catch (err) {
        if (active && reqId === searchRequestRef.current) {
          setError(err.message || 'Unable to load active complaints.');
        }
      } finally {
        if (active && reqId === searchRequestRef.current) {
          setLoading(false);
        }
      }
    }

    loadInitial();
    return () => {
      active = false;
    };
  }, []);

  function handleSearchSubmit(event) {
    event.preventDefault();
    runSearch({ keyword, location, categoryId });
  }

  function handleClearFilters() {
    setKeyword('');
    setLocation('');
    setCategoryId('');
    runSearch({});
  }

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

      setResults((prev) =>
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
      );
    } catch (err) {
      setVoteError(err.message || 'Unable to update vote.');
      if (err.status === 409) {
        await runSearch({ keyword, location, categoryId });
      }
    } finally {
      setVotingId(null);
    }
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title="Discover Issues"
        subtitle="Check active campus complaints before reporting a duplicate. Upvote if you are experiencing the same issue."
      />

      <section className="card">
        <form className="ir-filter-bar" onSubmit={handleSearchSubmit}>
          <div className="ir-filter-item">
            <Input
              id="discover-keyword"
              label="Keyword"
              placeholder="Search title (e.g., Wi-Fi, Fan)"
              value={keyword}
              maxLength={150}
              onChange={(e) => setKeyword(e.target.value)}
            />
          </div>
          <div className="ir-filter-item">
            <Input
              id="discover-location"
              label="Location"
              placeholder="e.g., Hostel Block A"
              value={location}
              maxLength={255}
              onChange={(e) => setLocation(e.target.value)}
            />
          </div>
          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="discover-category" className="ir-label">
                Category
              </label>
              <select
                id="discover-category"
                className="ir-select"
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
              >
                <option value="">All Categories</option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </select>
            </div>
          </div>
          <div className="row-wrap">
            <Button type="submit" variant="primary" size="md">
              Search
            </Button>
            <Button
              type="button"
              variant="secondary"
              size="md"
              onClick={handleClearFilters}
            >
              Clear Filters
            </Button>
          </div>
        </form>
      </section>

      {voteError && <ErrorMessage title="Vote action failed" message={voteError} />}

      {loading && <LoadingSpinner label="Searching active complaints..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to search issues"
          message={error}
          onRetry={() => runSearch({ keyword, location, categoryId })}
        />
      )}

      {!loading && !error && results.length === 0 && (
        <EmptyState
          title="No matching active issues"
          description="No active complaints match your current search filters."
        />
      )}

      {!loading && !error && results.length > 0 && (
        <div className="ir-complaint-list">
          {results.map((item) => (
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

                {item.reportedByMe ? (
                  <span className="ir-pill-neutral">Your Complaint</span>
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
    </div>
  );
}
