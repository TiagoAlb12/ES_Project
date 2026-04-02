import { useKeycloak } from '@react-keycloak/web';
import { API_BASE_URL } from '../utils/api_url';

export const useAuth = () => {
  const { keycloak, initialized } = useKeycloak();

  const hasRole = (role) => {
    if (!keycloak.authenticated || !keycloak.tokenParsed) return false;
    
    const realmRoles = keycloak.tokenParsed.realm_access?.roles || [];
    const resourceRoles = keycloak.tokenParsed.resource_access?.['vpms-web']?.roles || [];
    
    return realmRoles.includes(role) || resourceRoles.includes(role);
  };

  const logout = async (options = {}) => {
    if (!keycloak || !initialized) {
      window.location.href = '/';
      return;
    }

    try {
      const logoutOptions = {
        redirectUri: API_BASE_URL, 
        ...options
      };

      await keycloak.logout(logoutOptions);
      
      setTimeout(() => {
        if (window.location.href !== API_BASE_URL) {
          window.location.href = '/';
        }
      }, 2000);
      
    } catch (error) {
      window.location.href = '/';
    }
  };

  if (!initialized) {
    return {
      isAuthenticated: false,
      user: null,
      token: null,
      login: () => console.warn('Keycloak not initialized'),
      logout: () => window.location.href = '/',
      register: () => console.warn('Keycloak not initialized'),
      hasRole: () => false,
      isAdmin: () => false,
      isSecurity: () => false,
      isRegistered: () => false,
      hasAnyRole: () => false
    };
  }

  return {
    isAuthenticated: keycloak.authenticated,
    user: keycloak.tokenParsed ? {
      username: keycloak.tokenParsed.preferred_username || keycloak.tokenParsed.email,
      email: keycloak.tokenParsed.email,
      name: keycloak.tokenParsed.name || keycloak.tokenParsed.preferred_username,
      roles: keycloak.tokenParsed.realm_access?.roles || []
    } : null,
    token: keycloak.token,
    login: () => keycloak.login(),
    logout,
    register: () => keycloak.register(),
    hasRole,
    isAdmin: () => hasRole('admin'),
    isSecurity: () => hasRole('security'),
    isRegistered: () => hasRole('registered') || keycloak.authenticated,
    hasAnyRole: (roles) => roles.some(role => hasRole(role))
  };
};