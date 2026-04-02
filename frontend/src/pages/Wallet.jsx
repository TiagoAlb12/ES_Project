import { useState, useEffect } from 'react';
import { useAuth } from '../hooks/useAuth';
import { useNavigate } from 'react-router-dom';
import { CreditCard, User, Calendar, Lock, CheckCircle, XCircle, Loader2, Euro, Wallet, ArrowRight, ArrowLeft } from 'lucide-react';
import CustomAlert from '../components/ui/alert';
import { trace, SpanStatusCode } from '@opentelemetry/api'; 
import logger from '../observability/logger';
import Navbar from "../components/ui/Navbar";

const tracer = trace.getTracer('parking-app-tracer');

const PRESET_AMOUNTS = [5, 10, 20, 50];

export default function BalanceTopUp() {
  const { token } = useAuth();
  const navigate = useNavigate();

  const [step, setStep] = useState(1);
  const [selectedAmount, setSelectedAmount] = useState(null);
  const [customAmount, setCustomAmount] = useState('');
  const [currentBalance, setCurrentBalance] = useState(null);
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState('');
  const [paymentResult, setPaymentResult] = useState(null);
  const [showAlert, setShowAlert] = useState(false);

  const [cardNumber, setCardNumber] = useState('');
  const [cardName, setCardName] = useState('');
  const [expiryDate, setExpiryDate] = useState('');
  const [cvv, setCvv] = useState('');
  const [isFlipped, setIsFlipped] = useState(false);

  useEffect(() => {
    logger.logPageView('balance_topup_viewed'); 
    fetchBalance();
  }, [token]);

  const fetchBalance = async () => {
    if (!token) return;

    const span = tracer.startSpan('fetch_user_balance');

    try {
      setLoading(true);
      const response = await fetch('/api/balance', {
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
      });

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch balance' }); 
        throw new Error('Failed to fetch balance');
      }

      const data = await response.json();
      setCurrentBalance(data.balance);
      span.setAttribute('balance.fetched', true);
      span.setAttribute('balance.amount', data.balance);
      logger.logEvent('balance_fetch_success', { 'balance.amount': data.balance });
    } catch (err) {
      console.error('Error fetching balance:', err);
      setError('Failed to load balance');
      logger.logError(err, { 'error.context': 'fetch_balance_api_call' });
    } finally {
      setLoading(false);
      span.end(); 
    }
  };

  const handleAmountSelection = (amount) => {
    setSelectedAmount(amount);
    setCustomAmount('');
    logger.logUserAction('topup_amount_selected', { 'amount.type': 'preset', 'amount.value': amount });
  };

  const handleCustomAmount = (value) => {
    const numValue = parseFloat(value);
    if (!isNaN(numValue) && numValue > 0) {
      setSelectedAmount(numValue);
      setCustomAmount(value);
      logger.logUserAction('topup_amount_selected', { 'amount.type': 'custom', 'amount.value': numValue });
    } else {
      setSelectedAmount(null);
      setCustomAmount(value);
    }
  };

  const handleContinueToPayment = () => {
    if (!selectedAmount || selectedAmount <= 0) {
      setShowAlert(true);
      logger.logEvent('topup_continue_failed', { 'reason': 'no_amount_selected' });
      return;
    }
    logger.logClick('continue-to-payment-button', 'topup-flow-navigation', { 'amount.value': selectedAmount });
    setStep(2);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setProcessing(true);
    setError('');

    const span = tracer.startSpan('balance_topup_transaction', { 
      attributes: {
        'topup.amount': selectedAmount,
      }
    });

    logger.logTransactionStart('topup_payment_attempt', { 
      'topup.amount': selectedAmount,
      'card.last4': cardNumber.slice(-4), 
    });

    try {
      const topUpData = {
        amount: selectedAmount,
        cardNumber: cardNumber.replace(/\s/g, ''),
        cardHolderName: cardName,
        expiryDate: expiryDate,
        cvv: cvv
      };

      const response = await fetch('/api/balance/top-up', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(topUpData)
      });

      const result = await response.json();

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: result.error || 'Top-up failed' }); 
        throw new Error(result.error || 'Top-up failed');
      }

      setPaymentResult({
        status: 'SUCCESS',
        transactionId: result.transactionId,
        authorizationCode: result.authorizationCode,
        newBalance: result.newBalance,
        amount: result.amount
      });

      span.setStatus({ code: SpanStatusCode.OK }); 
      span.setAttribute('transaction.id', result.transactionId);
      span.setAttribute('transaction.new_balance', result.newBalance);

      logger.logTransactionSuccess('topup_payment_successful', { 
        'transaction.id': result.transactionId,
        'balance.new': result.newBalance,
      });

      await fetchBalance();

      setTimeout(() => {
        setStep(1);
        setSelectedAmount(null);
        setCustomAmount('');
        setCardNumber('');
        setCardName('');
        setExpiryDate('');
        setCvv('');
        setPaymentResult(null);
      }, 3000);

    } catch (err) {
      console.error('Top-up error:', err);
      setError(err.message || 'Failed to process top-up. Please try again.');
      setPaymentResult({ status: 'FAILED', error: err.message });

      span.recordException(err);
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message }); 
      logger.logTransactionFailure('topup_payment_failed', {
        'topup.amount': selectedAmount,
        'error.message': err.message,
        'error.context': 'topup_api_call',
      });
    } finally {
      setProcessing(false);
      span.end(); 
    }
  };

  const formatCardNumber = (value) => {
    const cleaned = value.replace(/\s/g, '').replace(/[^0-9]/g, '');
    const chunks = cleaned.match(/.{1,4}/g) || [];
    return chunks.join(' ').substr(0, 19);
  };

  const formatExpiryDate = (value) => {
    const cleaned = value.replace(/[^0-9]/g, '');
    if (cleaned.length <= 2) return cleaned;
    return `${cleaned.slice(0, 2)}/${cleaned.slice(2, 4)}`;
  };

  // Step 1: Amount Selection
  if (step === 1) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />

        <CustomAlert
          icon="⚠️"
          title="Attention"
          message="Please select or enter a valid amount"
          onClose={() => setShowAlert(false)}
          isVisible={showAlert}
        />
        <div className="container mx-auto px-4 py-8">
          

          <div className="max-w-2xl mx-auto">
            <div className="text-center mb-8">
              <h1 className="text-4xl font-bold text-black mb-2">Top Up Balance</h1>
              <p className="text-gray-600">Add funds to your account</p>
            </div>

            <div className="bg-gradient-to-br from-gray-800 via-gray-900 to-black rounded-2xl p-6 shadow-2xl mb-8 text-white">
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-gray-400 text-sm mb-1">Current Balance</p>
                  {loading ? (
                    <Loader2 className="h-6 w-6 animate-spin" />
                  ) : (
                    <p className="text-4xl font-bold">€{currentBalance?.toFixed(2) || '0.00'}</p>
                  )}
                </div>
                <Wallet className="h-12 w-12 text-gray-400" />
              </div>
            </div>

            <div className="bg-white rounded-2xl p-6 shadow-lg mb-6">
              <h2 className="text-xl font-semibold mb-4 flex items-center gap-2">
                <Euro className="h-5 w-5" />
                Select Amount
              </h2>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mb-4">
                {PRESET_AMOUNTS.map((amount) => (
                  <button
                    key={amount}
                    onClick={() => handleAmountSelection(amount)}
                    className={`h-20 rounded-xl border-2 font-semibold text-lg transition-all ${
                      selectedAmount === amount && !customAmount
                        ? 'border-black bg-black text-white'
                        : 'border-gray-300 hover:border-black'
                    }`}
                  >
                    €{amount}
                  </button>
                ))}
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  Or enter custom amount
                </label>
                <div className="relative">
                  <span className="absolute left-4 top-1/2 -translate-y-1/2 text-gray-500 text-lg font-semibold">
                    €
                  </span>
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="0.00"
                    value={customAmount}
                    onChange={(e) => handleCustomAmount(e.target.value)}
                    className="w-full h-14 pl-10 pr-4 text-lg border-2 border-gray-300 rounded-xl focus:ring-2 focus:ring-black focus:border-black transition-all"
                  />
                </div>
              </div>
            </div>

            <button
              onClick={handleContinueToPayment}
              disabled={!selectedAmount || selectedAmount <= 0}
              className="w-full h-14 bg-black text-white text-lg font-semibold rounded-xl hover:bg-gray-800 transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
            >
              Continue to Payment
              <ArrowRight className="h-5 w-5" />
            </button>

            {selectedAmount > 0 && (
              <p className="text-center text-gray-600 mt-4">
                You will add <span className="font-bold text-black">€{selectedAmount.toFixed(2)}</span> to your balance
              </p>
            )}
          </div>
        </div>
      </div>
    );
  }

  // Step 2: Payment - NO "Back to Dashboard" button here
  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      
      <div className="container mx-auto px-4 py-8">
        
        <button
          onClick={() => {
            logger.logClick('back-to-amount-selection-button', 'topup-flow-navigation', { 'from.step': 2 });
            setStep(1);
          }}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium"
          disabled={processing}
        >
          <ArrowLeft className="h-4 w-4" />
          Back to amount selection
        </button>

        <div className="max-w-5xl mx-auto">
          <h1 className="text-3xl sm:text-4xl font-bold text-black mb-2">Payment Details</h1>
          <p className="text-gray-600 mb-8">
            Adding <span className="font-semibold">€{selectedAmount.toFixed(2)}</span> to your balance
          </p>

          {paymentResult && (
            <div className={`mb-6 p-6 rounded-xl border-2 ${
              paymentResult.status === 'SUCCESS'
                ? 'bg-green-50 border-green-300'
                : 'bg-red-50 border-red-300'
            }`}>
              <div className="flex items-start gap-4">
                {paymentResult.status === 'SUCCESS' ? (
                  <CheckCircle className="h-8 w-8 text-green-600 flex-shrink-0 mt-1" />
                ) : (
                  <XCircle className="h-8 w-8 text-red-600 flex-shrink-0 mt-1" />
                )}
                <div className="flex-1">
                  <p className="text-lg font-bold text-gray-900 mb-2">
                    {paymentResult.status === 'SUCCESS'
                      ? 'Top-Up Successful'
                      : 'Payment Failed'}
                  </p>
                  {paymentResult.status === 'SUCCESS' ? (
                    <div className="space-y-2 text-sm text-gray-700">
                      <p className="flex items-center gap-2">
                        <Euro className="h-4 w-4" />
                        €{paymentResult.amount?.toFixed(2)} added to your balance
                      </p>
                      <p className="flex items-center gap-2">
                        <Wallet className="h-4 w-4" />
                        New balance: €{paymentResult.newBalance?.toFixed(2)}
                      </p>
                      <p className="text-xs text-gray-500 mt-2">
                        Transaction ID: {paymentResult.transactionId}
                      </p>
                    </div>
                  ) : (
                    <p className="text-sm text-red-700">{paymentResult.error}</p>
                  )}
                </div>
              </div>
            </div>
          )}

          {error && (
            <div className="mb-6 p-4 rounded-lg border-2 bg-red-50 border-red-200 text-red-800">
              <p className="font-semibold">Error</p>
              <p className="text-sm">{error}</p>
            </div>
          )}

          <div className="grid md:grid-cols-2 gap-8">
            <div className="space-y-6">
              <div className="perspective-1000">
                <div
                  className={`relative w-full h-56 transition-transform duration-600 transform-style-3d ${isFlipped ? 'rotate-y-180' : ''}`}
                  style={{ transformStyle: 'preserve-3d' }}
                >
                  <div
                    className="absolute inset-0 bg-gradient-to-br from-gray-800 via-gray-900 to-black rounded-2xl p-6 shadow-2xl backface-hidden"
                    style={{ backfaceVisibility: 'hidden' }}
                  >
                    <div className="flex justify-between items-start mb-8">
                      <div className="w-12 h-8 bg-gradient-to-br from-yellow-400 to-yellow-600 rounded opacity-80"></div>
                      <CreditCard className="h-8 w-8 text-gray-400" />
                    </div>
                    <div className="mb-6">
                      <p className="text-gray-400 text-xs mb-1">Card Number</p>
                      <p className="text-white text-xl font-mono tracking-wider">
                        {cardNumber || '•••• •••• •••• ••••'}
                      </p>
                    </div>
                    <div className="flex justify-between items-end">
                      <div>
                        <p className="text-gray-400 text-xs mb-1">Card Holder</p>
                        <p className="text-white text-sm font-semibold uppercase">
                          {cardName || 'YOUR NAME'}
                        </p>
                      </div>
                      <div>
                        <p className="text-gray-400 text-xs mb-1">Expires</p>
                        <p className="text-white text-sm font-mono">
                          {expiryDate || 'MM/YY'}
                        </p>
                      </div>
                    </div>
                  </div>

                  <div
                    className="absolute inset-0 bg-gradient-to-br from-gray-800 via-gray-900 to-black rounded-2xl shadow-2xl rotate-y-180 backface-hidden"
                    style={{ backfaceVisibility: 'hidden', transform: 'rotateY(180deg)' }}
                  >
                    <div className="w-full h-12 bg-gray-950 mt-6"></div>
                    <div className="px-6 mt-6">
                      <div className="bg-white h-10 flex items-center justify-end px-4">
                        <span className="text-black font-mono text-sm italic">
                          {cvv || '•••'}
                        </span>
                      </div>
                      <p className="text-gray-400 text-xs mt-2">CVV</p>
                    </div>
                  </div>
                </div>
              </div>

              <div className="bg-blue-50 border-2 border-blue-200 rounded-xl p-4">
                <p className="font-semibold text-blue-900 flex items-center gap-2 mb-2">
                  <CreditCard className="h-5 w-5" />
                  Secure Payment
                </p>
                <p className="text-sm text-blue-800">
                  Your payment information is encrypted and secure. The amount will be immediately added to your balance.
                </p>
              </div>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <CreditCard className="inline h-4 w-4 mr-1" />
                  Card Number
                </label>
                <input
                  type="text"
                  placeholder="1234 5678 9012 3456"
                  value={cardNumber}
                  onChange={(e) => setCardNumber(formatCardNumber(e.target.value))}
                  maxLength={19}
                  required
                  disabled={processing}
                  className="w-full h-12 px-4 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black focus:border-black transition-all font-mono"
                />
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <User className="inline h-4 w-4 mr-1" />
                  Card Holder Name
                </label>
                <input
                  type="text"
                  placeholder="JOHN DOE"
                  value={cardName}
                  onChange={(e) => setCardName(e.target.value.toUpperCase())}
                  required
                  disabled={processing}
                  className="w-full h-12 px-4 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black focus:border-black transition-all uppercase"
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-2">
                    <Calendar className="inline h-4 w-4 mr-1" />
                    Expiry Date
                  </label>
                  <input
                    type="text"
                    placeholder="MM/YY"
                    value={expiryDate}
                    onChange={(e) => setExpiryDate(formatExpiryDate(e.target.value))}
                    maxLength={5}
                    required
                    disabled={processing}
                    className="w-full h-12 px-4 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black font-mono text-center"
                  />
                </div>
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-2">
                    <Lock className="inline h-4 w-4 mr-1" />
                    CVV
                  </label>
                  <input
                    type="text"
                    placeholder="123"
                    value={cvv}
                    onChange={(e) => setCvv(e.target.value.replace(/[^0-9]/g, '').slice(0, 3))}
                    maxLength={3}
                    required
                    disabled={processing}
                    onFocus={() => setIsFlipped(true)}
                    onBlur={() => setIsFlipped(false)}
                    className="w-full h-12 px-4 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black font-mono text-center"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={processing || paymentResult?.status === 'SUCCESS'}
                className="w-full h-14 bg-black text-white text-lg font-semibold rounded-lg hover:bg-gray-800 transition-all disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
              >
                {processing ? (
                  <>
                    <Loader2 className="h-5 w-5 animate-spin" />
                    Processing Payment...
                  </>
                ) : paymentResult?.status === 'SUCCESS' ? (
                  <>
                    <CheckCircle className="h-5 w-5" />
                    Payment Successful
                  </>
                ) : (
                  <>
                    Pay €{selectedAmount.toFixed(2)}
                    <ArrowRight className="h-5 w-5" />
                  </>
                )}
              </button>

              <p className="text-xs text-gray-500 text-center mt-4">
                Your payment information is secure and encrypted
              </p>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
}