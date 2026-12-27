import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiGet, fetchCsrfToken } from '../api/apiClient.js';
import { Button } from '../components/Button.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';

export function FoundationOverviewPage() {
  const [loading, setLoading] = useState(true);
  const [health, setHealth] = useState(null);
  const [csrfReady, setCsrfReady] = useState(false);
  const [error, setError] = useState(null);

  async function verifyConnection() {
    setLoading(true);
    setError(null);
    try {
      const healthData = await apiGet('/api/health');
      const csrfData = await fetchCsrfToken();
      setHealth(healthData);
      setCsrfReady(Boolean(csrfData && csrfData.token));
    } catch (err) {
      setError(err.message || 'Unable to reach the backend server');
      setHealth(null);
      setCsrfReady(false);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function runInitialCheck() {
      try {
        const healthData = await apiGet('/api/health');
        const csrfData = await fetchCsrfToken();
        if (active) {
          setHealth(healthData);
          setCsrfReady(Boolean(csrfData && csrfData.token));
          setError(null);
        }
      } catch (err) {
        if (active) {
          setError(err.message || 'Unable to reach the backend server');
          setHealth(null);
          setCsrfReady(false);
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    runInitialCheck();
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="stack-lg">
      <PageHeader
        title="Workspace Overview"
        subtitle="Phase 10A frontend foundation, API client, and enterprise UI design system."
        actions={
          <Link to="/design-system">
            <Button variant="secondary" size="sm">
              View UI Design System
            </Button>
          </Link>
        }
      />

      <div className="grid-2">
        <section className="card stack-md">
          <div>
            <h2 className="card-title">Backend Proxy Connectivity</h2>
            <p className="card-subtitle">
              Verifies Vite dev proxy (/api) communication with Spring Boot on port 8080.
            </p>
          </div>

          {loading && <LoadingSpinner label="Checking backend health and CSRF endpoint..." />}

          {!loading && error && (
            <ErrorMessage
              title="Backend connection failed"
              message={error}
              onRetry={verifyConnection}
            />
          )}

          {!loading && !error && health && (
            <div className="stack-sm">
              <p>
                <strong>Health Status:</strong> {health.status} &mdash; {health.message}
              </p>
              <p>
                <strong>Session CSRF Initialization:</strong>{' '}
                {csrfReady ? 'Ready (token cached in memory)' : 'Unavailable'}
              </p>
              <div>
                <Button variant="secondary" size="sm" onClick={verifyConnection}>
                  Re-check Connection
                </Button>
              </div>
            </div>
          )}
        </section>

        <section className="card stack-sm">
          <h2 className="card-title">Phase 10A Foundation Scope</h2>
          <p className="card-subtitle">
            Core infrastructure prepared for upcoming authentication and role-based workflows.
          </p>
          <p>
            <strong>API Client:</strong> Relative <code>/api</code> Fetch wrapper with session cookies (<code>credentials: &apos;include&apos;</code>), JSON and <code>FormData</code> support, and automatic CSRF header injection.
          </p>
          <p>
            <strong>Design System:</strong> Light navy/white/slate theme, responsive sidebar and top navbar shell, and reusable form, status, loading, error, and empty-state components.
          </p>
          <p>
            <strong>Next Subphases:</strong> Authentication pages (login/registration) and role-based dashboards will build directly on this foundation.
          </p>
        </section>
      </div>
    </div>
  );
}
