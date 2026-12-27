import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getComplaintById } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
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
  const [beforeImgError, setBeforeImgError] = useState(false);
  const [afterImgError, setAfterImgError] = useState(false);

  async function loadDetail() {
    setLoading(true);
    setError(null);
    setBeforeImgError(false);
    setAfterImgError(false);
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
      setBeforeImgError(false);
      setAfterImgError(false);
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

          <div className="grid-2">
            <section className="card stack-sm">
              <h3 className="card-title">Original Before-Photo</h3>
              {beforeImgError ? (
                <p className="ir-field-helper">Unable to load before-photo.</p>
              ) : (
                <img
                  src={`/api/complaints/${complaint.id}/photo`}
                  alt={`Before repair for complaint ${complaint.id}`}
                  className="ir-evidence-img"
                  onError={() => setBeforeImgError(true)}
                />
              )}
            </section>

            {complaint.afterPhotoUrl && (
              <section className="card stack-sm">
                <h3 className="card-title">Current After-Repair Photo</h3>
                {afterImgError ? (
                  <p className="ir-field-helper">Unable to load after-photo.</p>
                ) : (
                  <img
                    src={complaint.afterPhotoUrl}
                    alt={`After repair for complaint ${complaint.id}`}
                    className="ir-evidence-img"
                    onError={() => setAfterImgError(true)}
                  />
                )}
              </section>
            )}
          </div>

          <section className="card">
            <p className="ir-field-helper">
              Complete chronological audit history and historical repair photo evidence will be integrated in Phase 10F.
            </p>
          </section>
        </div>
      )}
    </div>
  );
}
