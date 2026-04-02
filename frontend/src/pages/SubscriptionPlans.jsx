import { useState, useEffect } from 'react';
import { useAuth } from '../hooks/useAuth';
import { useNavigate, useLocation } from 'react-router-dom';
import Navbar from "../components/ui/Navbar";

import { 
  Check, 
  CreditCard, 
  Calendar, 
  Shield, 
  Zap, 
  ArrowLeft, 
  Loader2, 
  Ban,
  Crown,
  Sparkles,
  MapPin,
  Car,
  Star,
  X,
  AlertTriangle,
  RefreshCw
} from 'lucide-react';

const CustomAlert = ({ icon, title, message, onClose, isVisible }) => {
  useEffect(() => {
    if (isVisible) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = 'unset';
    }

    return () => {
      document.body.style.overflow = 'unset';
    };
  }, [isVisible]);

  if (!isVisible) return null;

  return (
    <div className="fixed inset-0 flex items-center justify-center p-6 z-50 bg-transparent">
      <div className="bg-white rounded-xl shadow-2xl border border-gray-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300 transform transition-all">
        <div className="flex items-start gap-3">
          <div className="flex-shrink-0 text-2xl text-green-500">{icon}</div>
          <div className="flex-1">
            <h3 className="font-semibold text-gray-900 mb-1">{title}</h3>
            <p className="text-gray-600 text-sm">{message}</p>
          </div>
          <button
            onClick={onClose}
            className="flex-shrink-0 text-gray-400 hover:text-gray-600 transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="mt-4 flex justify-end">
          <button
            onClick={onClose}
            className="bg-black text-white px-4 py-2 rounded-lg text-sm font-medium hover:bg-gray-800 transition-colors"
          >
            OK
          </button>
        </div>
      </div>
    </div>
  );
};

const CustomConfirmDialog = ({ isVisible, title, message, onConfirm, onCancel }) => {
  useEffect(() => {
    if (isVisible) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = 'unset';
    }

    return () => {
      document.body.style.overflow = 'unset';
    };
  }, [isVisible]);

  if (!isVisible) return null;

  return (
    <div className="fixed inset-0 flex items-center justify-center p-6 z-50 bg-transparent">
      <div className="bg-white rounded-xl shadow-2xl border border-gray-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300">
        <div className="flex items-start gap-3 mb-4">
          <div className="flex-shrink-0 text-2xl text-yellow-500">
            <AlertTriangle className="h-6 w-6" />
          </div>
          <div className="flex-1">
            <h3 className="font-semibold text-gray-900 mb-1">{title}</h3>
            <p className="text-gray-600 text-sm">{message}</p>
          </div>
        </div>
        <div className="flex gap-3 justify-end">
          <button
            onClick={onCancel}
            className="px-4 py-2 rounded-lg text-sm font-medium border border-gray-300 text-gray-700 hover:bg-gray-50 transition-colors"
          >
            Cancel
          </button>
          <button
            onClick={onConfirm}
            className="bg-red-600 text-white px-4 py-2 rounded-lg text-sm font-medium hover:bg-red-700 transition-colors"
          >
            Confirm Cancel
          </button>
        </div>
      </div>
    </div>
  );
};

