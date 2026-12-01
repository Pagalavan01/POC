import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { AUTH_EXPIRED_EVENT, TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../services/api';
import { loginRequest } from '../services/authService';
import { CUSTOMER_MESSAGES } from '../utils/messages';

const AuthContext = createContext(null);

function readStoredUser() {
  try {
    const raw = sessionStorage.getItem(USER_STORAGE_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => sessionStorage.getItem(TOKEN_STORAGE_KEY));
  const [user, setUser] = useState(readStoredUser);
  const [sessionMessage, setSessionMessage] = useState('');

  const clearAuth = useCallback((message = '') => {
    sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    sessionStorage.removeItem(USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
    setSessionMessage(message);
  }, []);

  useEffect(() => {
    const handleExpired = (event) => {
      clearAuth(event.detail || CUSTOMER_MESSAGES.SESSION_EXPIRED);
    };
    window.addEventListener(AUTH_EXPIRED_EVENT, handleExpired);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, handleExpired);
  }, [clearAuth]);

  const login = async (username, password) => {
    const data = await loginRequest(username, password);
    const basicUser = {
      id: data.user.id,
      username: data.user.username,
      role: data.user.role,
    };
    sessionStorage.setItem(TOKEN_STORAGE_KEY, data.token);
    sessionStorage.setItem(USER_STORAGE_KEY, JSON.stringify(basicUser));
    setToken(data.token);
    setUser(basicUser);
    setSessionMessage('');
    return basicUser;
  };

  const logout = () => {
    clearAuth('');
  };

  return (
    <AuthContext.Provider
      value={{
        token,
        user,
        isAuthenticated: Boolean(token && user),
        sessionMessage,
        clearSessionMessage: () => setSessionMessage(''),
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
