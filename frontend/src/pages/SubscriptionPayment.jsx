import { useState, useEffect } from 'react';
import { useAuth } from '../hooks/useAuth';
import { useNavigate, useLocation } from 'react-router-dom';
import { 
  Check, 
  ArrowLeft, 
  Loader2,
  Shield,
  AlertTriangle,
  X,
  Crown,
  Wallet,
  RefreshCw, 
  Calendar, 
  Clock 
} from 'lucide-react';
import { trace, SpanStatusCode } from '@opentelemetry/api'; 
import logger from '../observability/logger'; 

const tracer = trace.getTracer('parking-app-tracer');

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
      <div className="bg-white rounded-xl shadow-2xl border border-gray-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300">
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
      <div className="bg-white rounded-xl shadow-2xl border border-orange-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300">
        <div className="flex items-start gap-3 mb-4">
          <AlertTriangle className="h-6 w-6 text-orange-500 flex-shrink-0" />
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
            className="bg-green-600 text-white px-4 py-2 rounded-lg text-sm font-medium hover:bg-green-700 transition-colors"
          >
            Confirm
          </button>
        </div>
      </div>
    </div>
  );
};


const SubscriptionPayment = () => {
  const { token, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);
  
  const paymentMethod = 'wallet';
  
  const [userBalance, setUserBalance] = useState(0);
  const [subscriptionPlan, setSubscriptionPlan] = useState(null);
  const [selectedDuration, setSelectedDuration] = useState(location.state?.selectedDuration || 1); 
  
  const isRenewal = false;
  const currentSubscription = null;
  
  const [showSuccessAlert, setShowSuccessAlert] = useState(false);
  const [showErrorAlert, setShowErrorAlert] = useState(false);
  const [showInsufficientBalance, setShowInsufficientBalance] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [alertMessage, setAlertMessage] = useState('');

  useEffect(() => {
    logger.logPageView('subscription_payment_viewed');

    if (!isAuthenticated) {
      navigate('/signin');
      return;
    }

    const planFromState = location.state?.plan;
    const durationFromState = location.state?.selectedDuration;
    
    if (planFromState) {
      setSubscriptionPlan(planFromState);
    }
    
    if (durationFromState) {
      setSelectedDuration(durationFromState);
    }

    if (location.state?.plan) {
      setSubscriptionPlan(location.state.plan);
      loadUserBalance();
    } else {
      logger.logError(new Error('No plan data in navigation state'), { 'error.context': 'subscription_payment_missing_plan' });
      navigate('/subscription-plans');
    }
  }, [isAuthenticated, navigate, location]);

  const loadUserBalance = async () => {
    const span = tracer.startSpan('fetch_user_wallet_balance'); 
    try {
      const balanceResponse = await fetch('/api/balance', {
        headers: {
          'Authorization': `Bearer ${token}`,
        }
      });
      
      if (balanceResponse.ok) {
        const balanceData = await balanceResponse.json();
        setUserBalance(balanceData.balance || 0);
        span.setStatus({ code: SpanStatusCode.OK });
        span.setAttribute('balance.amount', balanceData.balance || 0);
        logger.logEvent('wallet_balance_loaded', { 'balance.amount': balanceData.balance || 0 }); 
      } else {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch balance' });
        throw new Error('Failed to fetch balance');
      }
    } catch (err) {
      console.error('Error loading balance:', err);
      span.recordException(err);
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message });
      logger.logError(err, { 'error.context': 'load_user_balance_api' }); 
    } finally {
      setLoading(false);
      span.end(); 
    }
  };

  const calculatePrice = () => {
   
    const basePrice = subscriptionPlan?.price || 49.99; 
    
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

  const handleConfirmPayment = () => {
    logger.logClick('confirm_payment_button', 'subscription_payment', { 'price': calculatePrice().toFixed(2) }); 

    setError('');
    
    const finalPrice = calculatePrice();
    
    if (userBalance < finalPrice) {
      setShowInsufficientBalance(true);
      logger.logEvent('payment_failed_insufficient_balance', { 'needed': finalPrice.toFixed(2), 'available': userBalance.toFixed(2) }); 
      return;
    }
    
    setShowConfirm(true);
  };

  const handleProcessPayment = async () => {
    setProcessing(true);
    setShowConfirm(false);

    const finalPrice = calculatePrice();
    const finalDurationDays = getDurationDays();

    const span = tracer.startSpan('subscription_purchase_transaction'); 
    span.setAttribute('plan.key', subscriptionPlan.key);
    span.setAttribute('price.final', finalPrice);
    span.setAttribute('payment.method', 'wallet');
    logger.logTransactionStart('subscription_purchase_start', { 'plan.key': subscriptionPlan.key, 'price': finalPrice.toFixed(2), 'duration.days': finalDurationDays }); // ADICIONADO: Log de início

    try {
~      span.addEvent('debit_wallet_attempt');
      const debitResponse = await fetch('/api/balance/debit', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          amount: finalPrice,
          description: `Premium Subscription - ${subscriptionPlan.name}`,
          reference: `SUB-${subscriptionPlan.key}-${Date.now()}`
        }),
      });

      const debitResult = await debitResponse.json();

      if (!debitResponse.ok || !debitResult.success) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: debitResult.error || 'Wallet debit failed' });
        throw new Error(debitResult.error || 'Payment processing failed');
      }

      span.addEvent('wallet_debit_success', { 'transaction.id': debitResult.transactionId });
      const transactionId = debitResult.transactionId;
      const authorizationCode = debitResult.authorizationCode;

    
      span.addEvent('subscription_activation_attempt');
      await activateSubscription(transactionId, 'Wallet Balance', authorizationCode, finalPrice, finalDurationDays, span);
      span.addEvent('subscription_activation_success');
      
      setUserBalance(prev => prev - finalPrice);

      setSuccess(true);
      setProcessing(false);
      setAlertMessage('Premium subscription activated successfully!');
      setShowSuccessAlert(true);
      
      span.setStatus({ code: SpanStatusCode.OK });
      logger.logTransactionSuccess('subscription_purchase_success', { 'transaction.id': transactionId, 'new.balance': (userBalance - finalPrice).toFixed(2) }); // ADICIONADO: Log sucesso

      setTimeout(() => {
        navigate('/dashboard', { 
          state: { 
            subscriptionActivated: true,
            planName: subscriptionPlan.name 
          } 
        });
      }, 2500);

    } catch (error) {
      console.error('Payment error:', error);
      span.recordException(error);
      span.setStatus({ code: SpanStatusCode.ERROR, message: error.message });
      logger.logTransactionFailure('subscription_purchase_failed', { 'error.message': error.message, 'plan.key': subscriptionPlan.key }); 
      
      setAlertMessage(error.message || 'Payment failed. Please try again.');
      setShowErrorAlert(true);
      setProcessing(false);
    } finally {
      span.end(); 
    }
  };

  const activateSubscription = async (transactionId, paymentMethod, authorizationCode, price, durationDays, parentSpan) => {
    const span = tracer.startSpan('activate_subscription_api', { parent: parentSpan }); 
    
    try {
      const subscriptionResponse = await fetch('/api/subscriptions/purchase', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          plan: subscriptionPlan.key,
          durationDays: durationDays,
          price: price,
        }),
      });

      const subscriptionResult = await subscriptionResponse.json();

      if (!subscriptionResponse.ok || subscriptionResult.status !== 'SUCCESS') {
        span.setStatus({ code: SpanStatusCode.ERROR, message: subscriptionResult.message || 'Activation failed' });
        throw new Error(subscriptionResult.message || 'Subscription activation failed');
      }
      
      span.setStatus({ code: SpanStatusCode.OK });
      span.addEvent('subscription_activated_in_backend');

      try {
        const paymentResponse = await fetch('/api/payments', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${token}`,
          },
          body: JSON.stringify({
            transactionId: transactionId,
            licensePlate: 'SUBSCRIPTION',
            zoneName: 'Premium Subscription',
            zoneLocation: 'Digital Service',
            entryTime: new Date().toISOString(),
            exitTime: new Date().toISOString(),
            timestamp: new Date().toISOString(),
            duration: `${durationDays} days`,
            hourlyRate: 0,
            amount: price,
            paymentMethod: paymentMethod,
            authorizationCode: authorizationCode,
          }),
        });

        if (!paymentResponse.ok) {
          console.warn('Payment record not saved, but subscription activated');
          logger.logWarning('payment_record_not_saved', { 'transaction.id': transactionId });
        }
      } catch (paymentErr) {
        console.warn('Error saving payment record:', paymentErr);
        logger.logError(paymentErr, { 'error.context': 'save_payment_record_api' });
      }

    } catch (error) {
      span.recordException(error);
      throw error; 
    } finally {
      span.end();
    }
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

  const getDaysRemaining = () => 15;
  const getNewExpiryDate = () => new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
  
  if (loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center">
        <div className="text-center">
          <Loader2 className="h-8 w-8 animate-spin mx-auto mb-4" />
          <p className="text-gray-600">Loading payment page...</p>
        </div>
      </div>
    );
  }

  if (!subscriptionPlan) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center">
        <div className="text-center">
          <AlertTriangle className="h-8 w-8 text-yellow-500 mx-auto mb-4" />
          <p className="text-gray-600">No subscription plan selected</p>
          <button
            onClick={() => navigate('/subscription-plans')}
            className="mt-4 bg-black text-white px-6 py-2 rounded-lg font-semibold hover:bg-gray-800 transition-colors"
          >
            Choose a Plan
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      {processing && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white rounded-2xl p-8 max-w-sm w-full mx-4 text-center animate-in zoom-in duration-300">
            <Loader2 className="h-16 w-16 animate-spin mx-auto mb-4 text-yellow-500" />
            <h3 className="text-2xl font-bold text-gray-900 mb-2">
              Processing Payment...
            </h3>
            <p className="text-gray-600">
              Please wait while we process your subscription
            </p>
            <div className="mt-4 flex justify-center gap-1">
              <div className="w-2 h-2 bg-yellow-500 rounded-full animate-bounce"></div>
              <div className="w-2 h-2 bg-yellow-500 rounded-full animate-bounce" style={{animationDelay: '0.1s'}}></div>
              <div className="w-2 h-2 bg-yellow-500 rounded-full animate-bounce" style={{animationDelay: '0.2s'}}></div>
            </div>
          </div>
        </div>
      )}

      <CustomAlert
        icon="✅"
        title="Success"
        message={alertMessage}
        onClose={() => {
          setShowSuccessAlert(false);
          navigate('/dashboard');
        }}
        isVisible={showSuccessAlert}
      />

      <CustomAlert
        icon="❌"
        title="Payment Failed"
        message={alertMessage}
        onClose={() => setShowErrorAlert(false)}
        isVisible={showErrorAlert}
      />

      {showInsufficientBalance && (
        <div className="fixed inset-0 flex items-center justify-center p-6 z-50 bg-transparent">
          <div className="bg-white rounded-xl shadow-2xl border border-red-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300">
            <div className="flex items-start gap-3 mb-4">
              <Wallet className="h-6 w-6 text-red-500 flex-shrink-0" />
              <div className="flex-1">
                <h3 className="font-semibold text-gray-900 mb-2">Insufficient Balance</h3>
                <p className="text-gray-600 text-sm mb-4">
                  You don't have enough balance to complete this subscription.
                </p>
                
                <div className="bg-gray-50 rounded-lg p-3 space-y-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-gray-600">Your Balance:</span>
                    <span className="font-semibold">€{userBalance.toFixed(2)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-gray-600">Required:</span>
                    <span className="font-semibold text-red-600">€{calculatePrice().toFixed(2)}</span>
                  </div>
                  <div className="flex justify-between pt-2 border-t font-bold">
                    <span className="text-gray-900">Need to Add:</span>
                    <span className="text-red-600">€{(calculatePrice() - userBalance).toFixed(2)}</span>
                  </div>
                </div>
              </div>
            </div>
            
            <div className="flex gap-3">
              <button
                onClick={() => setShowInsufficientBalance(false)}
                className="flex-1 px-4 py-2 rounded-lg text-sm font-medium border border-gray-300 text-gray-700 hover:bg-gray-50 transition-colors"
              >
                Cancel
              </button>
              <button
                onClick={() => {
                  logger.logClick('top_up_wallet_button', 'navigation_from_payment');
                  navigate('/wallet');
                }}
                className="flex-1 bg-blue-600 text-white px-4 py-2 rounded-lg text-sm font-medium hover:bg-blue-700 transition-colors flex items-center justify-center gap-2"
              >
                <Wallet className="h-4 w-4" />
                Top Up Wallet
              </button>
            </div>
          </div>
        </div>
      )}

      {showConfirm && (
        <div className="fixed inset-0 flex items-center justify-center p-6 z-50 bg-transparent">
          <div className="bg-white rounded-xl shadow-2xl border border-orange-200 p-6 max-w-sm w-full mx-auto animate-in zoom-in duration-300">
            <div className="flex items-start gap-3 mb-4">
              <AlertTriangle className="h-6 w-6 text-orange-500 flex-shrink-0" />
              <div className="flex-1">
                <h3 className="font-semibold text-gray-900 mb-2">
                  Confirm Subscription
                </h3>
                <p className="text-gray-600 text-sm mb-4">
                  Are you sure you want to purchase this subscription?
                </p>
                
                <div className="bg-gray-50 rounded-lg p-3 space-y-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-gray-600">Plan:</span>
                    <span className="font-semibold">{subscriptionPlan.name}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-gray-600">Duration:</span>
                    <span className="font-semibold text-indigo-600">{getDurationText()}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-gray-600">Payment Method:</span>
                    <span className="font-semibold">Wallet Balance</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-gray-600">Your Balance:</span>
                    <span className="font-semibold">€{userBalance.toFixed(2)}</span>
                  </div>
                  <div className="flex justify-between pt-2 border-t font-bold">
                    <span className="text-gray-900">Amount to pay:</span>
                    <span className="text-2xl font-bold text-orange-600">
                      €{calculatePrice().toFixed(2)}
                    </span>
                  </div>
                  <div className="flex justify-between text-sm">
                    <span className="text-gray-600">Balance After:</span>
                    <span className={`font-semibold ${userBalance >= calculatePrice() ? 'text-green-600' : 'text-red-600'}`}>
                      €{(userBalance - calculatePrice()).toFixed(2)}
                    </span>
                  </div>
                </div>
              </div>
            </div>
            
            <div className="flex gap-3">
              <button
                onClick={() => setShowConfirm(false)}
                className="flex-1 px-4 py-2 rounded-lg text-sm font-medium border border-gray-300 text-gray-700 hover:bg-gray-50 transition-colors"
                disabled={processing}
              >
                Cancel
              </button>
              <button
                onClick={handleProcessPayment}
                className="flex-1 bg-green-600 text-white px-4 py-2 rounded-lg text-sm font-medium hover:bg-green-700 transition-colors flex items-center justify-center gap-2"
                disabled={processing}
              >
                {processing ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <Check className="h-4 w-4" />
                )}
                {processing ? 'Processing...' : 'Confirm & Pay'}
              </button>
            </div>
          </div>
        </div>
      )}

      <div className="container mx-auto px-4 py-8">
        <button
          onClick={() => navigate('/subscription-plans')}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Plans
        </button>

        <div className="max-w-4xl mx-auto">
          <div className="text-center mb-8">
            <div className="inline-flex items-center gap-2 bg-yellow-100 text-yellow-800 px-4 py-2 rounded-full text-sm font-medium mb-4">
              <Crown className="h-4 w-4" />
              {isRenewal ? 'PREMIUM MEMBER' : 'PREMIUM SUBSCRIPTION'}
            </div>
            <h1 className="text-4xl font-bold text-gray-900 mb-2">
              {isRenewal ? 'Renew Your Subscription' : 'Complete Your Subscription'}
            </h1>
            <p className="text-xl text-gray-600">
              {isRenewal ? 'Continue enjoying premium benefits' : 'Choose your preferred payment method'}
            </p>
          </div>

          <div className="grid lg:grid-cols-2 gap-8">
            <div className="bg-white rounded-2xl p-8 shadow-lg border border-gray-200">
              <h2 className="text-2xl font-bold text-gray-900 mb-6 flex items-center gap-3">
                {isRenewal && <Calendar className="h-6 w-6" />}
                {isRenewal ? 'Current Subscription' : 'Order Summary'}
              </h2>
              
              {isRenewal && currentSubscription && (
                <div className="space-y-6">
                  <div className={`rounded-xl p-5 ${getDaysRemaining() <= 7 ? 'bg-gradient-to-r from-red-50 to-orange-50 border-2 border-red-300' : 'bg-gradient-to-r from-green-50 to-emerald-50 border-2 border-green-300'}`}>
                    <div className="flex items-center justify-between mb-3">
                      <div className="flex items-center gap-2">
                        <Calendar className={`h-5 w-5 ${getDaysRemaining() <= 7 ? 'text-red-600' : 'text-green-600'}`} />
                        <span className={`text-sm font-bold uppercase tracking-wide ${getDaysRemaining() <= 7 ? 'text-red-800' : 'text-green-800'}`}>
                          {getDaysRemaining() <= 7 ? '⚠️ Expiring Soon' : '✅ Active Subscription'}
                        </span>
                      </div>
                      <div className="text-right">
                        <div className={`text-3xl font-bold ${getDaysRemaining() <= 7 ? 'text-red-600' : 'text-green-600'}`}>
                          {getDaysRemaining()}
                        </div>
                        <div className={`text-xs font-medium ${getDaysRemaining() <= 7 ? 'text-red-700' : 'text-green-700'}`}>
                          days left
                        </div>
                      </div>
                    </div>
                    <p className={`text-sm font-medium ${getDaysRemaining() <= 7 ? 'text-red-700' : 'text-green-700'}`}>
                      {getDaysRemaining() <= 7 ? '🔔 Renew now to continue enjoying premium benefits!' : '🎉 Your premium access is active'}
                    </p>
                  </div>

                  <div className="bg-blue-50 rounded-xl p-5 border border-blue-200">
                    <h3 className="text-sm font-bold text-blue-900 mb-3 uppercase tracking-wide">Current Plan</h3>
                    <div className="space-y-3">
                      <div className="flex justify-between items-center">
                        <span className="text-blue-700 font-medium">Plan Name:</span>
                        <span className="font-bold text-blue-900">{currentSubscription.plan}</span>
                      </div>
                      <div className="flex justify-between items-center">
                        <span className="text-blue-700 font-medium">Expires On:</span>
                        <span className="font-bold text-blue-900">{formatDate(currentSubscription.validUntil)}</span>
                      </div>
                    </div>
                  </div>

                  <div className="bg-gradient-to-br from-yellow-50 to-orange-50 rounded-xl p-6 border-2 border-yellow-300 shadow-lg">
                    <h3 className="text-lg font-bold text-gray-900 mb-4 flex items-center gap-2">
                      <RefreshCw className="h-5 w-5 text-yellow-600" />
                      Renewal Preview
                    </h3>
                    <div className="space-y-3">
                      <div className="flex justify-between items-center">
                        <span className="text-yellow-700 font-medium">Selected Duration:</span>
                        <span className="text-xl font-bold text-indigo-700">
                          {getDurationText()}
                        </span>
                      </div>
                      <div className="flex justify-between items-center">
                        <span className="text-yellow-700 font-medium">New Expiry Date:</span>
                        <span className="text-xl font-bold text-green-700">
                          {formatDate(getNewExpiryDate())}
                        </span>
                      </div>
                      <div className="flex justify-between items-center">
                        <span className="text-yellow-700 font-medium">Extension:</span>
                        <span className="text-2xl font-bold text-yellow-600">+{getDurationText()}</span>
                      </div>
                    </div>
                  </div>

                  <div className="bg-white rounded-xl p-4 border-2 border-gray-300">
                    <div className="flex justify-between items-center">
                      <span className="text-gray-700 font-semibold">Renewal Price:</span>
                      <span className="text-3xl font-bold text-gray-900">€{calculatePrice().toFixed(2)}</span>
                    </div>
                    <div className="text-center mt-2">
                      <span className="text-sm text-gray-600">for {getDurationText()}</span>
                    </div>
                    <button
                      onClick={() => navigate('/subscription-plans')}
                      className="w-full mt-3 px-4 py-2 rounded-lg text-sm font-medium border border-indigo-300 text-indigo-700 hover:bg-indigo-50 transition-colors"
                    >
                      Choose Different Duration
                    </button>
                  </div>
                </div>
              )}
              
              {!isRenewal && (
                <div className="space-y-6 mb-8">
                  <div className="flex justify-between items-center pb-4 border-b">
                    <div>
                      <span className="font-semibold text-gray-900 text-lg">{subscriptionPlan.name}</span>
                      <p className="text-sm text-gray-600 mt-1">{getDurationText()} billing cycle</p>
                      {selectedDuration > 1 && (
                        <p className="text-xs text-green-600 font-semibold mt-1">
                          Save {selectedDuration === 3 ? '5' : selectedDuration === 6 ? '10' : '15'}% with this plan!
                        </p>
                      )}
                    </div>
                    <div className="text-right">
                      <span className="text-3xl font-bold text-gray-900">€{calculatePrice().toFixed(2)}</span>
                      {selectedDuration > 1 && (
                        <p className="text-xs text-gray-500 mt-1">
                          €{(calculatePrice() / selectedDuration).toFixed(2)}/month
                        </p>
                      )}
                    </div>
                  </div>
                  
                  <div className="space-y-3">
                    <h3 className="font-semibold text-gray-900">Includes:</h3>
                    <ul className="space-y-2">
                      {subscriptionPlan.features && subscriptionPlan.features.map((feature, index) => (
                        <li key={index} className="flex items-center gap-3 text-gray-600">
                          <Check className="h-5 w-5 text-green-500 flex-shrink-0" />
                          <span>{feature}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                  
                  <button
                    onClick={() => navigate('/subscription-plans')}
                    className="w-full px-4 py-2 rounded-lg text-sm font-medium border border-indigo-300 text-indigo-700 hover:bg-indigo-50 transition-colors"
                  >
                    Choose Different Duration
                  </button>
                </div>
              )}

              <div className="bg-gray-50 rounded-xl p-4 mb-4">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-sm font-medium text-gray-600 flex items-center gap-2">
                    <Wallet className="h-4 w-4" />
                    Your Balance
                  </span>
                  <span className={`text-lg font-bold ${userBalance >= calculatePrice() ? 'text-green-600' : 'text-red-600'}`}>
                    €{userBalance.toFixed(2)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-600">After Payment</span>
                  <span className={`text-lg font-bold ${userBalance >= calculatePrice() ? 'text-green-600' : 'text-red-600'}`}>
                    €{(userBalance - calculatePrice()).toFixed(2)}
                  </span>
                </div>
              </div>

              <div className="bg-blue-50 rounded-xl p-4">
                <div className="flex justify-between items-center text-lg">
                  <span className="font-semibold text-gray-900">Total Today</span>
                  <span className="text-2xl font-bold text-gray-900">€{calculatePrice().toFixed(2)}</span>
                </div>
                <p className="text-sm text-gray-600 mt-2">
                  {isRenewal 
                    ? `Your subscription will be extended by ${getDurationText()}.`
                    : `You will have premium access for ${getDurationText()}.`
                  }
                </p>
              </div>
            </div>

            <div className="bg-white rounded-2xl p-8 shadow-lg border border-gray-200">
              <h2 className="text-2xl font-bold text-gray-900 mb-6 flex items-center gap-3">
                {isRenewal ? <RefreshCw className="h-6 w-6" /> : <Wallet className="h-6 w-6" />}
                {isRenewal ? 'Extend Subscription' : 'Payment Method'}
              </h2>

              <div className="space-y-6">
                {error && (
                  <div className="p-4 bg-red-50 border border-red-200 rounded-lg text-red-700 text-sm">
                    <div className="flex items-center gap-2">
                      <AlertTriangle className="h-4 w-4" />
                      {error}
                    </div>
                  </div>
                )}

                <div className="border-2 border-blue-500 bg-blue-50 rounded-xl p-6">
                  <div className="flex items-center gap-3 mb-4">
                    {isRenewal ? <Clock className="h-6 w-6 text-blue-600" /> : <Wallet className="h-6 w-6 text-blue-600" />}
                    <div className="flex-1">
                      <h3 className="font-semibold text-gray-900 text-lg">
                        {isRenewal ? `${getDurationText()} Extension` : 'Wallet Balance'}
                      </h3>
                      <p className="text-sm text-gray-600">
                        {isRenewal 
                          ? `Extend your premium access for ${getDurationText()}`
                          : 'Payment will be deducted from your available balance'
                        }
                      </p>
                    </div>
                  </div>
                  
                  <div className="bg-white rounded-lg p-4 space-y-2">
                    <div className="flex justify-between items-center">
                      <span className="text-gray-600">Current Balance:</span>
                      <span className="text-xl font-bold text-gray-900">€{userBalance.toFixed(2)}</span>
                    </div>
                    <div className="flex justify-between items-center">
                      <span className="text-gray-600">{isRenewal ? 'Extension Cost:' : 'Subscription Cost:'}</span>
                      <span className="text-xl font-bold text-red-600">-€{calculatePrice().toFixed(2)}</span>
                    </div>
                    <div className="border-t pt-2 flex justify-between items-center">
                      <span className="text-gray-900 font-semibold">Balance After:</span>
                      <span className={`text-2xl font-bold ${userBalance >= calculatePrice() ? 'text-green-600' : 'text-red-600'}`}>
                        €{(userBalance - calculatePrice()).toFixed(2)}
                      </span>
                    </div>
                  </div>
                  
                  {userBalance < calculatePrice() && (
                    <div className="mt-4 p-3 bg-red-50 border border-red-200 rounded-lg">
                      <p className="text-sm text-red-800 font-medium flex items-center gap-2">
                        <AlertTriangle className="h-4 w-4" />
                        Insufficient balance. Please top up your wallet to continue.
                      </p>
                      <button
                        onClick={() => {
                          logger.logClick('insufficient_balance_top_up_button', 'navigation_from_payment');
                          navigate('/wallet');
                        }}
                        className="mt-2 w-full bg-blue-600 text-white py-2 px-4 rounded-lg text-sm font-medium hover:bg-blue-700 transition-colors flex items-center justify-center gap-2"
                      >
                        <Wallet className="h-4 w-4" />
                        Top Up Wallet
                      </button>
                    </div>
                  )}
                </div>

                <div className="bg-blue-50 border border-blue-200 rounded-xl p-4">
                  <div className="flex items-start gap-3">
                    <Shield className="h-5 w-5 text-blue-600 flex-shrink-0 mt-0.5" />
                    <div>
                      <p className="text-sm text-blue-800 font-medium mb-1">Secure Payment</p>
                      <p className="text-xs text-blue-600">
                        Payment will be deducted directly from your wallet balance.
                      </p>
                    </div>
                  </div>
                </div>

                <button
                  onClick={handleConfirmPayment}
                  disabled={processing || success || userBalance < calculatePrice()}
                  className="w-full bg-gradient-to-r from-yellow-400 to-orange-500 text-yellow-900 py-5 px-6 rounded-xl font-bold text-lg hover:from-yellow-500 hover:to-orange-600 transition-all duration-200 transform hover:scale-105 disabled:opacity-50 disabled:cursor-not-allowed disabled:transform-none shadow-lg hover:shadow-xl flex items-center justify-center gap-3"
                >
                  {processing ? (
                    <>
                      <Loader2 className="h-5 w-5 animate-spin" />
                      {isRenewal ? 'Processing Renewal...' : 'Processing Payment...'}
                    </>
                  ) : success ? (
                    <>
                      <Check className="h-5 w-5" />
                      {isRenewal ? 'Renewal Successful' : 'Payment Successful'}
                    </>
                  ) : userBalance < calculatePrice() ? (
                    <>
                      <Wallet className="h-5 w-5" />
                      Insufficient Balance
                    </>
                  ) : isRenewal ? (
                    <>
                      <RefreshCw className="h-5 w-5" />
                      Renew for €{calculatePrice().toFixed(2)}
                    </>
                  ) : (
                    <>
                      <Crown className="h-5 w-5" />
                      Pay €{calculatePrice().toFixed(2)} Now
                    </>
                  )}
                </button>

                <p className="text-center text-xs text-gray-500">
                  {isRenewal 
                    ? `By renewing, you agree to extend your subscription for ${getDurationText()}`
                    : 'By completing this payment, you agree to our Terms of Service and Privacy Policy'
                  }
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default SubscriptionPayment;