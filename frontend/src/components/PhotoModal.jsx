import { useEffect, useRef } from 'react';
import { Button } from './Button.jsx';

export function PhotoModal({ src, alt, title, onClose }) {
  const closeWrapRef = useRef(null);
  const previousFocusRef = useRef(null);

  useEffect(() => {
    if (!src) {
      return undefined;
    }

    previousFocusRef.current = document.activeElement;
    const closeButton = closeWrapRef.current?.querySelector('button');
    if (closeButton) {
      closeButton.focus();
    }

    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        onClose();
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      if (previousFocusRef.current && typeof previousFocusRef.current.focus === 'function') {
        previousFocusRef.current.focus();
      }
      previousFocusRef.current = null;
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
          <div ref={closeWrapRef}>
            <Button variant="secondary" size="sm" onClick={onClose}>
              Close
            </Button>
          </div>
        </div>
        <div className="ir-lightbox-body">
          <img src={src} alt={alt} className="ir-lightbox-img" />
        </div>
      </div>
    </div>
  );
}
