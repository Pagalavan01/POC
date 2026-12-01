import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { GLOBAL_MESSAGES } from '../utils/messages';

export default function LoginPage() {
  const { isAuthenticated, user, login, sessionMessage, clearSessionMessage } = useAuth();
  const navigate = useNavigate();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    if (isAuthenticated && user?.role) {
      navigate(user.role === 'ADMIN' ? '/admin/dashboard' : '/customer/dashboard', { replace: true });
    }
  }, [isAuthenticated, user, navigate]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (isSubmitting) {
      setError(GLOBAL_MESSAGES.DUPLICATE_SUBMISSION);
      return;
    }

    setError('');
    setFieldErrors({});
    clearSessionMessage();

    const nextFieldErrors = {};
    if (!username.trim()) {
      nextFieldErrors.username = 'Please enter your username.';
    }
    if (!password) {
      nextFieldErrors.password = 'Please enter your password.';
    }
    if (Object.keys(nextFieldErrors).length > 0) {
      setFieldErrors(nextFieldErrors);
      setError(GLOBAL_MESSAGES.LOGIN_REQUIRED_FIELDS);
      return;
    }

    setIsSubmitting(true);
    try {
      const loggedInUser = await login(username.trim(), password);
      setPassword('');
      navigate(
        loggedInUser.role === 'ADMIN' ? '/admin/dashboard' : '/customer/dashboard',
        { replace: true }
      );
    } catch (err) {
      setError(err.userMessage || GLOBAL_MESSAGES.INVALID_CREDENTIALS);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-header">
          <div className="brand-mark brand-mark-lg">PB</div>
          <h1>PayTabs Simplified Banking</h1>
          <p>Sign in to access your account or operations dashboard</p>
        </div>

        {sessionMessage && <div className="alert alert-warning">{sessionMessage}</div>}
        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit} className="stack-form">
          <div className="form-group">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              type="text"
              className={fieldErrors.username ? 'input-error' : ''}
              value={username}
              onChange={(e) => {
                setUsername(e.target.value);
                if (fieldErrors.username) setFieldErrors((prev) => ({ ...prev, username: '' }));
              }}
              placeholder="Enter your username"
              autoComplete="username"
              aria-invalid={Boolean(fieldErrors.username)}
              disabled={isSubmitting}
            />
            {fieldErrors.username && <span className="field-error">{fieldErrors.username}</span>}
          </div>

          <div className="form-group">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              className={fieldErrors.password ? 'input-error' : ''}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                if (fieldErrors.password) setFieldErrors((prev) => ({ ...prev, password: '' }));
              }}
              placeholder="Enter your password"
              autoComplete="current-password"
              aria-invalid={Boolean(fieldErrors.password)}
              disabled={isSubmitting}
            />
            {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
          </div>

          <button type="submit" className="btn btn-primary btn-full" disabled={isSubmitting}>
            {isSubmitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>
      </div>
    </div>
  );
}
