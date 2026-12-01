import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function CustomerLayout({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell customer-shell">
      <header className="topbar topbar-customer">
        <div className="topbar-inner">
          <div className="brand-group">
            <span className="brand-mark">PB</span>
            <div>
              <div className="brand-title">PayTabs Banking</div>
              <div className="brand-subtitle">Customer Portal</div>
            </div>
          </div>
          <div className="topbar-right">
            <span className="user-chip">
              Signed in as <strong>{user?.username}</strong>
            </span>
            <button type="button" className="btn btn-outline" onClick={handleLogout}>
              Logout
            </button>
          </div>
        </div>
      </header>
      <main className="page-container">{children}</main>
    </div>
  );
}
