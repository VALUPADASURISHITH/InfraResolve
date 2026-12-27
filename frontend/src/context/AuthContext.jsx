import { useEffect, useState } from 'react';
import { clearCsrfToken, setUnauthorizedHandler } from '../api/apiClient.js';
import { getCurrentUser, loginUser, logoutUser, registerUser } from '../api/authApi.js';
import { AuthContext } from './useAuth.js';

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const [sessionMessage, setSessionMessage] = useState('');

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearCsrfToken();
      setUser(null);
      setSessionMessage('Your session has expired. Please sign in again.');
    });

    let active = true;
    async function restoreSession() {
      try {
        const currentUser = await getCurrentUser();
        if (active) {
          setUser(currentUser);
        }
      } catch (err) {
        if (active && err.status === 401) {
          setUser(null);
        }
      } finally {
        if (active) {
          setIsInitializing(false);
        }
      }
    }

    restoreSession();

    return () => {
      active = false;
      setUnauthorizedHandler(null);
    };
  }, []);

  async function login(credentials) {
    const authenticatedUser = await loginUser(credentials);
    setSessionMessage('');
    setUser(authenticatedUser);
    return authenticatedUser;
  }

  async function register(payload) {
    return registerUser(payload);
  }

  async function logout() {
    try {
      await logoutUser();
    } finally {
      setSessionMessage('');
      setUser(null);
    }
  }

  function clearSessionMessage() {
    setSessionMessage('');
  }

  const value = {
    user,
    isAuthenticated: Boolean(user),
    isInitializing,
    sessionMessage,
    clearSessionMessage,
    login,
    register,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