const SubscriptionPlans = () => {
  const { token, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  
  const [plans, setPlans] = useState({});
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [currentSubscription, setCurrentSubscription] = useState(null);
  const [error, setError] = useState('');
  const [serviceEnabled, setServiceEnabled] = useState(true);
  const [serviceLoading, setServiceLoading] = useState(true);
  const [showSuccessAlert, setShowSuccessAlert] = useState(false);
  const [showCancelAlert, setShowCancelAlert] = useState(false);
  const [showConfirmDialog, setShowConfirmDialog] = useState(false);
  const [alertMessage, setAlertMessage] = useState('');
  const [dataLoaded, setDataLoaded] = useState(false);
  const [selectedDuration, setSelectedDuration] = useState(1); 

  const calculatePrice = () => {
    const basePrice = Object.values(plans)[0]?.price || 49.99;
    switch(selectedDuration) {
      case 1: return basePrice;
      case 3: return basePrice * 3 * 0.95; 
      case 6: return basePrice * 6 * 0.90; 
      case 12: return basePrice * 12 * 0.85; 
      default: return basePrice;
    }
  };

  const getDurationText = () => {
    switch(selectedDuration) {
      case 1: return '1 Month';
      case 3: return '3 Months';
      case 6: return '6 Months';
      case 12: return '1 Year';
      default: return '1 Month';
    }
  };

  const getDurationDays = () => {
    return selectedDuration * 30;
  };

  const calculatePriceForDuration = (months) => {
    const basePrice = Object.values(plans)[0]?.price || 49.99;
    switch(months) {
      case 1: return basePrice;
      case 3: return basePrice * 3 * 0.95; 
      case 6: return basePrice * 6 * 0.90; 
      case 12: return basePrice * 12 * 0.85;
      default: return basePrice;
    }
  };

  useEffect(() => {
    return () => {
      document.body.style.overflow = 'unset';
    };
  }, []);

  useEffect(() => {
    if (!isAuthenticated) {
      navigate('/signin');
      return;
    }
    
    setError('');
    setServiceEnabled(true);
    setServiceLoading(true);
    setLoading(true);
    
    checkFeatureFlag(); // Check feature flag first
    checkServiceStatus();
  }, [token, isAuthenticated, navigate]);

  const checkServiceStatus = async () => {
    try {
      setServiceLoading(true);
      console.log('Checking subscription service status...');
      
      const response = await fetch('/api/subscriptions/status', {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });
      
      console.log('Status response:', response.status, response.statusText);
      
      if (response.ok) {
        const data = await response.json();
        console.log('Service status data:', data);
        setServiceEnabled(data.serviceEnabled);
        
        if (data.serviceEnabled) {
          await fetchPlans();
          await checkCurrentSubscription();
        } else {
          setError(data.message || 'Subscription service is currently unavailable');
        }
      } else if (response.status === 403) {
        const errorData = await response.json();
        setServiceEnabled(false);
        setError(errorData.message || 'Subscription service not available for your account type');
      } else if (response.status === 503) {
        setServiceEnabled(false);
        setError('Subscription service is currently undergoing maintenance');
      } else {
        setServiceEnabled(false);
        setError('Unable to connect to subscription service');
      }
    } catch (error) {
      console.error('Error checking service status:', error);
      setServiceEnabled(false);
      setError('Service temporarily unavailable. Please try again later.');
    } finally {
      setServiceLoading(false);
      setLoading(false);
      setDataLoaded(true);
    }
  };

  const fetchPlans = async () => {
    try {
      setError('');
      const response = await fetch('/api/subscriptions/plans', {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });
      
      if (response.status === 503) {
        setServiceEnabled(false);
        setError('Subscription service is currently unavailable');
        return;
      }
      
      if (response.status === 403) {
        const errorData = await response.json();
        setServiceEnabled(false);
        setError(errorData.message || 'Subscription service not available for your account');
        return;
      }
      
      if (!response.ok) {
        throw new Error('Failed to fetch plans');
      }
      
      const data = await response.json();
      console.log('Plans API response:', data);
      
      if (data.plans && Object.keys(data.plans).length > 0) {
        setPlans(data.plans);
      } else {
        console.error('No plans found in response:', data);
        setError('No subscription plans available at the moment');
      }
    } catch (error) {
      console.error('Error fetching plans:', error);
      setError('Failed to load subscription plans. Please refresh the page.');
    }
  };

  const checkCurrentSubscription = async () => {
    try {
      console.log('🔍 Checking current subscription...');
      const response = await fetch('/api/subscriptions/my-subscription', {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });
      
      if (response.ok) {
        const data = await response.json();
        console.log('📊 Current subscription data received:', data);
        console.log('📅 Subscription expiry date:', data.endDate || data.validUntil);
        
        if (data.id && data.isActive) {
          setCurrentSubscription(data);
        } else {
          setCurrentSubscription(null);
        }
      } else if (response.status === 404) {
        console.log('ℹ️ 404: No subscription found');
        setCurrentSubscription(null);
      } else {
        console.error('❌ Error checking subscription:', response.status);
      }
    } catch (error) {
      console.error('❌ Error checking subscription:', error);
    }
  };

  const handlePurchase = async (planKey) => {
    const plan = plans[planKey];
    if (!plan) return;

    setProcessing(true);
    setError('');

    try {
      const response = await fetch('/api/subscriptions/purchase', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          plan: planKey,
          durationDays: getDurationDays(), 
          price: calculatePrice(), 
        }),
      });

      const result = await response.json();

      if (response.ok && result.status === 'SUCCESS') {
        setAlertMessage('Premium subscription activated successfully! Redirecting to dashboard...');
        setShowSuccessAlert(true);
        
        await checkCurrentSubscription();
        
        setTimeout(() => {
          setShowSuccessAlert(false);
          navigate('/dashboard');
        }, 3000);
      } else {
        setError(result.message || 'Failed to activate subscription. Please try again.');
      }
    } catch (error) {
      console.error('Purchase error:', error);
      setError('Failed to process subscription. Please check your connection and try again.');
    } finally {
      setProcessing(false);
    }
  };

  const handleCancelClick = () => {
    setShowConfirmDialog(true);
  };

  const handleConfirmCancel = async () => {
    setShowConfirmDialog(false);
    setProcessing(true);
    setError('');

    try {
      const response = await fetch('/api/subscriptions/cancel', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      if (response.ok) {
        setAlertMessage('Premium subscription cancelled successfully. You will retain access until the end of your billing period.');
        setShowCancelAlert(true);

        setTimeout(async () => {
          await checkCurrentSubscription();
          setShowCancelAlert(false);
        }, 3000);
      } else {
        const result = await response.json();
        setError(result.error || 'Failed to cancel subscription. Please try again.');
      }
    } catch (error) {
      console.error('Cancel error:', error);
      setError('Failed to cancel subscription. Please check your connection and try again.');
    } finally {
      setProcessing(false);
    }
  };

  const handleCancelConfirm = () => {
    setShowConfirmDialog(false);
  };

  const formatDate = (dateString) => {
    if (!dateString) return '';
    const date = new Date(dateString);
    return date.toLocaleDateString('en-US', {
      year: 'numeric',
      month: 'long',
      day: 'numeric'
    });
  };

  const handleRetry = () => {
    setError('');
    setLoading(true);
    setServiceLoading(true);
    checkFeatureFlag(); // Re-check feature flag on retry
    checkServiceStatus();
  };

  if (!isAuthenticated) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center">
        <div className="text-center">
          <Loader2 className="h-8 w-8 animate-spin mx-auto mb-4" />
          <p>Redirecting to login...</p>
        </div>
      </div>
    );
  }

  if (serviceLoading || loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center">
        <div className="text-center">
          <Loader2 className="h-8 w-8 animate-spin mx-auto mb-4" />
          <p className="text-gray-600">Loading premium subscription...</p>
        </div>
      </div>
    );
  }

  if (!serviceEnabled && dataLoaded) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <div className="container mx-auto px-4 py-8">
          <button
            onClick={() => navigate('/dashboard')}
            className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to Dashboard
          </button>

          <div className="max-w-2xl mx-auto text-center">
            <div className="bg-yellow-100 rounded-full p-6 w-24 h-24 mx-auto mb-6 flex items-center justify-center">
              <Ban className="h-12 w-12 text-yellow-600" />
            </div>
            
            <h1 className="text-3xl font-bold text-gray-900 mb-4">
              Service Unavailable
            </h1>
            
            <p className="text-lg text-gray-600 mb-8">
              {error || 'The premium subscription service is currently unavailable.'}
            </p>
            
            <div className="bg-blue-50 border border-blue-200 rounded-xl p-6 mb-8 text-left">
              <h3 className="font-semibold text-blue-800 mb-2">What you can do:</h3>
              <ul className="text-blue-700 space-y-1">
                <li>• Continue using pay-per-session parking</li>
                <li>• Check back later for premium subscription availability</li>
                <li>• Contact support if you need immediate assistance</li>
              </ul>
            </div>

            <div className="flex gap-4 justify-center">
              <button
                onClick={handleRetry}
                className="bg-black text-white px-6 py-3 rounded-lg font-semibold hover:bg-gray-800 transition-colors"
              >
                Try Again
              </button>
              <button
                onClick={() => navigate('/dashboard')}
                className="bg-gray-200 text-gray-700 px-6 py-3 rounded-lg font-semibold hover:bg-gray-300 transition-colors"
              >
                Return to Dashboard
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 relative">
       <Navbar />
      
      <CustomAlert
        icon="✅"
        title="Success"
        message={alertMessage}
        onClose={() => setShowSuccessAlert(false)}
        isVisible={showSuccessAlert}
      />
      
      <CustomAlert
        icon="ℹ️"
        title="Subscription Cancelled"
        message={alertMessage}
        onClose={() => setShowCancelAlert(false)}
        isVisible={showCancelAlert}
      />

      <CustomConfirmDialog
        isVisible={showConfirmDialog}
        title="Cancel Subscription"
        message="Are you sure you want to cancel your premium subscription? You will lose access to permanent parking spaces at the end of your billing period."
        onConfirm={handleConfirmCancel}
        onCancel={handleCancelConfirm}
      />

      <div className="container mx-auto px-4 py-8">
       

        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-12">
            <div className="inline-flex items-center gap-2 bg-yellow-100 text-yellow-800 px-4 py-2 rounded-full text-sm font-medium mb-4">
              <Crown className="h-4 w-4" />
              PREMIUM ACCESS
            </div>
            <h1 className="text-4xl font-bold text-black mb-4">
              Premium Parking Subscription
            </h1>
            <p className="text-xl text-gray-600 max-w-2xl mx-auto">
              Unlock permanent parking spaces, priority access, and exclusive premium benefits.
            </p>
          </div>

          {error && (
            <div className="mb-6 p-4 bg-red-50 border border-red-200 rounded-xl text-red-700 flex items-center justify-between">
              <span>{error}</span>
              <button
                onClick={handleRetry}
                className="text-red-700 hover:text-red-900 font-medium text-sm"
              >
                Retry
              </button>
            </div>
          )}

          {currentSubscription?.isActive && (
            <div className="bg-green-50 border border-green-200 rounded-xl p-6 mb-8">
              <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
                <div className="flex-1">
                  <h3 className="text-lg font-semibold text-green-800 mb-2 flex items-center gap-2">
                    <Check className="h-5 w-5" />
                    🎉 You have an active premium subscription!
                  </h3>
                  <div className="text-green-700 space-y-1">
                    <p>
                      <strong>Plan:</strong> Premium Plan
                    </p>
                    <p>
                      <strong>Status:</strong> Active until {formatDate(currentSubscription.endDate)}
                    </p>
                    <p>
                      <strong>Price:</strong> €{currentSubscription.price} for {currentSubscription.durationDays} days
                    </p>
                    <p className="text-sm mt-2">
                      ✅ You now have access to permanent parking spaces and premium benefits
                    </p>
                  </div>
                </div>
                <div className="flex gap-3">
                  <button
                    onClick={() => {
                      const plan = Object.values(plans)[0];
                      console.log('🔄 Navigating to renew-subscription with:', { plan, selectedDuration });
                      navigate('/renew-subscription', { 
                        state: { 
                          plan: plan,
                          selectedDuration: selectedDuration
                        } 
                      });
                    }}
                    className="bg-yellow-500 text-yellow-900 px-6 py-2 rounded-lg font-semibold hover:bg-yellow-600 transition-colors flex items-center gap-2"
                  >
                    <RefreshCw className="h-4 w-4" />
                    Renew Subscription
                  </button>
                  <button
                    onClick={() => navigate('/dashboard')}
                    className="bg-green-600 text-white px-6 py-2 rounded-lg font-semibold hover:bg-green-700 transition-colors"
                  >
                    Go to Dashboard
                  </button>
                  <button
                    onClick={handleCancelClick}
                    disabled={processing}
                    className="bg-red-600 text-white px-6 py-2 rounded-lg font-semibold hover:bg-red-700 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    {processing ? 'Processing...' : 'Cancel Subscription'}
                  </button>
                </div>
              </div>
            </div>
          )}

          {Object.keys(plans).length > 0 && (
            <div className="bg-white rounded-2xl p-8 shadow-lg border border-gray-200 mb-8 max-w-4xl mx-auto">
              <div className="text-center mb-6">
                <h2 className="text-2xl font-bold text-gray-900 mb-2 flex items-center justify-center gap-2">
                  <Calendar className="h-6 w-6 text-indigo-600" />
                  {currentSubscription?.isActive ? 'Choose Renewal Period' : 'Choose Your Subscription Period'}
                </h2>
                <p className="text-gray-600">
                  {currentSubscription?.isActive ? 'Extend your subscription and save more' : 'Save more with longer subscriptions'}
                </p>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                <button
                  onClick={() => setSelectedDuration(1)}
                  className={`relative rounded-xl border-2 p-6 text-center transition-all hover:shadow-lg ${
                    selectedDuration === 1
                      ? 'border-indigo-600 bg-indigo-50 shadow-lg scale-105'
                      : 'border-gray-200 bg-white hover:border-indigo-300'
                  }`}
                >
                  {selectedDuration === 1 && (
                    <div className="absolute top-3 right-3">
                      <Check className="h-6 w-6 text-indigo-600" />
                    </div>
                  )}
                  <div className="text-lg font-bold text-gray-900 mb-2">1 Month</div>
                  <div className="text-3xl font-bold text-gray-900 mb-2">
                    €{calculatePriceForDuration(1).toFixed(2)}
                  </div>
                  <div className="text-sm text-gray-500">Standard rate</div>
                </button>

                <button
                  onClick={() => setSelectedDuration(3)}
                  className={`relative rounded-xl border-2 p-6 text-center transition-all hover:shadow-lg ${
                    selectedDuration === 3
                      ? 'border-indigo-600 bg-indigo-50 shadow-lg scale-105'
                      : 'border-gray-200 bg-white hover:border-indigo-300'
                  }`}
                >
                  {selectedDuration === 3 && (
                    <div className="absolute top-3 right-3">
                      <Check className="h-6 w-6 text-indigo-600" />
                    </div>
                  )}
                  <div className="flex items-center justify-center gap-2 mb-2">
                    <div className="text-lg font-bold text-gray-900">3 Months</div>
                  </div>
                  <span className="inline-block px-3 py-1 bg-green-100 text-green-700 text-xs font-bold rounded-full mb-2">
                    SAVE 5%
                  </span>
                  <div className="text-3xl font-bold text-gray-900 mb-2">
                    €{calculatePriceForDuration(3).toFixed(2)}
                  </div>
                  <div className="text-sm text-gray-500">
                    €{((Object.values(plans)[0]?.price || 49.99) * 3 * 0.05).toFixed(2)} saved
                  </div>
                </button>

                <button
                  onClick={() => setSelectedDuration(6)}
                  className={`relative rounded-xl border-2 p-6 text-center transition-all hover:shadow-lg ${
                    selectedDuration === 6
                      ? 'border-indigo-600 bg-indigo-50 shadow-lg scale-105'
                      : 'border-gray-200 bg-white hover:border-indigo-300'
                  }`}
                >
                  {selectedDuration === 6 && (
                    <div className="absolute top-3 right-3">
                      <Check className="h-6 w-6 text-indigo-600" />
                    </div>
                  )}
                  <div className="flex items-center justify-center gap-2 mb-2">
                    <div className="text-lg font-bold text-gray-900">6 Months</div>
                  </div>
                  <span className="inline-block px-3 py-1 bg-green-100 text-green-700 text-xs font-bold rounded-full mb-2">
                    SAVE 10%
                  </span>
                  <div className="text-3xl font-bold text-gray-900 mb-2">
                    €{calculatePriceForDuration(6).toFixed(2)}
                  </div>
                  <div className="text-sm text-gray-500">
                    €{((Object.values(plans)[0]?.price || 49.99) * 6 * 0.10).toFixed(2)} saved
                  </div>
                </button>

                <button
                  onClick={() => setSelectedDuration(12)}
                  className={`relative rounded-xl border-2 p-6 text-center transition-all hover:shadow-lg ${
                    selectedDuration === 12
                      ? 'border-indigo-600 bg-indigo-50 shadow-lg scale-105'
                      : 'border-gray-200 bg-white hover:border-indigo-300'
                  }`}
                >
                  {selectedDuration === 12 && (
                    <div className="absolute top-3 right-3">
                      <Check className="h-6 w-6 text-indigo-600" />
                    </div>
                  )}
                  <div className="bg-gradient-to-r from-yellow-400 to-orange-500 text-yellow-900 text-xs font-bold px-3 py-1 rounded-full mb-2 inline-block">
                    BEST VALUE
                  </div>
                  <div className="flex items-center justify-center gap-2 mb-2">
                    <div className="text-lg font-bold text-gray-900">1 Year</div>
                  </div>
                  <span className="inline-block px-3 py-1 bg-green-100 text-green-700 text-xs font-bold rounded-full mb-2">
                    SAVE 15%
                  </span>
                  <div className="text-3xl font-bold text-gray-900 mb-2">
                    €{calculatePriceForDuration(12).toFixed(2)}
                  </div>
                  <div className="text-sm text-gray-500">
                    €{((Object.values(plans)[0]?.price || 49.99) * 12 * 0.15).toFixed(2)} saved
                  </div>
                </button>
              </div>

              <p className="text-center text-gray-600 text-sm mt-6">
                💡 All subscriptions include the same premium features. Longer periods = bigger savings!
              </p>
            </div>
          )}

          <div className="grid md:grid-cols-1 gap-8 mb-16 max-w-md mx-auto">
            {Object.entries(plans).map(([key, plan]) => (
              <div
                key={key}
                className="bg-white rounded-2xl shadow-2xl overflow-hidden border-2 border-yellow-400 transform hover:scale-105 transition-all duration-300 hover:shadow-2xl"
              >
                <div className="bg-gradient-to-r from-yellow-400 to-orange-500 text-yellow-900 text-center py-4 font-bold text-sm uppercase tracking-wide">
                  ⭐ RECOMMENDED PLAN
                </div>
                
                <div className="p-8">
                  <div className="flex items-center justify-between mb-6">
                    <div className="inline-flex items-center justify-center p-3 rounded-xl bg-gradient-to-r from-yellow-400 to-orange-500 text-white">
                      <Crown className="h-8 w-8" />
                    </div>
                    <div className="text-right">
                      <div className="text-sm text-gray-500 mb-1">{getDurationText()}</div>
                      <div className="text-4xl font-bold text-gray-900">€{calculatePrice().toFixed(2)}</div>
                      <div className="text-gray-600">
                        {selectedDuration === 1 ? 'per month' : `€${(calculatePrice() / selectedDuration).toFixed(2)}/month`}
                      </div>
                      {selectedDuration > 1 && (
                        <div className="text-xs text-green-600 font-semibold mt-1">
                          Save {selectedDuration === 3 ? '5' : selectedDuration === 6 ? '10' : '15'}%
                        </div>
                      )}
                    </div>
                  </div>
                  
                  <h3 className="text-3xl font-bold text-gray-900 mb-2">
                    {plan.name}
                  </h3>
                  
                  <p className="text-gray-600 mb-6 text-lg">
                    Perfect for daily commuters and premium users
                  </p>

                  <ul className="space-y-4 mb-8">
                    {plan.features && plan.features.map((feature, index) => (
                      <li key={index} className="flex items-start gap-3 text-gray-700">
                        <Check className="h-6 w-6 text-green-500 flex-shrink-0 mt-0.5" />
                        <span className="text-base">{feature}</span>
                      </li>
                    ))}
                  </ul>
                  <button
                    onClick={() => {
                      navigate('/subscription-payment', { 
                        state: { 
                          plan: {
                            key: key,
                            name: plan.name,
                            price: calculatePrice(), 
                            durationDays: getDurationDays(), 
                            features: plan.features
                          },
                          selectedDuration: selectedDuration
                        }
                      })
                    }}
                    disabled={processing || currentSubscription?.isActive}
                    className="w-full py-4 px-6 rounded-xl font-bold text-lg transition-all duration-200 bg-gradient-to-r from-yellow-400 to-orange-500 text-yellow-900 hover:from-yellow-500 hover:to-orange-600 transform hover:scale-105 disabled:opacity-50 disabled:cursor-not-allowed disabled:transform-none shadow-lg hover:shadow-xl"
                  >
                    {processing ? (
                      <Loader2 className="h-6 w-6 animate-spin mx-auto" />
                    ) : currentSubscription?.isActive ? (
                      'Current Plan'
                    ) : (
                      `Subscribe Now - €${calculatePrice().toFixed(2)}`
                    )}
                  </button>
                  
                  <p className="text-center text-gray-500 text-sm mt-4">
                    Cancel anytime • {getDurationText()} billing cycle
                  </p>
                </div>
              </div>
            ))}
          </div>

          {Object.keys(plans).length === 0 && !loading && (
            <div className="text-center py-12">
              <div className="bg-yellow-100 rounded-full p-6 w-24 h-24 mx-auto mb-6 flex items-center justify-center">
                <Ban className="h-12 w-12 text-yellow-600" />
              </div>
              <h3 className="text-xl font-semibold text-gray-900 mb-2">
                No Subscription Plans Available
              </h3>
              <p className="text-gray-600">
                There are currently no subscription plans available. Please check back later.
              </p>
            </div>
          )}

          <div className="bg-white rounded-2xl p-8 shadow-lg border border-gray-200 mb-12">
            <h2 className="text-3xl font-bold text-center mb-12">Premium Benefits</h2>
            <div className="grid md:grid-cols-3 gap-8">
              <div className="text-center">
                <div className="bg-yellow-100 rounded-full p-4 w-20 h-20 mx-auto mb-4 flex items-center justify-center">
                  <MapPin className="h-10 w-10 text-yellow-600" />
                </div>
                <h3 className="font-semibold text-xl mb-3">Permanent Parking</h3>
                <p className="text-gray-600">
                  Reserve dedicated parking spaces for your exclusive long-term use.
                </p>
              </div>
              
              <div className="text-center">
                <div className="bg-green-100 rounded-full p-4 w-20 h-20 mx-auto mb-4 flex items-center justify-center">
                  <Zap className="h-10 w-10 text-green-600" />
                </div>
                <h3 className="font-semibold text-xl mb-3">Priority Access</h3>
                <p className="text-gray-600">
                  Get first access to premium spots in high-demand locations and times.
                </p>
              </div>
              
              <div className="text-center">
                <div className="bg-purple-100 rounded-full p-4 w-20 h-20 mx-auto mb-4 flex items-center justify-center">
                  <Shield className="h-10 w-10 text-purple-600" />
                </div>
                <h3 className="font-semibold text-xl mb-3">Premium Coverage</h3>
                <p className="text-gray-600">
                  Enhanced vehicle protection and dedicated 24/7 premium support.
                </p>
              </div>
            </div>
          </div>

          <div className="bg-gray-50 rounded-2xl p-8">
            <h2 className="text-2xl font-bold text-center mb-8">Frequently Asked Questions</h2>
            <div className="grid md:grid-cols-2 gap-6 max-w-4xl mx-auto">
              <div className="bg-white p-6 rounded-lg border border-gray-200">
                <h3 className="font-semibold text-gray-900 mb-2">Can I cancel anytime?</h3>
                <p className="text-gray-600 text-sm">
                  Yes! Cancel your premium subscription anytime. Access continues until the end of your billing period.
                </p>
              </div>
              
              <div className="bg-white p-6 rounded-lg border border-gray-200">
                <h3 className="font-semibold text-gray-900 mb-2">What happens to my permanent parking space?</h3>
                <p className="text-gray-600 text-sm">
                  If you cancel, your permanent parking space will be released at the end of your billing period.
                </p>
              </div>
              
              <div className="bg-white p-6 rounded-lg border border-gray-200">
                <h3 className="font-semibold text-gray-900 mb-2">Are there any hidden fees?</h3>
                <p className="text-gray-600 text-sm">
                  No hidden fees. The price you see is what you pay. Taxes are included.
                </p>
              </div>
              
              <div className="bg-white p-6 rounded-lg border border-gray-200">
                <h3 className="font-semibold text-gray-900 mb-2">How do I reserve a permanent space?</h3>
                <p className="text-gray-600 text-sm">
                  After subscribing, go to any parking zone and use the "Create Permanent Reservation" feature.
                </p>
              </div>
            </div>
          </div>

          <div className="mt-8 text-center">
            <p className="text-gray-600 mb-4">
              Need help with your premium subscription? Contact our support team.
            </p>
            <button
              onClick={() => navigate('/support')}
              className="bg-gray-200 text-gray-700 px-6 py-2 rounded-lg font-semibold hover:bg-gray-300 transition-colors"
            >
              Contact Support
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export default SubscriptionPlans;