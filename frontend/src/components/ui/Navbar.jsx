import React, { useState, useEffect } from 'react';
import { Wallet, Calendar } from 'lucide-react';
import { useLocation, Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import UserMenu from '../UserMenu';

// --- Main Navbar Switch ---
const Navbar = () => {
  const location = useLocation();

  const isLandingPage = location.pathname === '/';
  const isAuthPage = location.pathname === '/signin' || location.pathname === '/signup';
  const isDashboard = location.pathname === '/dashboard';
  const isCarsPage = location.pathname === '/cars';
  const isCarFormPage = location.pathname === '/car-form' || location.pathname.startsWith('/car-form/');

  if (isLandingPage) return <LandingNavbar />;
  if (isAuthPage) return <AuthNavbar />;
  if (isDashboard) return <DashboardNavbar />;
  if (isCarsPage || isCarFormPage) return <CarsNavbar />;
  return <AppNavbar />;
};

// --- Cars Navbar ---
const CarsNavbar = () => {
  const [searchTerm, setSearchTerm] = useState('');
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const searchParams = new URLSearchParams(location.search);
  const currentSearch = searchParams.get('search') || '';

  useEffect(() => {
    setSearchTerm(currentSearch);
  }, [currentSearch]);

  const handleSearchChange = (e) => {
    const value = e.target.value;
    setSearchTerm(value);

    const newSearchParams = new URLSearchParams();
    if (value) newSearchParams.set('search', value);
    navigate(`${location.pathname}?${newSearchParams.toString()}`, { replace: true });
  };

  const handleSearchSubmit = (e) => {
    if (e.key === 'Enter') {
      const newSearchParams = new URLSearchParams();
      if (searchTerm) newSearchParams.set('search', searchTerm);
      navigate(`${location.pathname}?${newSearchParams.toString()}`);
    }
  };

  const clearSearch = () => {
    setSearchTerm('');
    navigate(location.pathname);
  };

  return (
    <header className="bg-white border-b border-gray-200 px-4 sm:px-6 lg:px-8 py-4 sticky top-0 z-10 shadow-sm">
      <div className="flex items-center justify-between max-w-7xl mx-auto">
        <Link to="/dashboard">
          <h1 className="text-2xl sm:text-3xl lg:text-4xl font-black tracking-tighter text-black cursor-pointer hover:opacity-80 transition-opacity">
            ParkingLot
          </h1>
        </Link>

        <div className="flex items-center gap-3 sm:gap-6">
          <div className="relative">
            <input
              type="text"
              placeholder="Search car"
              className="px-4 py-2 pl-10 pr-8 border border-gray-300 rounded-full outline-none min-w-[200px] font-medium focus:ring-2 focus:ring-black focus:ring-offset-2"
              value={searchTerm}
              onChange={handleSearchChange}
              onKeyDown={handleSearchSubmit}
            />
            <div className="absolute left-3 top-1/2 transform -translate-y-1/2 text-gray-400">
              <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
              </svg>
            </div>
            {searchTerm && (
              <button
                onClick={clearSearch}
                className="absolute right-3 top-1/2 transform -translate-y-1/2 text-gray-400 hover:text-gray-600"
              >
                <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            )}
          </div>

          {isAuthenticated && (
            <Link
              to="/car-form"
              className="bg-black text-white px-6 py-2 rounded-full font-semibold hover:bg-gray-800 transition-all focus:ring-2 focus:ring-black focus:ring-offset-2"
            >
              Add new car
            </Link>
          )}

          <UserMenu />
        </div>
      </div>
    </header>
  );
};

// --- Landing Navbar ---
const LandingNavbar = () => {
  const { isAuthenticated, login, register } = useAuth();

  return (
    <header className="bg-white border-b border-gray-200 px-4 sm:px-6 lg:px-8 py-4 sticky top-0 z-10 shadow-sm">
      <div className="flex items-center justify-between max-w-7xl mx-auto">
        <Link to="/dashboard">
          <h1 className="text-2xl sm:text-3xl lg:text-4xl font-black tracking-tighter text-black cursor-pointer hover:opacity-80 transition-opacity">
            ParkingLot
          </h1>
        </Link>

        <div className="flex items-center gap-3 sm:gap-4">
          {!isAuthenticated ? (
            <>
              <button
                onClick={login}
                className="bg-black text-white px-4 sm:px-6 py-2 rounded-full font-semibold hover:bg-gray-800 transition-all text-sm sm:text-base focus:ring-2 focus:ring-black focus:ring-offset-2"
              >
                Sign in
              </button>
              <button
                onClick={register}
                className="border-2 border-black bg-transparent text-black px-4 sm:px-6 py-2 rounded-full font-semibold hover:bg-black hover:text-white transition-all text-sm sm:text-base focus:ring-2 focus:ring-black focus:ring-offset-2"
              >
                Sign up
              </button>
            </>
          ) : (
            <UserMenu />
          )}
        </div>
      </div>
    </header>
  );
};

// --- Dashboard Navbar  ---
const DashboardNavbar = () => {
  const { token } = useAuth();
  const [balance, setBalance] = useState(null);
  const [loadingBalance, setLoadingBalance] = useState(true);

  useEffect(() => {
    const fetchBalance = async () => {
      if (!token) return;

      try {
        setLoadingBalance(true);
        const response = await fetch('/api/balance', {
          headers: {
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json',
          },
        });

        if (response.ok) {
          const data = await response.json();
          setBalance(data.balance);
        }
      } catch (err) {
        console.error('Error fetching balance:', err);
      } finally {
        setLoadingBalance(false);
      }
    };

    fetchBalance();
  }, [token]);

  return (
    <header className="bg-white border-b border-gray-200 px-4 sm:px-6 lg:px-8 py-4 sticky top-0 z-10 shadow-sm">
      <div className="flex items-center justify-between max-w-7xl mx-auto">
        <Link to="/dashboard">
          <h1 className="text-2xl sm:text-3xl lg:text-4xl font-black tracking-tighter text-black cursor-pointer hover:opacity-80 transition-opacity">
            ParkingLot
          </h1>
        </Link>

        <div className="flex items-center gap-3 sm:gap-6">
          <Link
            to="/payments"
            className="inline-flex items-center gap-2 text-sm font-medium text-gray-700 hover:text-black transition-colors px-3 py-1.5 rounded-full border border-gray-200 bg-white/90 shadow-sm focus:outline-none focus:ring-2 focus:ring-black focus:ring-offset-2"
          >
            <span className="font-medium">Payments & History</span>
          </Link>

          <Link
            to="/wallet"
            className="inline-flex items-center gap-2 text-sm text-gray-700 hover:text-black transition-colors px-3 py-1.5 rounded-full border border-gray-200 bg-white/90 shadow-sm focus:outline-none focus:ring-2 focus:ring-black focus:ring-offset-2"
            aria-label="Open wallet"
          >
            <Wallet className="h-4 w-4 text-gray-700" />
            {loadingBalance ? (
              <span className="font-medium">Loading...</span>
            ) : (
              <span className="font-medium">
                Wallet - {balance?.toFixed(2) || '0.00'}€
              </span>
            )}
          </Link>

          <Link
            to="/subscription-plans"
            className="inline-flex items-center gap-2 text-sm font-medium text-gray-700 hover:text-black transition-colors px-3 py-1.5 rounded-full border border-gray-200 bg-white/90 shadow-sm focus:outline-none focus:ring-2 focus:ring-black focus:ring-offset-2"
          >
            <Calendar className="h-4 w-4 text-gray-700" />
            <span className="font-medium">Subscription Plans</span>
          </Link>

          <UserMenu />
        </div>
      </div>
    </header>
  );
};

// --- App Navbar ---
const AppNavbar = () => (
  <header className="bg-white border-b border-gray-200 px-4 sm:px-6 lg:px-8 py-4 sticky top-0 z-10 shadow-sm">
    <div className="flex items-center justify-between max-w-7xl mx-auto">
      <Link to="/dashboard">
        <h1 className="text-2xl sm:text-3xl lg:text-4xl font-black tracking-tighter text-black cursor-pointer hover:opacity-80 transition-opacity">
          ParkingLot
        </h1>
      </Link>

      <div className="flex items-center gap-3 sm:gap-6">
        <UserMenu />
      </div>
    </div>
  </header>
);

// --- Auth Navbar ---
const AuthNavbar = () => (
  <header className="bg-white border-b border-gray-200 px-6 py-4">
    <div className="flex items-center justify-between max-w-7xl mx-auto">
      <Link to="/">
        <h1 className="text-2xl font-black tracking-tight text-black hover:opacity-80 transition-opacity">
          ParkingLot
        </h1>
      </Link>
    </div>
  </header>
);

export default Navbar;
