import { useState, useEffect } from "react";
import { Button } from "../components/ui/button";
import { Input } from "../components/ui/input";
import {
  ArrowRight,
  MapPin,
  Loader2,
  CreditCard,
  User,
  Calendar,
  Lock,
  CheckCircle,
  XCircle,
  Clock,
  Euro,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import CustomAlert from '../components/ui/alert';
import { trace, SpanStatusCode } from '@opentelemetry/api';
import logger from '../observability/logger';

const tracer = trace.getTracer('parking-app-tracer');

export default function Unregister() {
  const { token } = useAuth()

  const [step, setStep] = useState(1)
  const [selectedPark, setSelectedPark] = useState("")
  const [parkingZones, setParkingZones] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [processing, setProcessing] = useState(false)
  const [paymentResult, setPaymentResult] = useState(null)

  const [licensePlate, setLicensePlate] = useState("")
  const [cardNumber, setCardNumber] = useState("")
  const [cardName, setCardName] = useState("")
  const [expiryDate, setExpiryDate] = useState("")
  const [cvv, setCvv] = useState("")
  const [isFlipped, setIsFlipped] = useState(false)

  const [showAlert, setShowAlert] = useState(false);

  const MAX_HOLD_AMOUNT = 50.0;

  const isParkingZoneOpen = (zone) => {
    if (!zone.openTime || !zone.closeTime) return true;
    
    const now = new Date();
    const currentTime = now.getHours() * 60 + now.getMinutes();
    
    const [openHour, openMinute] = zone.openTime.split(':').map(Number);
    const [closeHour, closeMinute] = zone.closeTime.split(':').map(Number);
    
    const openTimeInMinutes = openHour * 60 + openMinute;
    const closeTimeInMinutes = closeHour * 60 + closeMinute;
    
    if (closeTimeInMinutes < openTimeInMinutes) {
      return currentTime >= openTimeInMinutes || currentTime < closeTimeInMinutes;
    }
    
    return currentTime >= openTimeInMinutes && currentTime < closeTimeInMinutes;
  };

  const getNextOpeningTime = (zone) => {
    if (!zone.openTime || !zone.closeTime) return null;
    
    const now = new Date();
    const currentTime = now.getHours() * 60 + now.getMinutes();
    const [openHour, openMinute] = zone.openTime.split(':').map(Number);
    const openTimeInMinutes = openHour * 60 + openMinute;
    
    if (currentTime < openTimeInMinutes) {
      return `${zone.openTime} today`;
    } else {
      const tomorrow = new Date(now);
      tomorrow.setDate(tomorrow.getDate() + 1);
      return `${zone.openTime} tomorrow`;
    }
  };

  useEffect(() => {
    logger.logPageView('quick_parking_entry_viewed');
    fetchParkingZones()
  }, [])

  const fetchParkingZones = async () => {
    const span = tracer.startSpan('fetch_parking_zones');

    try {
      setLoading(true);
      const response = await fetch("/api/parkingzone", {
        method: "GET",
        headers: {
          'Content-Type': 'application/json',
        },
      });

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch zones' });
        throw new Error(`Failed to fetch parking zones: ${response.status}`);
      }

      const data = await response.json();
      console.log(data)
      
      const openZones = Array.isArray(data) 
        ? data.filter(zone => isParkingZoneOpen(zone) && zone.availableSpaces > 0)
        : [];
      
      const zonesWithStatus = Array.isArray(data) ? data.map(zone => ({
        ...zone,
        isOpen: isParkingZoneOpen(zone),
        nextOpening: isParkingZoneOpen(zone) ? null : getNextOpeningTime(zone)
      })) : [];
      
      setParkingZones(zonesWithStatus);
      setOpenParkingZones(openZones);
      setLoading(false);
      span.setStatus({ code: SpanStatusCode.OK });
      logger.logEvent('parking_zones_fetch_success', { 
        'zone.count': data.length,
        'open.zones': openZones.length,
        'total.zones': data.length
      });
    } catch (err) {
      console.error("Error fetching parking zones:", err);
      setError("Failed to load parking zones");
      setLoading(false);
      span.recordException(err);
      logger.logError(err, { 'error.context': 'fetch_parking_zones_api' });
    } finally {
      span.end();
    }
  };

  const validateCardName = (name) => {
    if (!name.trim()) return 'Cardholder name is required';
    if (name.trim().length < 2) return 'Name must be at least 2 characters';
    if (!/^[a-zA-Z\s\-'.]+$/.test(name.trim())) return 'Name can only contain letters, spaces, hyphens, and apostrophes';
    return '';
  };

  const validateExpiryDate = (date) => {
    if (!date.trim()) return 'Expiry date is required';
    
    const dateRegex = /^(0[1-9]|1[0-2])\/([0-9]{2})$/;
    if (!dateRegex.test(date)) return 'Invalid format (MM/YY)';
    
    const [month, year] = date.split('/');
    const currentYear = new Date().getFullYear() % 100;
    const currentMonth = new Date().getMonth() + 1;
    
    const expiryYear = parseInt(year);
    const expiryMonth = parseInt(month);
    
    if (expiryYear < currentYear || 
        (expiryYear === currentYear && expiryMonth < currentMonth)) {
      return 'Card has expired';
    }
    
    return '';
  };

  const handleBlur = (field) => {
    setTouched(prev => ({ ...prev, [field]: true }));
    
    let error = '';
    switch (field) {
      case 'cardName':
        error = validateCardName(cardName);
        break;
      case 'expiryDate':
        error = validateExpiryDate(expiryDate);
        break;
    }
    
    setErrors(prev => ({ ...prev, [field]: error }));
  };

  const handleParkSelection = () => {
    if (!selectedPark) {
      setShowAlert(true);
      logger.logEvent('park_selection_failed', { 'reason': 'no_zone_selected' });
      return;
    }
    logger.logClick('continue-to-payment-button', 'navigation', { 'zone.id': selectedPark });
    setStep(2);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setProcessing(true);
    setError("");

    const span = tracer.startSpan('quick_entry_transaction');
    span.setAttribute('parking.zone.id', selectedPark);
    span.setAttribute('plate.last4', licensePlate.slice(-4));

    logger.logTransactionStart('quick_entry_authorization_attempt', {
      'parking.zone.id': selectedPark,
      'plate.number': licensePlate,
    });

    try {
      // 1. ✅ Criar entrada com autorização
      const entryData = {
        amount: MAX_HOLD_AMOUNT,
        currency: "EUR",
        cardNumber: cardNumber.replace(/\s/g, ''),
        cardHolderName: cardName,
        expiryDate: expiryDate,
        cvv: cvv,
        licensePlate: licensePlate,
        parkingZoneId: selectedPark,
      };

      const entryResponse = await fetch('/api/parking/entry', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        },
        body: JSON.stringify(entryData),
      });

      const entryResult = await entryResponse.json()

      if (!entryResponse.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: entryResult.error || 'Failed to authorize card' });
        throw new Error(entryResult.error || 'Failed to create parking entry')
      }

      console.log("✅ Parking entry created:", entryResult)
      span.addEvent('card_authorized', { 'transaction.id': entryResult.transactionId });

      // 2. ✅ Criar ParkingPass para utilizador não registado
      console.log("🔄 Creating unregistered ParkingPass...")
      
      const passResponse = await fetch(`/api/parkingpass/unregistered/zone/${selectedPark}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({
          licensePlate: licensePlate
        })
      })

      if (!passResponse.ok) {
        const passError = await passResponse.text()
        console.error("❌ Failed to create ParkingPass:", passError)
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to assign space' });
        throw new Error('Failed to assign parking space')
      }

      const passResult = await passResponse.json()
      console.log("✅ ParkingPass created:", passResult)
      span.addEvent('space_assigned', { 'space.number': passResult.spaceNumber });

      // 3. ✅ Guardar no localStorage COM passId
      const activeParkingData = {
        entryId: entryResult.id,
        passId: passResult.passId, // ✨ IMPORTANTE: guardar ID do ParkingPass
        licensePlate: licensePlate,
        parkingZoneId: selectedPark,
        spaceId: passResult.spaceId,
        spaceNumber: passResult.spaceNumber,
        transactionId: entryResult.transactionId,
        authorizationCode: entryResult.authorizationCode,
        holdAmount: entryResult.holdAmount,
        entryTime: passResult.entryTime || entryResult.entryTime,
        cardLast4: entryResult.cardLast4
      }

      console.log("💾 Saving to localStorage:", activeParkingData)

      try {
        localStorage.setItem('activeParking', JSON.stringify(activeParkingData))
      } catch (storageErr) {
        console.warn("localStorage not available:", storageErr);
      }

      // 4. ✅ Mostrar sucesso
      setPaymentResult({
        status: 'AUTHORIZED',
        transactionId: entryResult.transactionId,
        authorizationCode: entryResult.authorizationCode,
        spaceNumber: passResult.spaceNumber
      })
      
      span.setStatus({ code: SpanStatusCode.OK });
      span.setAttribute('parking.space.number', passResult.spaceNumber);
      
      logger.logTransactionSuccess('quick_entry_authorization_successful', {
        'parking.zone.id': selectedPark,
        'space.number': passResult.spaceNumber,
        'hold.amount': MAX_HOLD_AMOUNT,
      });

      setTimeout(() => {
        window.location.href = "/active-parking"
      }, 2500)

    } catch (err) {
      console.error('❌ Entry creation error:', err)
      setError(err.message || 'Failed to create parking entry. Please try again.')
      setPaymentResult({ status: 'FAILED', error: err.message })
      
      span.recordException(err);
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message });
      logger.logTransactionFailure('quick_entry_authorization_failed', {
        'parking.zone.id': selectedPark,
        'error.message': err.message,
      });
    } finally {
      setProcessing(false);
      span.end();
    }
  };

  const formatLicensePlate = (value) => {
    const cleaned = value.replace(/[^A-Za-z0-9]/g, "").toUpperCase();
    if (cleaned.length <= 2) return cleaned;
    if (cleaned.length <= 4)
      return `${cleaned.slice(0, 2)}-${cleaned.slice(2)}`;
    return `${cleaned.slice(0, 2)}-${cleaned.slice(2, 4)}-${cleaned.slice(
      4,
      6
    )}`;
  };

  const formatCardNumber = (value) => {
    const cleaned = value.replace(/\s/g, "").replace(/[^0-9]/g, "");
    const chunks = cleaned.match(/.{1,4}/g) || [];
    return chunks.join(" ").substr(0, 19);
  };

  const formatExpiryDate = (value) => {
    const cleaned = value.replace(/[^0-9]/g, "");
    if (cleaned.length <= 2) return cleaned;
    return `${cleaned.slice(0, 2)}/${cleaned.slice(2, 4)}`;
  };

  const selectedZone = parkingZones.find(
    (z) => z.id === parseInt(selectedPark)
  );

  const closedParkingZones = parkingZones.filter(zone => !zone.isOpen);

  if (step === 1) {
    return (
      <div className="min-h-screen w-full flex flex-col overflow-hidden">
        <CustomAlert
          icon="⚠️"
          title="Attention"
          message="Please select a parking zone!"
          onClose={() => setShowAlert(false)}
          isVisible={showAlert}
        />
        <div className="flex-1 bg-white flex flex-col justify-center items-center px-6 sm:px-8 py-12 relative">
          <a href="/" className="absolute top-6 sm:top-8 left-6 sm:left-8">
            <h1 className="text-3xl sm:text-4xl lg:text-5xl font-bold tracking-tight text-black cursor-pointer hover:opacity-80 transition-opacity">
              ParkingLot
            </h1>
          </a>

          <div className="w-full max-w-2xl mt-12 sm:mt-16">
            <h2 className="text-2xl sm:text-3xl lg:text-4xl font-bold text-black mb-6 sm:mb-8 text-center text-balance">
              Quick parking entry
            </h2>
            <p className="text-gray-600 text-center mb-8 text-sm sm:text-base">
              Select your parking zone and authorize payment
            </p>

            <div>
              <label className="block text-sm font-semibold text-gray-700 mb-3">
                <MapPin className="inline h-4 w-4 mr-1" />
                Select parking zone
              </label>
              {loading ? (
                <div className="flex items-center justify-center h-16 border-2 border-gray-200 rounded-2xl">
                  <Loader2 className="h-6 w-6 animate-spin text-gray-400" />
                </div>
              ) : error ? (
                <div className="text-red-600 text-sm text-center p-4 border-2 border-red-200 rounded-2xl">
                  {error}
                </div>
              ) : openParkingZones.length === 0 ? (
                <div className="text-center p-6 border-2 border-gray-200 rounded-2xl">
                  <AlertCircle className="h-8 w-8 text-orange-500 mx-auto mb-3" />
                  <p className="text-gray-700 font-medium mb-2">No parking zones currently open</p>
                  <p className="text-gray-500 text-sm mb-4">
                    Check back during operating hours
                  </p>
                  {closedParkingZones.length > 0 && (
                    <div className="bg-orange-50 border border-orange-200 rounded-lg p-4">
                      <h4 className="text-sm font-semibold text-orange-800 mb-2">
                        Currently Closed Parking Zones ({closedParkingZones.length})
                      </h4>
                      <div className="space-y-2">
                        {closedParkingZones.map(zone => (
                          <div key={zone.id} className="text-xs text-orange-700 flex items-start gap-2">
                            <Clock className="h-3 w-3 mt-0.5 flex-shrink-0" />
                            <div>
                              <span className="font-medium">{zone.name}</span> - 
                              Opens at {zone.nextOpening}
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              ) : (
                <>
                  <select
                    data-testid="zone-select"
                    value={selectedPark}
                    onChange={(e) => setSelectedPark(e.target.value)}
                    className="w-full h-14 sm:h-16 text-lg border-2 border-black rounded-2xl px-4 focus:ring-2 focus:ring-black transition-all appearance-none bg-white cursor-pointer mb-6"
                    aria-label="Select parking zone"
                  >
                    <option value="">Choose a parking zone...</option>
                    {parkingZones.map((zone) => (
                      <option key={zone.id} value={zone.id}>
                        {zone.name} - {zone.location} ({zone.capacity} spaces)
                      </option>
                    ))}
                  </select>

                  {closedParkingZones.length > 0 && (
                    <div className="mb-4 p-3 bg-gray-50 border border-gray-200 rounded-lg">
                      <p className="text-sm text-gray-600 flex items-center gap-2">
                        <AlertCircle className="h-4 w-4" />
                        {closedParkingZones.length} parking {closedParkingZones.length === 1 ? 'zone is' : 'zones are'} currently closed
                      </p>
                    </div>
                  )}

                  <Button
                    data-testid="continue-to-payment"
                    onClick={handleParkSelection}
                    disabled={!selectedPark}
                    className="w-full h-14 bg-black text-white text-lg font-semibold rounded-2xl hover:bg-gray-800 transition-all disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    Continue to Payment
                    <ArrowRight className="ml-2 h-5 w-5" />
                  </Button>
                </>
              )}
            </div>
          </div>
        </div>

        <div className="h-64 sm:h-80 lg:h-96 relative w-full">
          <img
            src="/parkingMain.jpg"
            alt="Parking lot overview"
            className="object-cover w-full h-full"
          />
          <div className="absolute inset-0 bg-gradient-to-t from-black/30 to-transparent" />
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      <div className="container mx-auto px-4 py-8">
        <button
          onClick={() => setStep(1)}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium"
          disabled={processing}
        >
          ← Back to parking selection
        </button>

        <div className="max-w-5xl mx-auto">
          <h1 className="text-3xl sm:text-4xl font-bold text-black mb-2">
            Payment Authorization
          </h1>
          <p className="text-gray-600 mb-8">
            Selected:{" "}
            <span className="font-semibold">{selectedZone?.name}</span> -{" "}
            {selectedZone?.location}
          </p>

          {paymentResult && (
            <div
              data-testid="authorization-result"
              className={`mb-6 p-6 rounded-xl border-2 ${paymentResult.status === "AUTHORIZED"
                  ? "bg-green-50 border-green-300"
                  : "bg-red-50 border-red-300"
                }`}
            >
              <div className="flex items-start gap-4">
                {paymentResult.status === "AUTHORIZED" ? (
                  <CheckCircle className="h-8 w-8 text-green-600 flex-shrink-0 mt-1" />
                ) : (
                  <XCircle className="h-8 w-8 text-red-600 flex-shrink-0 mt-1" />
                )}
                <div className="flex-1">
                  <p className="text-lg font-bold text-gray-900 mb-2">
                    {paymentResult.status === 'AUTHORIZED'
                      ? '✓ Card Authorized & Space Assigned'
                      : 'Authorization Failed'}
                  </p>
                  {paymentResult.status === "AUTHORIZED" ? (
                    <div className="space-y-2 text-sm text-gray-700" data-testid="authorization-success">
                      <p className="flex items-center gap-2">
                        <MapPin className="h-4 w-4" />
                        <strong>Assigned Space: {paymentResult.spaceNumber}</strong>
                      </p>
                      <p className="flex items-center gap-2">
                        <Clock className="h-4 w-4" />
                        You can now park. Payment will be processed when you
                        exit.
                      </p>
                      <p className="flex items-center gap-2">
                        <Euro className="h-4 w-4" />
                        Hold amount: €{MAX_HOLD_AMOUNT.toFixed(2)} (you'll only
                        pay for actual time)
                      </p>
                      <p className="text-xs text-gray-500 mt-2">
                        Authorization Code: {paymentResult.authorizationCode}
                      </p>
                    </div>
                  ) : (
                    <p className="text-sm text-red-700">
                      {paymentResult.error}
                    </p>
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
                  className={`relative w-full h-56 transition-transform duration-600 transform-style-3d ${isFlipped ? "rotate-y-180" : ""
                    }`}
                  style={{ transformStyle: "preserve-3d" }}
                >
                  <div
                    className="absolute inset-0 bg-gradient-to-br from-gray-800 via-gray-900 to-black rounded-2xl p-6 shadow-2xl backface-hidden"
                    style={{ backfaceVisibility: "hidden" }}
                  >
                    <div className="flex justify-between items-start mb-8">
                      <div className="w-12 h-8 bg-gradient-to-br from-yellow-400 to-yellow-600 rounded opacity-80"></div>
                      <CreditCard className="h-8 w-8 text-gray-400" />
                    </div>
                    <div className="mb-6">
                      <p className="text-gray-400 text-xs mb-1">Card Number</p>
                      <p className="text-white text-xl font-mono tracking-wider">
                        {cardNumber || "•••• •••• •••• ••••"}
                      </p>
                    </div>
                    <div className="flex justify-between items-end">
                      <div>
                        <p className="text-gray-400 text-xs mb-1">
                          Card Holder
                        </p>
                        <p className="text-white text-sm font-semibold uppercase">
                          {cardName || "YOUR NAME"}
                        </p>
                      </div>
                      <div>
                        <p className="text-gray-400 text-xs mb-1">Expires</p>
                        <p className="text-white text-sm font-mono">
                          {expiryDate || "MM/YY"}
                        </p>
                      </div>
                    </div>
                  </div>

                  <div
                    className="absolute inset-0 bg-gradient-to-br from-gray-800 via-gray-900 to-black rounded-2xl shadow-2xl rotate-y-180 backface-hidden"
                    style={{
                      backfaceVisibility: "hidden",
                      transform: "rotateY(180deg)",
                    }}
                  >
                    <div className="w-full h-12 bg-gray-950 mt-6"></div>
                    <div className="px-6 mt-6">
                      <div className="bg-white h-10 flex items-center justify-end px-4">
                        <span className="text-black font-mono text-sm italic">
                          {cvv || "•••"}
                        </span>
                      </div>
                      <p className="text-gray-400 text-xs mt-2">CVV</p>
                    </div>
                  </div>
                </div>
              </div>

              <div className="bg-blue-50 border-2 border-blue-200 rounded-xl p-4 space-y-3">
                <p className="font-semibold text-blue-900 flex items-center gap-2">
                  <CreditCard className="h-5 w-5" />
                  How Payment Works
                </p>
                <ul className="text-sm text-blue-800 space-y-2">
                  <li className="flex items-start gap-2">
                    <span className="font-bold mt-0.5">1.</span>
                    <span>
                      We'll authorize €{MAX_HOLD_AMOUNT.toFixed(2)} on your card
                    </span>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="font-bold mt-0.5">2.</span>
                    <span>You'll be assigned a random parking space</span>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="font-bold mt-0.5">3.</span>
                    <span>Park as long as you need</span>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="font-bold mt-0.5">4.</span>
                    <span>When you exit, we'll charge only the actual time</span>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="font-bold mt-0.5">5.</span>
                    <span>The remaining hold will be released automatically</span>
                  </li>
                </ul>
              </div>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  License Plate Number *
                </label>
                <Input
                  data-testid="license-plate-input"
                  type="text"
                  placeholder="AA-00-BB"
                  value={licensePlate}
                  onChange={(e) =>
                    setLicensePlate(formatLicensePlate(e.target.value))
                  }
                  maxLength={8}
                  required
                  disabled={processing}
                  className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black uppercase text-center font-semibold tracking-wider"
                />
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <CreditCard className="inline h-4 w-4 mr-1" />
                  Card Number *
                </label>
                <Input
                  data-testid="card-number-input"
                  type="text"
                  placeholder="1234 5678 9012 3456"
                  value={cardNumber}
                  onChange={(e) =>
                    setCardNumber(formatCardNumber(e.target.value))
                  }
                  maxLength={19}
                  required
                  disabled={processing}
                  className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black font-mono"
                />
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <User className="inline h-4 w-4 mr-1" />
                  Card Holder Name *
                </label>
                <Input
                  data-testid="card-name-input"
                  type="text"
                  placeholder="JOHN DOE"
                  value={cardName}
                  onChange={(e) => setCardName(e.target.value.toUpperCase())}
                  required
                  disabled={processing}
                  className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black uppercase"
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-2">
                    <Calendar className="inline h-4 w-4 mr-1" />
                    Expiry Date *
                  </label>
                  <Input
                    data-testid="expiry-date-input"
                    type="text"
                    placeholder="MM/YY"
                    value={expiryDate}
                    onChange={(e) =>
                      setExpiryDate(formatExpiryDate(e.target.value))
                    }
                    maxLength={5}
                    required
                    disabled={processing}
                    className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black font-mono text-center"
                  />
                </div>
                <div>
                  <label className="block text-sm font-semibold text-gray-700 mb-2">
                    <Lock className="inline h-4 w-4 mr-1" />
                    CVV *
                  </label>
                  <Input
                    data-testid="cvv-input"
                    type="text"
                    placeholder="123"
                    value={cvv}
                    onChange={(e) =>
                      setCvv(e.target.value.replace(/[^0-9]/g, "").slice(0, 3))
                    }
                    maxLength={3}
                    required
                    disabled={processing}
                    onFocus={() => setIsFlipped(true)}
                    onBlur={() => setIsFlipped(false)}
                    className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-black font-mono text-center"
                  />
                </div>
              </div>

              <Button
                data-testid="authorize-and-assign"
                type="submit"
                disabled={processing || paymentResult?.status === "AUTHORIZED"}
                className="w-full h-14 bg-black text-white text-lg font-semibold rounded-lg hover:bg-gray-800 transition-all disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {processing ? (
                  <>
                    <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                    Authorizing Payment...
                  </>
                ) : paymentResult?.status === "AUTHORIZED" ? (
                  <>
                    <CheckCircle className="mr-2 h-5 w-5" />
                    Card Authorized - Redirecting...
                  </>
                ) : (
                  <>
                    Authorize €{MAX_HOLD_AMOUNT.toFixed(2)} & Get Parking Space
                    <ArrowRight className="ml-2 h-5 w-5" />
                  </>
                )}
              </Button>

              <p className="text-xs text-gray-500 text-center mt-4">
                🔒 Your payment information is secure and encrypted
              </p>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
}