import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  confirmComplaintResolution,
  getComplaintById,
  getComplaintHistory,
  reopenComplaint,
} from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ComplaintEvidence } from '../components/ComplaintEvidence.jsx';
import { ComplaintHistory } from '../components/ComplaintHistory.jsx';
import { ComplaintProgress } from '../components/ComplaintProgress.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { useAuth } from '../context/useAuth.js';
import { formatDateTime } from '../utils/statusConfig.js';

export function StudentComplaintDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();

  const [complaint, setComplaint] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState(null);

  const [showConfirmDialog, setShowConfirmDialog] = useState(false);
  const [showReopenForm, setShowReopenForm] = useState(false);
  const [reopenReason, setReopenReason] = useState('');
  const [reopenFieldError, setReopenFieldError] = useState('');
  const [submittingAction, setSubmittingAction] = useState(false);
  const [actionSuccess, setActionSuccess] = useState('');
  const [actionError, setActionError] = useState(null);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const historyData = await getComplaintHistory(id);
      setHistory(Array.isArray(historyData) ? historyData : []);
    } catch (err) {
      setHistoryError(err.message || 'Unable to load complaint history.');
    } finally {
      setHistoryLoading(false);
    }
  }, [id]);

  const loadDetail = useCallback(async () => {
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
  }, [id]);

  useEffect(() => {
    let active = true;

    async function fetchAll() {
      setLoading(true);
      setError(null);
      setHistoryLoading(true);
      setHistoryError(null);
      setShowConfirmDialog(false);
      setShowReopenForm(false);
      setReopenReason('');
      setReopenFieldError('');
      setActionSuccess('');
      setActionError(null);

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

    fetchAll();
    return () => {
      active = false;
    };
  }, [id]);

  const canVerifyResolution = Boolean(
    user &&
      (user.role === 'STUDENT' || user.role === 'STAFF') &&
      complaint &&
      user.id === complaint.reporterId &&
      complaint.status === 'RESOLVED',
  );

  async function handleActionError(err, fallbackMessage) {
    if (err.status === 409) {
      setShowConfirmDialog(false);
      setShowReopenForm(false);
      setReopenFieldError('');
      await Promise.allSettled([loadDetail(), loadHistory()]);
      setActionError({
        message: `${err.message || fallbackMessage} The latest complaint details and history have been loaded—please review the current evidence before taking action.`,
        errors: err.errors || null,
      });
      return;
    }

    setActionError({
      message: err.message || fallbackMessage,
      errors: err.errors || null,
    });
  }

  async function handleConfirmResolution() {
    if (submittingAction || !complaint || !complaint.resolvedAt) {
      return;
    }
    setActionError(null);
    setActionSuccess('');
    setSubmittingAction(true);

    try {
      const updated = await confirmComplaintResolution(complaint.id, complaint.resolvedAt);
      setComplaint(updated);
      setShowConfirmDialog(false);
      setShowReopenForm(false);
      setActionSuccess('Resolution confirmed. This complaint is now closed.');
      await loadHistory();
    } catch (err) {
      await handleActionError(err, 'Unable to confirm complaint resolution.');
    } finally {
      setSubmittingAction(false);
    }
  }

  async function handleReopenSubmit(event) {
    event.preventDefault();
    if (submittingAction || !complaint || !complaint.resolvedAt) {
      return;
    }

    setActionError(null);
    setActionSuccess('');
    const trimmedReason = reopenReason.trim();
    if (!trimmedReason) {
      setReopenFieldError('Please provide a reason for reopening this complaint.');
      return;
    }
    if (trimmedReason.length > 2000) {
      setReopenFieldError('Reopening reason must not exceed 2000 characters.');
      return;
    }

    setReopenFieldError('');
    setSubmittingAction(true);

    try {
      const updated = await reopenComplaint(complaint.id, trimmedReason, complaint.resolvedAt);
      setComplaint(updated);
      setShowReopenForm(false);
      setShowConfirmDialog(false);
      setReopenReason('');
      setActionSuccess(
        'Complaint reopened. It is now awaiting department acknowledgment for another repair attempt.',
      );
      await loadHistory();
    } catch (err) {
      await handleActionError(err, 'Unable to reopen complaint.');
    } finally {
      setSubmittingAction(false);
    }
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Complaint #${id}`}
        subtitle="Authorized complaint summary, photo evidence, and chronological history."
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
          {actionSuccess && (
            <div className="ir-success-banner" role="status">
              {actionSuccess}
            </div>
          )}

          {actionError && (
            <ErrorMessage
              title="Verification action failed"
              message={actionError.message}
              errors={actionError.errors}
            />
          )}

          {complaint.status === 'REOPENED' && (
            <div className="ir-info-banner" role="status">
              This complaint has been reopened and is awaiting department acknowledgment. Earlier repair evidence remains available in the history timeline below.
            </div>
          )}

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

          <ComplaintEvidence complaint={complaint} />

          {canVerifyResolution && (
            <section className="card stack-md">
              <div>
                <h3 className="card-title">Verify Resolution</h3>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  Review the after-repair photo and resolution note. Confirm to close this complaint permanently, or reopen it if the issue persists.
                </p>
              </div>

              <div className="row-wrap">
                <Button
                  variant="primary"
                  disabled={submittingAction}
                  onClick={() => {
                    setShowConfirmDialog(true);
                    setShowReopenForm(false);
                    setActionError(null);
                  }}
                >
                  Confirm Resolution
                </Button>
                <Button
                  variant="danger"
                  disabled={submittingAction}
                  onClick={() => {
                    setShowReopenForm(true);
                    setShowConfirmDialog(false);
                    setActionError(null);
                  }}
                >
                  Reopen Complaint
                </Button>
              </div>

              {showConfirmDialog && (
                <div className="ir-info-banner stack-sm" role="alertdialog" aria-label="Confirm permanent closure">
                  <p>
                    <strong>Permanent Closure:</strong> Confirming this resolution will permanently close Complaint #{complaint.id}. Closed complaints cannot be reopened.
                  </p>
                  <div className="row-wrap">
                    <Button
                      variant="primary"
                      size="sm"
                      loading={submittingAction}
                      onClick={handleConfirmResolution}
                    >
                      Yes, Confirm &amp; Close
                    </Button>
                    <Button
                      variant="secondary"
                      size="sm"
                      disabled={submittingAction}
                      onClick={() => setShowConfirmDialog(false)}
                    >
                      Cancel
                    </Button>
                  </div>
                </div>
              )}

              {showReopenForm && (
                <form className="stack-md" onSubmit={handleReopenSubmit} noValidate>
                  <div className="ir-field">
                    <label htmlFor="reopen-reason-input" className="ir-label">
                      Reason for Reopening <span className="ir-required" aria-hidden="true">*</span>
                    </label>
                    <textarea
                      id="reopen-reason-input"
                      className={`ir-textarea ${reopenFieldError ? 'ir-input-error' : ''}`.trim()}
                      placeholder="Explain why the issue is not resolved..."
                      value={reopenReason}
                      onChange={(e) => setReopenReason(e.target.value)}
                      required
                    />
                    {reopenFieldError ? (
                      <p className="ir-field-error" role="alert">
                        {reopenFieldError}
                      </p>
                    ) : (
                      <p className="ir-field-helper">Required, maximum 2000 characters.</p>
                    )}
                  </div>
                  <div className="row-wrap">
                    <Button type="submit" variant="danger" size="sm" loading={submittingAction}>
                      Submit Reopen Request
                    </Button>
                    <Button
                      variant="secondary"
                      size="sm"
                      disabled={submittingAction}
                      onClick={() => {
                        setShowReopenForm(false);
                        setReopenFieldError('');
                      }}
                    >
                      Cancel
                    </Button>
                  </div>
                </form>
              )}
            </section>
          )}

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
