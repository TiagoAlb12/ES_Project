import { useAuth } from '../hooks/useAuth';
import { Navigate } from 'react-router-dom';

const RoleRoute = ({ children, requiredRoles, fallbackPath = "/unauthorized" }) => {
  const { isAuthenticated, hasAnyRole } = useAuth();

  if (!isAuthenticated) {
    return <Navigate to="/signin" replace />;
  }

  if (!hasAnyRole(requiredRoles)) {
    return <Navigate to={fallbackPath} replace />;
  }

  return children;
};

export default RoleRoute;