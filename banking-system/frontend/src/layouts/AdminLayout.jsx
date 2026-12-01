import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function AdminLayout({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell admin-shell">
      <header className="topbar topbar-admin">
        <div className="topbar-inner">
          <div className="brand-group">
            <span className="brand-mark brand-mark-admin">PB</span>
            <div>
              <div className="brand-title">PayTabs Banking</div>
              <div className="brand-subtitle">Super Admin Operations</div>
            </div>
          </div>
          <div className="topbar-right">
            <span className="user-chip user-chip-admin">
              Admin: <strong>{user?.username}</strong>
            </span>
            <button type="button" className="btn btn-outline-light" onClick={handleLogout}>
              Logout
            </button>
          </div>
        </div>
      </header>
      <main className="page-container">{children}</main>
    </div>
  );
}
