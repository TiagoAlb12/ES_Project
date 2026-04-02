import { useState, useEffect } from "react"
import { Button } from "../components/ui/button"
import { Card } from "../components/ui/card"
import { 
  Clock, Euro, MapPin, Car, CreditCard, 
  CheckCircle, Loader2, Download, ArrowLeft,
  AlertCircle, Timer, XCircle, DollarSign
} from "lucide-react"

import { useAuth } from "../hooks/useAuth"
import { trace, SpanStatusCode } from '@opentelemetry/api';
import logger from '../observability/logger';

const tracer = trace.getTracer('parking-app-tracer');

export default function ActiveParkingReceipt() {
  const { token } = useAuth()
  const [activeParking, setActiveParking] = useState(null)
  const [parkingZone, setParkingZone] = useState(null)
  const [loading, setLoading] = useState(true)
  const [processing, setProcessing] = useState(false)
  const [showConfirm, setShowConfirm] = useState(false)
  const [exitResult, setExitResult] = useState(null)
  const [error, setError] = useState("")
  
  const [elapsedSeconds, setElapsedSeconds] = useState(0)
  const [currentCost, setCurrentCost] = useState(0)
  
  const MIN_CHARGE = 0.50

  useEffect(() => {
    logger.logPageView('active_parking_receipt_viewed'); 

    const loadParkingData = async () => {
      const span = tracer.startSpan('load_active_parking_data'); 

      try {
        const storedParking = localStorage.getItem('activeParking')
        if (!storedParking) {
          logger.logWarning('no_active_parking_session');
          window.location.href = "/parking-lookup"
          return
        }

        const parking = JSON.parse(storedParking)
        
        console.log("🔍 Loaded parking data:", parking)
        setActiveParking(parking)
        span.setAttribute('parking.zone.id', parking.parkingZoneId);

        const zoneResponse = await fetch(`/api/parkingzone/${parking.parkingZoneId}`, {
          method: "GET",
          headers: {
            "Content-Type": "application/json",
            ...(token ? { "Authorization": `Bearer ${token}` } : {}),
          },
        })

        if (zoneResponse.ok) {
          const zone = await zoneResponse.json()
          setParkingZone(zone)
          span.setStatus({ code: SpanStatusCode.OK }); 
        } else {
          span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to load parking zone' });
          throw new Error("Failed to load parking zone")
        }

        setLoading(false)
      } catch (err) {
        console.error('Error loading parking data:', err)
        setError('Failed to load parking information')
        setLoading(false)
        span.recordException(err);
        span.setStatus({ code: SpanStatusCode.ERROR, message: err.message }); 
        logger.logError(err, { 'error.context': 'load_parking_data_flow' }); 
      } finally {
        span.end(); 
      }
    }

    loadParkingData()
  }, [token])

  useEffect(() => {
    if (!activeParking || !parkingZone || exitResult) return

    const interval = setInterval(() => {
      const entryTime = new Date(activeParking.entryTime)
      const now = new Date()
      const diffMs = now - entryTime
      const diffSeconds = Math.floor(diffMs / 1000)
      
      setElapsedSeconds(diffSeconds)
      
      const hours = diffSeconds / 3600
      const hourlyRate = parkingZone.hourlyRate || 2.50
      let cost = hours * hourlyRate
      
      if (cost < MIN_CHARGE) cost = MIN_CHARGE
      if (cost > activeParking.holdAmount) cost = activeParking.holdAmount
      
      setCurrentCost(cost)
    }, 1000)

    return () => clearInterval(interval)
  }, [activeParking, parkingZone, exitResult])

  const formatDuration = (seconds) => {
    const hours = Math.floor(seconds / 3600)
    const minutes = Math.floor((seconds % 3600) / 60)
    const secs = seconds % 60
    return { hours, minutes, seconds: secs }
  }

  const handleExit = async () => {
    setProcessing(true)
    setError("")
    
    const finalCost = currentCost;
    const durationText = `${formatDuration(elapsedSeconds).hours}h ${formatDuration(elapsedSeconds).minutes}m`;

    const span = tracer.startSpan('parking_exit_transaction'); 
    span.setAttribute('plate', activeParking.licensePlate);
    span.setAttribute('cost', finalCost);
    logger.logTransactionStart('parking_exit_start', { 'plate': activeParking.licensePlate, 'cost': finalCost.toFixed(2), 'duration': durationText }); 

    try {
      console.log("=== EXIT PROCESS START ===")
      
      span.addEvent('parking_exit_api_call');
      const response = await fetch("/api/parking/exit", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          ...(token ? { "Authorization": `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({
          licensePlate: activeParking.licensePlate,
          parkingZoneId: activeParking.parkingZoneId.toString(),
        }),
      })
  
      const result = await response.json()
  
      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: result.error || 'Failed to process exit' });
        throw new Error(result.error || 'Failed to process exit')
      }
      span.addEvent('parking_exit_api_success');
      result.duration = durationText; 

      console.log("✅ Exit processed successfully:", result)
  
      try {
        span.addEvent('create_payment_record_attempt');
        const paymentData = {
          transactionId: `TXN_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`,
          licensePlate: activeParking.licensePlate,
          zoneName: parkingZone.name,
          zoneLocation: parkingZone.location,
          entryTime: activeParking.entryTime,
          exitTime: new Date().toISOString(),
          timestamp: new Date().toISOString(),
          duration: durationText,
          hourlyRate: parkingZone.hourlyRate,
          amount: finalCost,
          paymentMethod: activeParking.cardLast4 ? `Card ending in ${activeParking.cardLast4}` : "Wallet/Internal", 
          authorizationCode: activeParking.authorizationCode || `AUTH_${Date.now()}`
        }
  
        const paymentResponse = await fetch("/api/payments/unregistered", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            ...(token ? { "Authorization": `Bearer ${token}` } : {}),
          },
          body: JSON.stringify(paymentData),
        })
  
        if (paymentResponse.ok) {
          const paymentResult = await paymentResponse.json()
          console.log("✅ Payment record created:", paymentResult)
          result.payment = paymentResult
          result.transactionId = paymentResult.transactionId
          span.addEvent('payment_record_success', { 'transaction.id': result.transactionId });
        } else {
          console.warn("⚠️ Failed to create payment record, but continuing with exit")
          logger.logWarning('payment_record_creation_failed', { 'plate': activeParking.licensePlate, 'status': paymentResponse.status });
        }
      } catch (paymentErr) {
        console.error("❌ Error creating payment record:", paymentErr)
        logger.logError(paymentErr, { 'error.context': 'create_payment_record_unregistered' });
      }
  
      if (activeParking.spaceId) {
        try {
          span.addEvent('free_parking_space_attempt', { 'space.id': activeParking.spaceId });
          const spaceResponse = await fetch(`/api/parkingspace/${activeParking.spaceId}/status`, {
            method: "PUT",
            headers: {
              "Content-Type": "application/json",
              ...(token ? { "Authorization": `Bearer ${token}` } : {}),
            },
            body: JSON.stringify("FREE"), 
          })
  
          if (spaceResponse.ok) {
            span.addEvent('parking_space_freed');
          } else {
            logger.logWarning('failed_to_free_space', { 'space.id': activeParking.spaceId, 'status': spaceResponse.status });
          }
        } catch (spaceErr) {
          logger.logError(spaceErr, { 'error.context': 'free_parking_space_api' });
        }
      }
  
      if (activeParking.passId) {
        try {
          span.addEvent('delete_parking_pass_attempt', { 'pass.id': activeParking.passId });
          const deleteResponse = await fetch(`/api/parkingpass/unregistered/${activeParking.passId}`, {
            method: "DELETE",
          })
  
          if (deleteResponse.ok || deleteResponse.status === 204) {
            span.addEvent('parking_pass_deleted');
          } else {
            logger.logWarning('failed_to_delete_parking_pass', { 'pass.id': activeParking.passId, 'status': deleteResponse.status });
          }
        } catch (deleteErr) {
          logger.logError(deleteErr, { 'error.context': 'delete_parking_pass_api' });
        }
      }
  
      setExitResult(result)
      
      localStorage.removeItem('activeParking')
      
      setShowConfirm(false)
      span.setStatus({ code: SpanStatusCode.OK }); 
      logger.logTransactionSuccess('parking_exit_complete', { 'cost': finalCost.toFixed(2) }); 

    } catch (err) {
      console.error('Exit processing error:', err)
      setError(err.message || 'Failed to process exit. Please try again.')
      span.recordException(err);
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message }); 
      logger.logTransactionFailure('parking_exit_failed', { 'error.message': err.message, 'cost': finalCost.toFixed(2) }); 
    } finally {
      setProcessing(false)
      span.end(); 
    }
  }

  const downloadReceipt = () => {
    logger.logFeatureUsage('download_final_receipt', { 'plate': activeParking.licensePlate }); 
    
    const receiptData = exitResult || {
      licensePlate: activeParking.licensePlate,
      entryTime: activeParking.entryTime,
      exitTime: new Date().toISOString(),
      finalAmount: currentCost,
      zone: parkingZone.name,
      duration: duration.durationText 
    }

    const durationDisplay = receiptData.duration || `${formatDuration(elapsedSeconds).hours}h ${formatDuration(elapsedSeconds).minutes}m`;

    const receiptText = `
═══════════════════════════════════════
       PARKING PAYMENT RECEIPT
═══════════════════════════════════════

Zone: ${parkingZone.name}
Location: ${parkingZone.location}
License Plate: ${receiptData.licensePlate}
${activeParking.spaceNumber ? `Space: ${activeParking.spaceNumber}` : ''}

───────────────────────────────────────
TIME & DURATION
───────────────────────────────────────
Entry Time: ${new Date(receiptData.entryTime).toLocaleString()}
Exit Time: ${new Date(receiptData.exitTime || new Date()).toLocaleString()}
Duration: ${durationDisplay}

───────────────────────────────────────
PAYMENT DETAILS
───────────────────────────────────────
Hourly Rate: €${parkingZone.hourlyRate?.toFixed(2)}
Total Amount: €${(receiptData.amount || currentCost).toFixed(2)}

Thank you for parking with us!
═══════════════════════════════════════
    `

    const blob = new Blob([receiptText], { type: 'text/plain' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `parking-receipt-${activeParking.licensePlate}-${Date.now()}.txt`
    link.click()
    window.URL.revokeObjectURL(url)
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center">
        <div className="text-center">
          <Loader2 className="h-12 w-12 animate-spin text-gray-400 mx-auto mb-4" />
          <p className="text-gray-600">Loading parking information...</p>
        </div>
      </div>
    )
  }

  if (!activeParking || !parkingZone) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 flex items-center justify-center px-4">
        <Card className="p-8 max-w-md">
          <AlertCircle className="h-12 w-12 text-red-500 mx-auto mb-4" />
          <h2 className="text-xl font-bold text-center mb-2">No Active Parking</h2>
          <p className="text-gray-600 text-center mb-4">
            {error || "You don't have an active parking session."}
          </p>
          <Button onClick={() => window.location.href = "/"} className="w-full">
            Go to Home
          </Button>
        </Card>
      </div>
    )
  }

  const duration = formatDuration(elapsedSeconds)
  const hourlyRate = parkingZone.hourlyRate
  const remainingHold = activeParking.holdAmount - currentCost

  if (exitResult) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-green-50 to-emerald-100 py-8 px-4">
        <div className="max-w-2xl mx-auto">
          <Card className="p-8 shadow-2xl border-2 border-green-300">
            <div className="text-center mb-8">
              <div className="inline-flex items-center justify-center w-20 h-20 bg-green-500 rounded-full mb-4">
                <CheckCircle className="h-12 w-12 text-white" />
              </div>
              <h1 data-testid="payment-success-title" className="text-3xl font-bold text-gray-900 mb-2">
                Payment Successful!
              </h1>
              <p className="text-gray-600">
                Thank you for parking with us
              </p>
            </div>

            <div className="bg-white rounded-xl p-6 mb-6 border-2 border-gray-200">
              <h2 className="text-xl font-bold mb-4 flex items-center gap-2">
                <CreditCard className="h-5 w-5" />
                Final Receipt
              </h2>
              
              <div className="space-y-3">
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <MapPin className="h-4 w-4" />
                    Zone
                  </span>
                  <span className="font-semibold">{parkingZone.name}</span>
                </div>

                {activeParking.spaceNumber && (
                  <div className="flex justify-between py-2 border-b">
                    <span className="text-gray-600">Space</span>
                    <span className="font-semibold">{activeParking.spaceNumber}</span>
                  </div>
                )}
                
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <Car className="h-4 w-4" />
                    License Plate
                  </span>
                  <span className="font-mono font-semibold">{exitResult.licensePlate}</span>
                </div>
                
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <Clock className="h-4 w-4" />
                    Entry Time
                  </span>
                  <span className="font-semibold">
                    {new Date(exitResult.entryTime).toLocaleString()}
                  </span>
                </div>
                
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <Clock className="h-4 w-4" />
                    Exit Time
                  </span>
                  <span className="font-semibold">
                    {new Date(exitResult.exitTime).toLocaleString()}
                  </span>
                </div>
                
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <Timer className="h-4 w-4" />
                    Duration
                  </span>
                  <span className="font-semibold">{exitResult.duration}</span>
                </div>
                
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600">Rate</span>
                  <span className="font-semibold">€{hourlyRate.toFixed(2)}/hour</span>
                </div>
                
                <div className="flex justify-between py-3 bg-green-50 rounded-lg px-4 mt-4">
                  <span className="text-lg font-bold text-green-900 flex items-center gap-2">
                    <Euro className="h-5 w-5" />
                    Total Paid
                  </span>
                  <span className="text-2xl font-bold text-green-600">
                    €{exitResult.amount.toFixed(2)}
                  </span>
                </div>
              </div>
            </div>

            <div className="flex gap-4">
              <Button 
                onClick={downloadReceipt}
                variant="outline"
                className="flex-1 h-12"
              >
                <Download className="mr-2 h-4 w-4" />
                Download Receipt
              </Button>
              <Button 
                onClick={() => window.location.href = "/"}
                className="flex-1 h-12 bg-green-600 hover:bg-green-700"
              >
                Back to Home
              </Button>
            </div>
          </Card>
        </div>
      </div>
    )
  }

  if (showConfirm) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 py-8 px-4">
        <div className="max-w-md mx-auto">
          <Card className="p-8 shadow-2xl border-2 border-orange-300">
            <AlertCircle className="h-16 w-16 text-orange-500 mx-auto mb-4" />
            <h2 className="text-2xl font-bold text-center mb-4">
              Confirm Exit & Payment
            </h2>
            <p className="text-gray-600 text-center mb-6">
              Are you sure you want to exit and pay now?
            </p>

            <div className="bg-gray-50 rounded-lg p-4 mb-6 space-y-2">
              <div className="flex justify-between">
                <span className="text-gray-600">Duration:</span>
                <span className="font-semibold">
                  {duration.hours}h {duration.minutes}m {duration.seconds}s
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-600">Amount to charge:</span>
                <span className="text-2xl font-bold text-green-600">
                  €{currentCost.toFixed(2)}
                </span>
              </div>
              <div className="flex justify-between text-sm">
                <span className="text-gray-500">Hold released:</span>
                <span className="text-gray-700">€{remainingHold.toFixed(2)}</span>
              </div>
            </div>

            <div className="flex gap-3">
              <Button
                onClick={() => {
                  logger.logClick('cancel_exit_button', 'payment_action');
                  setShowConfirm(false);
                }}
                variant="outline"
                className="flex-1 h-12"
                disabled={processing}
              >
                Cancel
              </Button>
              <Button
                data-testid="confirm-exit"
                onClick={handleExit}
                className="flex-1 h-12 bg-green-600 hover:bg-green-700"
                disabled={processing}
              >
                {processing ? (
                  <>
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                    Processing...
                  </>
                ) : (
                  <>
                    <CheckCircle className="mr-2 h-4 w-4" />
                    Confirm & Pay
                  </>
                )}
              </Button>
            </div>
          </Card>
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100 py-8 px-4">
      <div className="max-w-4xl mx-auto">
        <button 
          onClick={() => window.location.href = "/"}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Home
        </button>

        <Card className="p-8 shadow-2xl border-2 border-blue-300">
          {error && (
            <div className="mb-6 p-4 bg-red-50 border-2 border-red-200 rounded-lg flex items-start gap-3">
              <XCircle className="h-5 w-5 text-red-600 flex-shrink-0 mt-0.5" />
              <div>
                <p className="font-semibold text-red-900">Error</p>
                <p className="text-sm text-red-700">{error}</p>
              </div>
            </div>
          )}

          <div className="text-center mb-8">
            <div className="inline-flex items-center justify-center w-20 h-20 bg-blue-500 rounded-full mb-4 animate-pulse">
              <Car className="h-10 w-10 text-white" />
            </div>
            <h1 className="text-3xl font-bold text-gray-900 mb-2">
              🚗 Active Parking
            </h1>
            <p className="text-gray-600">
              Your vehicle is currently parked
            </p>
          </div>

          <div className="bg-gradient-to-br from-blue-50 to-indigo-50 rounded-xl p-6 mb-6 border-2 border-blue-200">
            <div className="grid md:grid-cols-2 gap-6">
              <div>
                <h3 className="text-sm font-semibold text-gray-600 mb-4 uppercase tracking-wide">
                  Parking Information
                </h3>
                <div className="space-y-3">
                  <div className="flex items-start gap-3">
                    <MapPin className="h-5 w-5 text-blue-600 flex-shrink-0 mt-0.5" />
                    <div>
                      <p className="font-semibold text-gray-900">{parkingZone.name}</p>
                      <p className="text-sm text-gray-600">{parkingZone.location}</p>
                    </div>
                  </div>
                  
                  <div className="flex items-center gap-3">
                    <Car className="h-5 w-5 text-blue-600 flex-shrink-0" />
                    <div>
                      <p className="text-sm text-gray-600">License Plate</p>
                      <p className="font-mono font-bold text-lg">{activeParking.licensePlate}</p>
                    </div>
                  </div>
                  
                  <div className="flex items-center gap-3">
                    <Clock className="h-5 w-5 text-blue-600 flex-shrink-0" />
                    <div>
                      <p className="text-sm text-gray-600">Entry Time</p>
                      <p className="font-semibold">
                        {new Date(activeParking.entryTime).toLocaleString()}
                      </p>
                    </div>
                  </div>
                </div>
              </div>

              <div>
                <h3 className="text-sm font-semibold text-gray-600 mb-4 uppercase tracking-wide">
                  Current Status
                </h3>
                <div className="space-y-4">
                  <div className="bg-white rounded-lg p-4 border-2 border-blue-200">
                    <div className="flex items-center justify-between mb-2">
                      <span className="text-sm font-semibold text-gray-600">Duration</span>
                      <Timer className="h-4 w-4 text-blue-600" />
                    </div>
                    <p className="text-3xl font-bold text-gray-900 font-mono">
                      {String(duration.hours).padStart(2, '0')}:
                      {String(duration.minutes).padStart(2, '0')}:
                      {String(duration.seconds).padStart(2, '0')}
                    </p>
                  </div>

                  <div className="bg-white rounded-lg p-4 border-2 border-green-200">
                    <div className="flex items-center justify-between mb-2">
                      <span className="text-sm font-semibold text-gray-600">Current Cost</span>
                      <Euro className="h-4 w-4 text-green-600" />
                    </div>
                    <p className="text-3xl font-bold text-green-600">
                      €{currentCost.toFixed(2)}
                    </p>
                    <p className="text-xs text-gray-500 mt-1">
                      Rate: €{hourlyRate.toFixed(2)}/hour
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div className="bg-gray-50 rounded-lg p-4 mb-6">
            <h3 className="font-semibold text-gray-900 mb-3 flex items-center gap-2">
              <CreditCard className="h-5 w-5" />
              Payment Details
            </h3>
            <div className="space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-gray-600">Hold Amount:</span>
                <span className="font-semibold">€{activeParking.holdAmount.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-600">Current Charge:</span>
                <span className="font-semibold text-green-600">€{currentCost.toFixed(2)}</span>
              </div>
              <div className="flex justify-between pt-2 border-t">
                <span className="text-gray-600">Remaining Hold:</span>
                <span className="font-semibold">€{remainingHold.toFixed(2)}</span>
              </div>
              <p className="text-xs text-gray-500 mt-2">
                💡 You'll only be charged €{currentCost.toFixed(2)} when you exit. 
                The remaining €{remainingHold.toFixed(2)} will be released.
              </p>
            </div>
          </div>

          <Button
            data-testid="trigger-pay-exit"
            onClick={() => {
              logger.logClick('pay_and_exit_button', 'payment_action', { 'cost': currentCost.toFixed(2) });
              setShowConfirm(true);
            }}
            className="w-full h-14 bg-green-600 hover:bg-green-700 text-lg font-semibold"
            disabled={processing}
          >
            <CheckCircle className="mr-2 h-5 w-5" />
            Pay €{currentCost.toFixed(2)} & Exit Now
          </Button>

          <p className="text-center text-xs text-gray-500 mt-4">
            🔒 Secure payment • Authorization code: {activeParking.authorizationCode}
          </p>
        </Card>
      </div>
    </div>
  )
}