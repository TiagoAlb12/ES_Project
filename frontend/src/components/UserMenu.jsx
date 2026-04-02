import React, { useState, useRef, useEffect } from 'react';
import { useAuth } from '../hooks/useAuth';
import { ChevronDown, User, Shield, LogOut, Settings, Car, Calendar, CreditCard, Loader } from 'lucide-react';

const UserMenu = () => {
  const { user, logout, isAdmin, isSecurity, isRegistered } = useAuth();
  const [isOpen, setIsOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) {
        setIsOpen(false);
      }
    };

    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleLogout = async () => {
    setIsLoggingOut(true);
    setIsOpen(false);
    
    try {
      await logout();
    } catch (error) {
      console.error('Logout failed:', error);
      setIsLoggingOut(false);
    }
  };

  const getUserRoleBadge = () => {
    if (isAdmin()) return { text: 'Admin', color: 'bg-red-100 text-red-800' };
    if (isSecurity()) return { text: 'Security', color: 'bg-blue-100 text-blue-800' };
    if (isRegistered()) return { text: 'User', color: 'bg-green-100 text-green-800' };
    return { text: 'Guest', color: 'bg-gray-100 text-gray-800' };
  };

  const roleBadge = getUserRoleBadge();

  if (!user) {
    return (
      <button
        onClick={() => window.location.href = '/signin'}
        className="inline-flex items-center justify-center gap-2 rounded-full border-2 border-black bg-transparent px-4 py-2 text-sm font-medium hover:bg-black hover:text-white transition-all focus:outline-none focus:ring-2 focus:ring-black focus:ring-offset-2"
      >
        <User className="h-4 w-4" />
        <span className="hidden sm:inline">Sign In</span>
      </button>
    );
  }

  return (
    <>
      {isLoggingOut && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white rounded-lg p-6 text-center">
            <Loader className="h-8 w-8 animate-spin text-blue-600 mx-auto mb-4" />
            <p className="text-gray-700">Signing out...</p>
          </div>
        </div>
      )}

      <div className="relative z-[1000]" ref={menuRef}>
        <button
          onClick={() => setIsOpen(!isOpen)}
          disabled={isLoggingOut}
          className="flex items-center space-x-2 bg-white border border-gray-300 rounded-full px-3 py-2 hover:bg-gray-50 transition-colors focus:outline-none focus:ring-2 focus:ring-black focus:ring-offset-2 disabled:opacity-50"
        >
          <User className="h-5 w-5 text-gray-600" />
          <span className="text-sm font-medium text-gray-700 max-w-32 truncate">
            {user.username}
          </span>
          <span className={`text-xs px-2 py-1 rounded-full ${roleBadge.color}`}>
            {roleBadge.text}
          </span>
          <ChevronDown className={`h-4 w-4 text-gray-500 transition-transform ${isOpen ? 'rotate-180' : ''}`} />
        </button>

        {isOpen && (
          <div className="absolute right-0 mt-2 w-64 bg-white rounded-lg shadow-lg border border-gray-200 py-2 z-[1100] zIndex:999999">
            <div className="px-4 py-2 border-b border-gray-100">
              <p className="text-sm font-medium text-gray-900 truncate">
                {user.name}
              </p>
              <p className="text-xs text-gray-500 truncate">{user.email}</p>
            </div>

            <div className="border-b border-gray-100">
              <a
                href="/cars"
                className="flex items-center space-x-2 px-4 py-2 text-sm text-gray-700 hover:bg-gray-50"
                onClick={() => setIsOpen(false)}
              >
                <Car className="h-4 w-4" />
                <span>My Cars</span>
              </a>
              <a
                href="/reservations"
                className="flex items-center space-x-2 px-4 py-2 text-sm text-gray-700 hover:bg-gray-50"
                onClick={() => setIsOpen(false)}
              >
                <Calendar className="h-4 w-4" />
                <span>Reservations</span>
              </a>
              <a
                href="/payments"
                className="flex items-center space-x-2 px-4 py-2 text-sm text-gray-700 hover:bg-gray-50"
                onClick={() => setIsOpen(false)}
              >
                <CreditCard className="h-4 w-4" />
                <span>Payments</span>
              </a>
            </div>

            {isAdmin() && (
              <div className="border-b border-gray-100">
                <div className="px-4 py-2">
                  <div className="flex items-center space-x-2 mb-2">
                    <Shield className="h-4 w-4 text-gray-400" />
                    <span className="text-sm font-medium text-gray-700">Admin</span>
                  </div>
                  <a
                    href="/ad"
                    className="block pl-6 py-1 text-sm text-gray-600 hover:text-gray-900 hover:bg-gray-50 rounded"
                    onClick={() => setIsOpen(false)}
                  >
                    Admin Panel
                  </a>
                </div>
              </div>
            )}

            <button
              onClick={handleLogout}
              disabled={isLoggingOut}
              className="flex items-center space-x-2 w-full px-4 py-2 text-sm text-red-600 hover:bg-red-50 disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {isLoggingOut ? (
                <Loader className="h-4 w-4 animate-spin" />
              ) : (
                <LogOut className="h-4 w-4" />
              )}
              <span>{isLoggingOut ? 'Signing Out...' : 'Sign Out'}</span>
            </button>
          </div>
        )}
      </div>
    </>
  );
};

export default UserMenu;