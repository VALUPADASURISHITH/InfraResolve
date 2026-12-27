import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getComplaintById, getComplaintHistory } from '../api/complaintApi.js';
import {
  acknowledgeComplaint,
  resolveComplaint,
  updateExpectedResolution,
} from '../api/departmentApi.js';
import { Button } from '../components/Button.jsx';
import { ComplaintEvidence } from '../components/ComplaintEvidence.jsx';
import { ComplaintHistory } from '../components/ComplaintHistory.jsx';
import { ComplaintProgress } from '../components/ComplaintProgress.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { EscalatedBadge, StatusBadge } from '../components/StatusBadge.jsx';
import { formatDateTime } from '../utils/statusConfig.js';

const MAX_PHOTO_BYTES = 5 * 1024 * 1024;
const ALLOWED_MIME_TYPES = new Set(['image/jpeg', 'image/png']);

function toLocalDateTimeInput(isoString) {
  if (!isoString) {
    return '';
  }
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function DepartmentComplaintDetailPage() {
  const { id } = useParams();
  const fileInputRef = useRef(null);

  const [complaint, setComplaint] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);

  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState(null);

  const [actionSuccess, setActionSuccess] = useState('');
  const [actionError, setActionError] = useState(null);
  const [acknowledging, setAcknowledging] = useState(false);

  const [expectedDateLocal, setExpectedDateLocal] = useState('');
  const [expectedDateError, setExpectedDateError] = useState('');
  const [updatingExpectedDate, setUpdatingExpectedDate] = useState(false);

  const [resolutionNote, setResolutionNote] = useState('');
  const [afterPhotoFile, setAfterPhotoFile] = useState(null);
  const [afterPreviewUrl, setAfterPreviewUrl] = useState('');
  const [resolveFieldErrors, setResolveFieldErrors] = useState({});
  const [resolving, setResolving] = useState(false);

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

  async function refreshComplaint() {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await getComplaintById(id);
      setComplaint(data);
      setExpectedDateLocal(toLocalDateTimeInput(data.expectedResolutionAt));
    } catch (err) {
      setLoadError(err.message || 'Unable to load complaint details.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchDetail() {
      setLoading(true);
      setLoadError(null);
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
        setExpectedDateLocal(toLocalDateTimeInput(detailResult.value.expectedResolutionAt));
      } else {
        setLoadError(detailResult.reason?.message || 'Unable to load complaint details.');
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

  useEffect(() => {
    return () => {
      if (afterPreviewUrl) {
        URL.revokeObjectURL(afterPreviewUrl);
      }
    };
  }, [afterPreviewUrl]);

  async function handleConflictRefresh(err, fallbackMessage) {
    if (err.status === 409) {
      try {
        const latest = await getComplaintById(id);
        setComplaint(latest);
        setExpectedDateLocal(toLocalDateTimeInput(latest.expectedResolutionAt));
        await loadHistory();
      } catch {
        // Ignore secondary refresh error; primary conflict message still shows
      }
      setActionError({
        message: `${err.message || fallbackMessage} Latest complaint state has been refreshed; please review before retrying.`,
        errors: err.errors || null,
      });
      return;
    }

    let friendly = err.message || fallbackMessage;
    if (err.status === 413) {
      friendly = 'Uploaded photo exceeds the maximum allowed size of 5 MB.';
    } else if (err.status === 415) {
      friendly = 'Unsupported file or request format. Please upload a valid JPEG or PNG image.';
    }
    setActionError({ message: friendly, errors: err.errors || null });
  }

  async function handleAcknowledge() {
    if (acknowledging || !complaint) {
      return;
    }
    setActionError(null);
    setActionSuccess('');
    setAcknowledging(true);
    try {
      const updated = await acknowledgeComplaint(complaint.id);
      setComplaint(updated);
      setExpectedDateLocal(toLocalDateTimeInput(updated.expectedResolutionAt));
      setActionSuccess('Complaint acknowledged and moved to In Progress.');
      await loadHistory();
    } catch (err) {
      await handleConflictRefresh(err, 'Unable to acknowledge complaint.');
    } finally {
      setAcknowledging(false);
    }
  }

  async function handleUpdateExpectedDate(event) {
    event.preventDefault();
    if (updatingExpectedDate || !complaint) {
      return;
    }
    setActionError(null);
    setActionSuccess('');
    setExpectedDateError('');

    if (!expectedDateLocal) {
      setExpectedDateError('Expected resolution date and time are required.');
      return;
    }
    const parsedDate = new Date(expectedDateLocal);
    if (Number.isNaN(parsedDate.getTime()) || parsedDate.getTime() <= Date.now()) {
      setExpectedDateError('Expected resolution date and time must be in the future.');
      return;
    }

    setUpdatingExpectedDate(true);
    try {
      const updated = await updateExpectedResolution(
        complaint.id,
        parsedDate.toISOString(),
      );
      setComplaint(updated);
      setExpectedDateLocal(toLocalDateTimeInput(updated.expectedResolutionAt));
      setActionSuccess('Expected resolution date updated.');
      await loadHistory();
    } catch (err) {
      await handleConflictRefresh(err, 'Unable to update expected resolution date.');
    } finally {
      setUpdatingExpectedDate(false);
    }
  }

  function handleAfterPhotoChange(event) {
    const file = event.target.files?.[0] || null;
    if (afterPreviewUrl) {
      URL.revokeObjectURL(afterPreviewUrl);
    }

    if (!file) {
      setAfterPhotoFile(null);
      setAfterPreviewUrl('');
      return;
    }

    const nextErrors = { ...resolveFieldErrors };
    if (!ALLOWED_MIME_TYPES.has(file.type)) {
      nextErrors.photo = 'Only JPEG or PNG images are allowed.';
      setResolveFieldErrors(nextErrors);
      setAfterPhotoFile(null);
      setAfterPreviewUrl('');
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      nextErrors.photo = 'After-photo must not exceed 5 MB.';
      setResolveFieldErrors(nextErrors);
      setAfterPhotoFile(null);
      setAfterPreviewUrl('');
      return;
    }

    delete nextErrors.photo;
    setResolveFieldErrors(nextErrors);
    setAfterPhotoFile(file);
    setAfterPreviewUrl(URL.createObjectURL(file));
  }

  function handleRemoveAfterPhoto() {
    if (afterPreviewUrl) {
      URL.revokeObjectURL(afterPreviewUrl);
    }
    setAfterPhotoFile(null);
    setAfterPreviewUrl('');
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  }

  async function handleResolveSubmit(event) {
    event.preventDefault();
    if (resolving || !complaint) {
      return;
    }

    setActionError(null);
    setActionSuccess('');
    const errors = {};
    const trimmedNote = resolutionNote.trim();

    if (!trimmedNote) {
      errors.resolutionNote = 'Resolution note is required.';
    } else if (trimmedNote.length > 2000) {
      errors.resolutionNote = 'Resolution note must not exceed 2000 characters.';
    }

    if (!afterPhotoFile) {
      errors.photo = 'Exactly one JPEG or PNG after-repair photo (max 5 MB) is required.';
    } else if (!ALLOWED_MIME_TYPES.has(afterPhotoFile.type)) {
      errors.photo = 'Only JPEG or PNG images are allowed.';
    } else if (afterPhotoFile.size > MAX_PHOTO_BYTES) {
      errors.photo = 'After-photo must not exceed 5 MB.';
    }

    setResolveFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const formData = new FormData();
    formData.append('resolutionNote', trimmedNote);
    formData.append('photo', afterPhotoFile);

    setResolving(true);
    try {
      const updated = await resolveComplaint(complaint.id, formData);
      handleRemoveAfterPhoto();
      setResolutionNote('');
      setComplaint(updated);
      setActionSuccess('Complaint resolved and awaiting confirmation from the original reporter.');
      await loadHistory();
    } catch (err) {
      await handleConflictRefresh(err, 'Unable to resolve complaint.');
    } finally {
      setResolving(false);
    }
  }

  const canAcknowledge =
    complaint && (complaint.status === 'ASSIGNED' || complaint.status === 'REOPENED');
  const isInProgress = complaint && complaint.status === 'IN_PROGRESS';

  return (
    <div className="stack-lg">
      <PageHeader
        title={`Department Complaint #${id}`}
        subtitle="Review complaint evidence, update timelines, and submit repair resolution proof."
        actions={
          <div className="row-wrap">
            <Button
              variant="secondary"
              size="sm"
              onClick={refreshComplaint}
              disabled={loading}
            >
              Refresh
            </Button>
            <Link to="/department/complaints">
              <Button variant="secondary" size="sm">Back to Assigned</Button>
            </Link>
          </div>
        }
      />

      {loading && <LoadingSpinner label="Loading complaint details..." />}

      {!loading && loadError && (
        <ErrorMessage
          title="Unable to load complaint"
          message={loadError}
          onRetry={refreshComplaint}
        />
      )}

      {!loading && !loadError && complaint && (
        <div className="stack-md">
          {actionSuccess && (
            <div className="ir-alert-success" role="status">
              {actionSuccess}
            </div>
          )}

          {actionError && (
            <ErrorMessage
              title="Action failed"
              message={actionError.message}
              errors={actionError.errors}
            />
          )}

          {complaint.status === 'RESOLVED' && (
            <div className="ir-info-banner" role="status">
              Resolution proof has been submitted. This complaint is read-only and awaiting confirmation from the original reporter.
            </div>
          )}

          {complaint.status === 'CLOSED' && (
            <div className="ir-info-banner" role="status">
              This complaint has been confirmed and closed by the original reporter.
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
                <p className="ir-detail-label">Current Resolution Note</p>
                <p className="ir-detail-value">{complaint.resolutionNote}</p>
              </div>
            )}
          </section>

          <ComplaintEvidence complaint={complaint} />

          {canAcknowledge && (
            <section className="card stack-md">
              <div>
                <h3 className="card-title">Acknowledge Complaint</h3>
                <p className="card-subtitle" style={{ marginBottom: 0 }}>
                  {complaint.status === 'REOPENED'
                    ? 'Acknowledge this reopened complaint to begin another repair attempt. Original first response timestamp is preserved.'
                    : 'Acknowledge receipt to move this complaint to In Progress and record your official response timestamp.'}
                </p>
              </div>
              <div>
                <Button
                  variant="primary"
                  loading={acknowledging}
                  onClick={handleAcknowledge}
                >
                  Acknowledge Complaint
                </Button>
              </div>
            </section>
          )}

          {isInProgress && (
            <div className="grid-2">
              <section className="card stack-md">
                <div>
                  <h3 className="card-title">Expected Resolution Date</h3>
                  <p className="card-subtitle" style={{ marginBottom: 0 }}>
                    Set or update the target completion date and time (local timezone).
                  </p>
                </div>

                <form className="stack-md" onSubmit={handleUpdateExpectedDate} noValidate>
                  <div className="ir-field">
                    <label htmlFor="expected-resolution-input" className="ir-label">
                      Expected Completion <span className="ir-required" aria-hidden="true">*</span>
                    </label>
                    <input
                      id="expected-resolution-input"
                      type="datetime-local"
                      className={`ir-input ${expectedDateError ? 'ir-input-error' : ''}`.trim()}
                      value={expectedDateLocal}
                      onChange={(e) => setExpectedDateLocal(e.target.value)}
                      required
                    />
                    {expectedDateError && (
                      <p className="ir-field-error" role="alert">
                        {expectedDateError}
                      </p>
                    )}
                  </div>
                  <div>
                    <Button
                      type="submit"
                      variant="secondary"
                      loading={updatingExpectedDate}
                    >
                      {complaint.expectedResolutionAt
                        ? 'Update Expected Date'
                        : 'Set Expected Date'}
                    </Button>
                  </div>
                </form>
              </section>

              <section className="card stack-md">
                <div>
                  <h3 className="card-title">Resolve Complaint</h3>
                  <p className="card-subtitle" style={{ marginBottom: 0 }}>
                    Upload an after-repair photo and describe the work completed.
                  </p>
                </div>

                <form className="stack-md" onSubmit={handleResolveSubmit} noValidate>
                  <div className="ir-field">
                    <label htmlFor="resolution-note-input" className="ir-label">
                      Resolution Note <span className="ir-required" aria-hidden="true">*</span>
                    </label>
                    <textarea
                      id="resolution-note-input"
                      className={`ir-textarea ${resolveFieldErrors.resolutionNote ? 'ir-input-error' : ''}`.trim()}
                      placeholder="Describe the repair performed..."
                      value={resolutionNote}
                      onChange={(e) => setResolutionNote(e.target.value)}
                      required
                    />
                    {resolveFieldErrors.resolutionNote ? (
                      <p className="ir-field-error" role="alert">
                        {resolveFieldErrors.resolutionNote}
                      </p>
                    ) : (
                      <p className="ir-field-helper">Maximum 2000 characters.</p>
                    )}
                  </div>

                  <div className="ir-field">
                    <label htmlFor="after-photo-input" className="ir-label">
                      After-Repair Photo (JPEG or PNG, max 5 MB){' '}
                      <span className="ir-required" aria-hidden="true">*</span>
                    </label>
                    <input
                      ref={fileInputRef}
                      id="after-photo-input"
                      type="file"
                      accept="image/jpeg,image/png"
                      onChange={handleAfterPhotoChange}
                    />
                    {resolveFieldErrors.photo && (
                      <p className="ir-field-error" role="alert">
                        {resolveFieldErrors.photo}
                      </p>
                    )}
                    {afterPreviewUrl && (
                      <div className="ir-photo-preview-box">
                        <img
                          src={afterPreviewUrl}
                          alt="After-repair photo preview"
                          className="ir-photo-preview-img"
                        />
                        <div>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={handleRemoveAfterPhoto}
                          >
                            Remove Photo
                          </Button>
                        </div>
                      </div>
                    )}
                  </div>

                  <div>
                    <Button type="submit" variant="primary" loading={resolving}>
                      Submit Resolution
                    </Button>
                  </div>
                </form>
              </section>
            </div>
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
