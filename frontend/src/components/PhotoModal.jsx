import { useEffect } from 'react';
import { Button } from './Button.jsx';

export function PhotoModal({ src, alt, title, onClose }) {
  useEffect(() => {
    if (!src) {
      return undefined;
    }
    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [src, onClose]);

  if (!src) {
    return null;
  }

  return (
    <div
      className="ir-lightbox-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label={title || 'Inspect photo'}
      onClick={onClose}
    >
      <div className="ir-lightbox-dialog" onClick={(e) => e.stopPropagation()}>
        <div className="ir-lightbox-header">
          <h3 className="card-title">{title || 'Photo Evidence'}</h3>
          <Button variant="secondary" size="sm" onClick={onClose}>
            Close
          </Button>
        </div>
        <div className="ir-lightbox-body">
          <img src={src} alt={alt} className="ir-lightbox-img" />
        </div>
      </div>
    </div>
  );
}
