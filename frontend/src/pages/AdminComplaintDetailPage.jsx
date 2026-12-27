import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getComplaintById, getComplaintHistory } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ComplaintEvidence } from '../components/ComplaintEvidence.jsx';
import { ComplaintHistory } from '../components/ComplaintHistory.jsx';
import { ComplaintProgress } from '../components/ComplaintProgress.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

export function AdminComplaintDetailPage() {
  const { id } = useParams();
  const [complaint, setComplaint] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState(null);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const data = await getComplaintHistory(id);
      setHistory(Array.isArray(data) ? data : []);
    } catch (err) {
      setHistoryError(err.message || 'Unable to load complaint history.');
    } finally {
      setHistoryLoading(false);
    }
  }, [id]);

  async function loadDetail() {
    setLoading(true);
    setError(null);
    try {
      const data = await getComplaintById(id);
      setComplaint(data);
    } catch (err) {
      setError(err.message || 'Unable to load complaint details.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchDetail() {
      setLoading(true);
      setError(null);
      setHistoryLoading(true);
      setHistoryError(null);
      const [detailResult, historyResult] = await Promise.allSettled([
        getComplaintById(id),
        getComplaintHistory(id),
      ]);
      if (!active) {
        return;
      }
      if (detailResult.status === 'fulfilled') {
        setComplaint(detailResult.value);
      } else {
        setError(detailResult.reason?.message || 'Unable to load complaint details.');
      }
      setLoading(false);

      if (historyResult.status === 'fulfilled') {
        setHistory(Array.isArray(historyResult.value) ? historyResult.value : []);
      } else {
        setHistoryError(historyResult.reason?.message || 'Unable to load complaint history.');
      }
      setHistoryLoading(false);
    }
    fetchDetail();
    return () => {
      active = false;
    };
  }, [id]);

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Admin Complaint View #${id}`}
        subtitle="Read-only administrative oversight."
        actions={
          <div className="row-wrap">
            <Link to="/admin/complaints">
              <Button variant="secondary" size="sm">All Complaints</Button>
            </Link>
            <Link to="/admin/escalated-complaints">
              <Button variant="secondary" size="sm">Escalated</Button>
            </Link>
          </div>
        }
      />

      {loading && <LoadingSpinner label="Loading complaint details..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load complaint"
          message={error}
          onRetry={loadDetail}
        />
      )}

      {!loading && !error && complaint && (
        <div className="stack-md">
          <section className="card stack-md">
            <div className="ir-complaint-top">
              <h2 className="ir-complaint-title">{complaint.title}</h2>
              <div className="row-wrap">
                <StatusBadge status={complaint.status} />
                <EscalatedBadge escalatedAt={complaint.escalatedAt} />
              </div>
            </div>

            <p>{complaint.description}</p>

            <ComplaintProgress status={complaint.status} />

            <div className="ir-detail-grid">
              <div>
                <p className="ir-detail-label">Reporter</p>
                <p className="ir-detail-value">{complaint.reporterName}</p>
              </div>
              <div>
                <p className="ir-detail-label">Location</p>
                <p className="ir-detail-value">{complaint.location}</p>
              </div>
              <div>
                <p className="ir-detail-label">Category</p>
                <p className="ir-detail-value">{complaint.categoryName}</p>
              </div>
              <div>
                <p className="ir-detail-label">Assigned Department</p>
                <p className="ir-detail-value">{complaint.departmentName || 'Unassigned'}</p>
              </div>
              <div>
                <p className="ir-detail-label">Priority</p>
                <p className="ir-detail-value">{complaint.priority}</p>
              </div>
              <div>
                <p className="ir-detail-label">Same Issue Votes</p>
                <p className="ir-detail-value">
                  {complaint.voteCount} ({complaint.affectedUserCount} affected users)
                </p>
              </div>
              <div>
                <p className="ir-detail-label">Reported At</p>
                <p className="ir-detail-value">{formatDateTime(complaint.createdAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">Last Updated</p>
                <p className="ir-detail-value">{formatDateTime(complaint.updatedAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">First Official Response</p>
                <p className="ir-detail-value">{formatDateTime(complaint.firstResponseAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">Expected Resolution</p>
                <p className="ir-detail-value">{formatDateTime(complaint.expectedResolutionAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">Escalated At</p>
                <p className="ir-detail-value">{formatDateTime(complaint.escalatedAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">Resolved At</p>
                <p className="ir-detail-value">{formatDateTime(complaint.resolvedAt)}</p>
              </div>
              <div>
                <p className="ir-detail-label">Closed At</p>
                <p className="ir-detail-value">{formatDateTime(complaint.closedAt)}</p>
              </div>
            </div>

            {complaint.resolutionNote && (
              <div>
                <p className="ir-detail-label">Resolution Note</p>
                <p className="ir-detail-value">{complaint.resolutionNote}</p>
              </div>
            )}
          </section>

          <ComplaintEvidence complaint={complaint} />

          <ComplaintHistory
            history={history}
            loading={historyLoading}
            error={historyError}
            onRetry={loadHistory}
          />
        </div>
      )}
    </div>
  );
}
