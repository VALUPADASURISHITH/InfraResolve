import { Link } from 'react-router-dom';
import { Button } from '../components/Button.jsx';
import { useAuth } from '../context/useAuth.js';
import { getDashboardPathForRole } from '../utils/roleConfig.js';

export function NotFoundPage() {
  const { user } = useAuth();
  const target = user ? getDashboardPathForRole(user.role) : '/login';

  return (
    <main className="ir-auth-page">
      <section className="ir-auth-card stack-md" style={{ textAlign: 'center' }}>
        <h1 className="ir-page-title">Page Not Found</h1>
        <p className="ir-page-subtitle">
          The page you requested does not exist or has been moved.
        </p>
        <div>
          <Link to={target}>
            <Button variant="primary">
              {user ? 'Return to Dashboard' : 'Go to Sign In'}
            </Button>
          </Link>
        </div>
      </section>
    </main>
  );
}
