import React from 'react';
import { Button } from "../components/ui/button";
import { useAuth } from '../hooks/useAuth';
import { Shield, Home, LogOut } from 'lucide-react';

export default function Unauthorized() {
  const { logout, user } = useAuth();

  return (
    <div className="min-h-screen bg-gray-50 flex flex-col justify-center items-center px-4">
      <div className="max-w-md w-full text-center">
        <div className="bg-white rounded-2xl shadow-lg p-8 border border-gray-200">
          <div className="w-16 h-16 bg-red-100 rounded-full flex items-center justify-center mx-auto mb-6">
            <Shield className="h-8 w-8 text-red-600" />
          </div>
          
          <h1 className="text-2xl font-bold text-gray-900 mb-4">
            Access Denied
          </h1>
          
          <p className="text-gray-600 mb-2">
            Sorry, <span className="font-semibold">{user?.preferred_username || user?.email}</span> doesn't have permission to access this page.
          </p>
          
          <p className="text-gray-500 text-sm mb-8">
            You don't have the required role to view this content. Please contact your administrator if you believe this is an error.
          </p>

          <div className="space-y-3">
            <Button
              onClick={() => window.location.href = '/'}
              className="w-full bg-black text-white hover:bg-gray-800 rounded-full hover:shadow-lg"
            >
              <Home className="h-4 w-4 mr-2" />
              Go Home
            </Button>
            
            <Button
              onClick={logout}
              variant="outline"
              className="w-full border-gray-300 text-gray-700 hover:bg-gray-50 rounded-full"
            >
              <LogOut className="h-4 w-4 mr-2" />
              Sign Out
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}