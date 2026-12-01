import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ allowedRole, children }) {
  const { isAuthenticated, user } = useAuth();

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRole && user?.role !== allowedRole) {
    const fallback = user?.role === 'ADMIN' ? '/admin/dashboard' : '/customer/dashboard';
    return <Navigate to={fallback} replace />;
  }

  return children;
}
