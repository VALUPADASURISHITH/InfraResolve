import { Link } from 'react-router-dom';

function StatIcon({ icon }) {
  const props = {
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth: '1.8',
    strokeLinecap: 'round',
    strokeLinejoin: 'round',
    className: 'ir-stat-svg',
    'aria-hidden': true,
  };

  switch (icon) {
    case 'active':
    case 'progress':
      return (
        <svg {...props}>
          <circle cx="12" cy="12" r="9" />
          <path d="M12 7v5l3 2" />
        </svg>
      );
    case 'clock':
      return (
        <svg {...props}>
          <path d="M6 2h12" />
          <path d="M6 22h12" />
          <path d="M8 2v4l4 4 4-4V2" />
          <path d="M8 22v-4l4-4 4 4v4" />
        </svg>
      );
    case 'resolved':
    case 'closed':
      return (
        <svg {...props}>
          <circle cx="12" cy="12" r="9" />
          <path d="m9 12 2 2 4-4" />
        </svg>
      );
    case 'reopened':
      return (
        <svg {...props}>
          <path d="M3 12a9 9 0 1 0 3-6.7L3 8" />
          <path d="M3 3v5h5" />
        </svg>
      );
    case 'alert':
      return (
        <svg {...props}>
          <path d="m12 3 9 16H3L12 3Z" />
          <path d="M12 9v4" />
          <path d="M12 16h.01" />
        </svg>
      );
    case 'users':
    case 'building':
      return (
        <svg {...props}>
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
          <path d="M16 3.13a4 4 0 0 1 0 7.75" />
        </svg>
      );
    case 'userCheck':
      return (
        <svg {...props}>
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="m16 11 2 2 4-4" />
        </svg>
      );
    case 'userOff':
      return (
        <svg {...props}>
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
          <circle cx="9" cy="7" r="4" />
          <path d="m17 8 5 5" />
          <path d="m22 8-5 5" />
        </svg>
      );
    case 'total':
    default:
      return (
        <svg {...props}>
          <rect x="4" y="4" width="16" height="16" rx="2" />
          <path d="M8 9h8" />
          <path d="M8 13h8" />
          <path d="M8 17h5" />
        </svg>
      );
  }
}

export function StatCard({ label, value, helper = '', icon = 'total', tone = 'navy', to = '' }) {
  const content = (
    <>
      <div className="ir-stat-top">
        <p className="ir-stat-label">{label}</p>
        <span className={`ir-stat-icon ir-stat-icon-${tone}`} aria-hidden="true">
          <StatIcon icon={icon} />
        </span>
      </div>
      <p className="ir-stat-value">{value}</p>
      {helper && <p className="ir-field-helper">{helper}</p>}
    </>
  );

  if (to) {
    return (
      <Link to={to} className="ir-stat-card ir-stat-card-link">
        {content}
      </Link>
    );
  }

  return <div className="ir-stat-card">{content}</div>;
}
