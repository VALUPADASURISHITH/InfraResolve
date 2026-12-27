import { useState } from 'react';
import { formatDateTime, getStatusMeta } from '../utils/statusConfig.js';
import { Button } from './Button.jsx';
import { EmptyState } from './EmptyState.jsx';
import { ErrorMessage } from './ErrorMessage.jsx';
import { LoadingSpinner } from './LoadingSpinner.jsx';
import { PhotoModal } from './PhotoModal.jsx';
import { StatusBadge } from './StatusBadge.jsx';

const ACTION_LABELS = {
  REPORTED: 'Complaint Reported',
  ASSIGNED: 'Assigned to Department',
  ACKNOWLEDGED: 'Acknowledged by Department',
  STATUS_CHANGED: 'Status Updated',
  EXPECTED_DATE_UPDATED: 'Expected Resolution Updated',
  PRIORITY_CHANGED: 'Priority Updated',
  ESCALATED: 'Automatically Escalated',
  RESOLVED: 'Marked as Resolved',
  CLOSED: 'Resolution Confirmed & Closed',
  REOPENED: 'Complaint Reopened',
};

function getActionLabel(action) {
  return ACTION_LABELS[action] || action || 'Update';
}

export function ComplaintHistory({ history, loading, error, onRetry }) {
  const [failedImages, setFailedImages] = useState({});
  const [inspectedPhoto, setInspectedPhoto] = useState(null);

  return (
    <section className="card stack-md">
      <div>
        <h3 className="card-title">Complaint History</h3>
        <p className="card-subtitle" style={{ marginBottom: 0 }}>
          Chronological audit trail of status changes, escalations, and repair attempts.
        </p>
      </div>

      {loading && <LoadingSpinner label="Loading complaint history..." />}

      {!loading && error && (
        <ErrorMessage
          title="Unable to load complaint history"
          message={error}
          onRetry={onRetry}
        />
      )}

      {!loading && !error && (!history || history.length === 0) && (
        <EmptyState
          title="No history entries"
          description="No timeline events have been recorded for this complaint yet."
        />
      )}

      {!loading && !error && history && history.length > 0 && (
        <ol className="ir-timeline">
          {history.map((entry) => {
            const actorLabel = entry.actorName ? entry.actorName : 'System';
            const hasStatusChange = entry.oldStatus || entry.newStatus;
            const imgFailed = Boolean(failedImages[entry.id]);

            return (
              <li key={entry.id} className="ir-timeline-item">
                <div className="ir-timeline-marker" aria-hidden="true" />
                <div className="ir-timeline-content stack-sm">
                  <div className="ir-timeline-top">
                    <div className="row-wrap">
                      <span className="ir-timeline-action">{getActionLabel(entry.action)}</span>
                      <span className="ir-timeline-actor">by {actorLabel}</span>
                    </div>
                    <time className="ir-timeline-time" dateTime={entry.createdAt}>
                      {formatDateTime(entry.createdAt)}
                    </time>
                  </div>

                  {hasStatusChange && (
                    <div className="ir-timeline-status row-wrap">
                      {entry.oldStatus ? (
                        <StatusBadge status={entry.oldStatus} />
                      ) : (
                        <span className="ir-field-helper">Initial</span>
                      )}
                      <span className="ir-timeline-arrow" aria-hidden="true">→</span>
                      {entry.newStatus && (
                        <StatusBadge
                          status={entry.newStatus}
                          aria-label={getStatusMeta(entry.newStatus).label}
                        />
                      )}
                    </div>
                  )}

                  {entry.note && <p className="ir-timeline-note">{entry.note}</p>}

                  {entry.evidencePhotoUrl && (
                    <div className="ir-history-evidence stack-sm">
                      <div className="ir-evidence-header">
                        <span className="ir-detail-label">Repair Attempt Evidence Photo</span>
                        {!imgFailed && (
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() =>
                              setInspectedPhoto({
                                src: entry.evidencePhotoUrl,
                                alt: `Historical repair evidence for history entry ${entry.id}`,
                                title: `Repair Evidence — ${formatDateTime(entry.createdAt)}`,
                              })
                            }
                          >
                            Inspect Larger
                          </Button>
                        )}
                      </div>
                      {imgFailed ? (
                        <p className="ir-field-helper">Unable to load historical evidence photo.</p>
                      ) : (
                        <img
                          src={entry.evidencePhotoUrl}
                          alt={`Historical repair evidence recorded at ${formatDateTime(entry.createdAt)}`}
                          className="ir-history-evidence-img"
                          onError={() =>
                            setFailedImages((prev) => ({ ...prev, [entry.id]: true }))
                          }
                        />
                      )}
                    </div>
                  )}
                </div>
              </li>
            );
          })}
        </ol>
      )}

      <PhotoModal
        src={inspectedPhoto?.src || ''}
        alt={inspectedPhoto?.alt || ''}
        title={inspectedPhoto?.title || ''}
        onClose={() => setInspectedPhoto(null)}
      />
    </section>
  );
}
