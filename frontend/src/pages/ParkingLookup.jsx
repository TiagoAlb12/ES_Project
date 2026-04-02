import { useState } from "react"
import { Button } from "../components/ui/button"
import { Input } from "../components/ui/input"
import { Card } from "../components/ui/card"
import { Search, Car, CreditCard, Loader2, AlertCircle, ArrowLeft } from "lucide-react"
import { trace, SpanStatusCode } from '@opentelemetry/api'; 
import logger from '../observability/logger'; 

const tracer = trace.getTracer('parking-app-tracer');

export default function ParkingLookup() {
  const [licensePlate, setLicensePlate] = useState("")
  const [cardLast4, setCardLast4] = useState("")
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState("")

  const formatLicensePlate = (value) => {
    const cleaned = value.replace(/[^A-Za-z0-9]/g, "").toUpperCase()
    if (cleaned.length <= 2) return cleaned
    if (cleaned.length <= 4) return `${cleaned.slice(0, 2)}-${cleaned.slice(2)}`
    return `${cleaned.slice(0, 2)}-${cleaned.slice(2, 4)}-${cleaned.slice(4, 6)}`
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setLoading(true)
    setError("")

    const span = tracer.startSpan('parking_lookup_transaction');
    span.setAttribute('plate.submitted', licensePlate);
    logger.logTransactionStart('parking_lookup_attempt', { 'plate.submitted': licensePlate, 'card.last4': cardLast4 }); 

    try {
      const response = await fetch('/api/parking/lookup', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          licensePlate: licensePlate.replace(/-/g, ''),
          cardLast4: cardLast4
        })
      })

      const result = await response.json()

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: result.error || 'Parking not found' }); 
        throw new Error(result.error || 'Parking not found')
      }

      console.log("Parking found:", result)

      const activeParkingData = {
        entryId: result.id,
        passId: result.passId,  
        licensePlate: result.licensePlate,
        parkingZoneId: result.parkingZoneId,
        spaceId: result.spaceId,  
        spaceNumber: result.spaceNumber,  
        transactionId: result.transactionId,
        authorizationCode: result.authorizationCode,
        holdAmount: result.holdAmount,
        entryTime: result.entryTime,
        cardLast4: result.cardLast4
      };

      localStorage.setItem('activeParking', JSON.stringify(activeParkingData))
      
      span.setAttribute('parking.session.found', true);
      span.setAttribute('parking.zone.id', result.parkingZoneId);
      span.setStatus({ code: SpanStatusCode.OK }); 
      logger.logTransactionSuccess('parking_lookup_success', { 'parking.zone.id': result.parkingZoneId, 'space.number': result.spaceNumber }); 


      window.location.href = "/active-parking"

    } catch (err) {
      console.error('Lookup error:', err)
      setError(err.message || 'Failed to find parking. Please check your details.')
      span.recordException(err); 
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message });
      logger.logTransactionFailure('parking_lookup_failed', { 'error.message': err.message });
    } finally {
      setLoading(false)
      span.end();
    }
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 py-12 px-4">
      <div className="max-w-md mx-auto">
        <button 
          onClick={() => {
            logger.logClick('back_to_home_button', 'navigation'); 
            window.location.href = "/";
          }}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Home
        </button>

        <Card className="p-8 shadow-xl">
          <div className="text-center mb-8">
            <div className="inline-flex items-center justify-center w-16 h-16 bg-blue-100 rounded-full mb-4">
              <Search className="h-8 w-8 text-blue-600" />
            </div>
            <h1 className="text-2xl font-bold text-gray-900 mb-2">
              Find Your Parking
            </h1>
            <p className="text-gray-600 text-sm">
              Enter your details to access your active parking receipt
            </p>
          </div>

          {error && (
            <div className="mb-6 p-4 bg-red-50 border-2 border-red-200 rounded-lg flex items-start gap-3">
              <AlertCircle className="h-5 w-5 text-red-600 flex-shrink-0 mt-0.5" />
              <div>
                <p className="font-semibold text-red-900 text-sm">Not Found</p>
                <p className="text-sm text-red-700">{error}</p>
              </div>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-6">
            <div>
              <label className="block text-sm font-semibold text-gray-700 mb-2">
                <Car className="inline h-4 w-4 mr-1" />
                License Plate *
              </label>
              <Input
                type="text"
                placeholder="AA-00-BB"
                value={licensePlate}
                onChange={(e) => setLicensePlate(formatLicensePlate(e.target.value))}
                maxLength={8}
                required
                disabled={loading}
                className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 uppercase text-center font-semibold tracking-wider"
              />
              <p className="text-xs text-gray-500 mt-1">
                Enter your vehicle's license plate
              </p>
            </div>

            <div>
              <label className="block text-sm font-semibold text-gray-700 mb-2">
                <CreditCard className="inline h-4 w-4 mr-1" />
                Last 4 Digits of Card *
              </label>
              <Input
                type="text"
                placeholder="1234"
                value={cardLast4}
                onChange={(e) => setCardLast4(e.target.value.replace(/[^0-9]/g, '').slice(0, 4))}
                maxLength={4}
                required
                disabled={loading}
                className="h-12 text-lg border-2 border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 font-mono text-center"
              />
              <p className="text-xs text-gray-500 mt-1">
                Last 4 digits of the card used for payment
              </p>
            </div>

            <Button
              type="submit"
              disabled={loading || licensePlate.length < 6 || cardLast4.length !== 4}
              className="w-full h-12 bg-blue-600 hover:bg-blue-700 text-lg font-semibold"
            >
              {loading ? (
                <>
                  <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                  Searching...
                </>
              ) : (
                <>
                  <Search className="mr-2 h-5 w-5" />
                  Find My Parking
                </>
              )}
            </Button>
          </form>

          <div className="mt-6 p-4 bg-blue-50 border border-blue-200 rounded-lg">
            <p className="text-xs text-blue-900 font-semibold mb-2">
              🔒 Security Notice
            </p>
            <p className="text-xs text-blue-800">
              We use your license plate and card information to securely identify your parking session. 
              Your full card number is never stored or displayed.
            </p>
          </div>
        </Card>
      </div>
    </div>
  )
}