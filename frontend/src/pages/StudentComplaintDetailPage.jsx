import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getComplaintById } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

export function StudentComplaintDetailPage() {
  const { id } = useParams();
  const [complaint, setComplaint] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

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
      try {
        const data = await getComplaintById(id);
        if (active) {
          setComplaint(data);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to load complaint details.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    fetchDetail();
    return () => {
      active = false;
    };
  }, [id]);

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Complaint #${id}`}
        subtitle="Authorized complaint summary."
        actions={
          <Link to="/student/my-complaints">
            <Button variant="secondary" size="sm">Back to My Complaints</Button>
          </Link>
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

            <div className="ir-detail-grid">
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
              {complaint.resolutionNote && (
                <div>
                  <p className="ir-detail-label">Resolution Note</p>
                  <p className="ir-detail-value">{complaint.resolutionNote}</p>
                </div>
              )}
            </div>
          </section>

          <section className="card">
            <p className="ir-field-helper">
              Photo comparison, complete chronological history, and resolution confirmation or reopening actions will be available in Phase 10F.
            </p>
          </section>
        </div>
      )}
    </div>
  );
}
