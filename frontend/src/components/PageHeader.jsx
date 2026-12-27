export function PageHeader({ title, subtitle, actions = null }) {
  return (
    <header className="ir-page-header">
      <div>
        <h1 className="ir-page-title">{title}</h1>
        {subtitle && <p className="ir-page-subtitle">{subtitle}</p>}
      </div>
      {actions && <div className="ir-page-actions">{actions}</div>}
    </header>
  );
}
