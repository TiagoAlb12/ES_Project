import React, { useEffect, useState } from "react";
import { useKeycloak } from '@react-keycloak/web';
import { Button } from "../components/ui/button";
import { AlertCircle, Key, UserPlus, Loader } from 'lucide-react';
import { API_BASE_URL } from "../utils/api_url";

export default function SignIn() {
  const { keycloak, initialized } = useKeycloak();
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (keycloak?.authenticated) {
      window.location.href = '/dashboard';
    }
  }, [keycloak, initialized]);

  const handleDirectLogin = () => {
    setIsLoading(true);
    setError(null);
    
    const loginUrl = `${API_BASE_URL}/realms/vpms/protocol/openid-connect/auth?client_id=vpms-web&response_type=code&scope=openid&redirect_uri=${encodeURIComponent('http://localhost/dashboard')}`;
    window.location.href = loginUrl;
  };

  const handleDirectRegister = () => {
    setIsLoading(true);
    setError(null);
    
    const registerUrl = `${API_BASE_URL}/realms/vpms/protocol/openid-connect/registrations?client_id=vpms-web&response_type=code&scope=openid&redirect_uri=${encodeURIComponent('http://localhost/dashboard')}`;
    window.location.href = registerUrl;
  };

  const handleKeycloakLogin = async () => {
    if (!initialized) {
      setError('Authentication service not ready. Using direct method.');
      handleDirectLogin();
      return;
    }

    setIsLoading(true);
    setError(null);
    
    try {
      await keycloak.login();
    } catch (err) {
      setError('Keycloak login failed. Using direct method.');
      setTimeout(handleDirectLogin, 1000);
    } finally {
      setIsLoading(false);
    }
  };

  const handleKeycloakRegister = async () => {
    if (!initialized) {
      setError('Authentication service not ready. Using direct method.');
      handleDirectRegister();
      return;
    }

    setIsLoading(true);
    setError(null);
    
    try {
      await keycloak.register();
    } catch (err) {
      setError('Keycloak registration failed. Using direct method.');
      setTimeout(handleDirectRegister, 1000);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="h-screen w-full flex overflow-hidden">
      <div className="w-1/2 bg-white flex flex-col justify-center px-20">
        <a href="/" className="mb-16">
          <h1 className="text-6xl font-black tracking-tighter text-black cursor-pointer">ParkingLot</h1>
        </a>

        <div className="max-w-md">
          <h2 className="text-4xl font-bold text-black mb-3">Sign In</h2>
          <p className="text-gray-600 mb-8"></p>

          {error && (
            <div className="mb-6 p-4 bg-yellow-50 border border-yellow-200 rounded-lg">
              <div className="flex items-center gap-2">
                <AlertCircle className="h-4 w-4 text-yellow-600" />
                <span className="text-sm text-yellow-600">{error}</span>
              </div>
            </div>
          )}

          <div className="space-y-4">
            <Button
              onClick={handleKeycloakLogin}
              disabled={isLoading}
              className="w-full h-12 bg-blue-600 text-white hover:bg-blue-700 rounded-full font-semibold text-base"
            >
              {isLoading ? (
                <div className="flex items-center gap-2">
                  <Loader className="h-4 w-4 animate-spin" />
                  Connecting...
                </div>
              ) : (
                <div className="flex items-center gap-2">
                  <Key className="h-5 w-5" />
                  Sign in with Keycloak
                </div>
              )}
            </Button>

            <Button
              onClick={handleKeycloakRegister}
              disabled={isLoading}
              variant="outline"
              className="w-full h-12 border-green-600 text-green-600 hover:bg-green-50 rounded-full font-semibold text-base"
            >
              <div className="flex items-center gap-2">
                <UserPlus className="h-5 w-5" />
                Create New Account
              </div>
            </Button>
          </div>

          <div className="mt-6 p-4 bg-gray-100 rounded-lg">
            <div className="flex items-center justify-between text-xs mb-2">
              <span className="text-gray-600">Keycloak Status:</span>
              <span className={`font-medium ${initialized ? 'text-green-600' : 'text-yellow-600'}`}>
                {initialized ? 'Ready' : 'Initializing...'}
              </span>
            </div>
          </div>
        </div>
      </div>

      <div className="w-1/2 relative">
        <img src="/parking-signin.jpg" alt="Parking garage" className="object-cover w-full h-full" />
      </div>
    </div>
  );
}