import { useState } from 'react';
import { Button } from './Button.jsx';
import { PhotoModal } from './PhotoModal.jsx';

export function ComplaintEvidence({ complaint }) {
  const [beforeError, setBeforeError] = useState(false);
  const [afterError, setAfterError] = useState(false);
  const [inspectedPhoto, setInspectedPhoto] = useState(null);

  if (!complaint) {
    return null;
  }

  const beforeUrl = complaint.beforePhotoUrl || `/api/complaints/${complaint.id}/photo`;
  const showAfterPhoto = Boolean(complaint.afterPhotoUrl && complaint.status !== 'REOPENED');

  return (
    <section className="card stack-md">
      <div>
        <h3 className="card-title">Photo Evidence</h3>
        <p className="card-subtitle" style={{ marginBottom: 0 }}>
          {showAfterPhoto
            ? 'Side-by-side comparison of the original issue and current after-repair proof.'
            : 'Original before-photo submitted with this complaint.'}
        </p>
      </div>

      <div className={showAfterPhoto ? 'grid-2' : 'stack-sm'}>
        <div className="ir-evidence-card stack-sm">
          <div className="ir-evidence-header">
            <h4 className="ir-evidence-heading">Original Before-Photo</h4>
            {!beforeError && (
              <Button
                variant="secondary"
                size="sm"
                onClick={() =>
                  setInspectedPhoto({
                    src: beforeUrl,
                    alt: `Before repair for complaint ${complaint.id}`,
                    title: `Complaint #${complaint.id} — Original Before-Photo`,
                  })
                }
              >
                Inspect Larger
              </Button>
            )}
          </div>
          {beforeError ? (
            <p className="ir-field-helper">Unable to load before-photo.</p>
          ) : (
            <img
              src={beforeUrl}
              alt={`Before repair for complaint ${complaint.id}`}
              className="ir-evidence-img"
              onError={() => setBeforeError(true)}
            />
          )}
        </div>

        {showAfterPhoto && (
          <div className="ir-evidence-card stack-sm">
            <div className="ir-evidence-header">
              <h4 className="ir-evidence-heading">Current After-Repair Photo</h4>
              {!afterError && (
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() =>
                    setInspectedPhoto({
                      src: complaint.afterPhotoUrl,
                      alt: `After repair for complaint ${complaint.id}`,
                      title: `Complaint #${complaint.id} — Current After-Repair Photo`,
                    })
                  }
                >
                  Inspect Larger
                </Button>
              )}
            </div>
            {afterError ? (
              <p className="ir-field-helper">Unable to load after-repair photo.</p>
            ) : (
              <img
                src={complaint.afterPhotoUrl}
                alt={`After repair for complaint ${complaint.id}`}
                className="ir-evidence-img"
                onError={() => setAfterError(true)}
              />
            )}
          </div>
        )}
      </div>

      <PhotoModal
        src={inspectedPhoto?.src || ''}
        alt={inspectedPhoto?.alt || ''}
        title={inspectedPhoto?.title || ''}
        onClose={() => setInspectedPhoto(null)}
      />
    </section>
  );
}
