import { useState, useEffect } from "react"
import { Button } from "../components/ui/button"
import { Card } from "../components/ui/card"
import Navbar from "../components/ui/Navbar"
import { useAuth } from "../hooks/useAuth"
import { 
  Clock, Euro, MapPin, Car, CreditCard, 
  CheckCircle, Loader2, Download, ArrowLeft,
  AlertCircle, Timer, XCircle, DollarSign, Wallet
} from "lucide-react"

export default function ActiveParking() {
  const { token } = useAuth()
  const [activeParking, setActiveParking] = useState(null)
  const [parkingZone, setParkingZone] = useState(null)
  const [userBalance, setUserBalance] = useState(0)
  const [loading, setLoading] = useState(true)
  const [processing, setProcessing] = useState(false)
  const [showConfirm, setShowConfirm] = useState(false)
  const [showTopUpModal, setShowTopUpModal] = useState(false)
  const [exitResult, setExitResult] = useState(null)
  const [error, setError] = useState("")
  
  const [elapsedSeconds, setElapsedSeconds] = useState(0)
  const [currentCost, setCurrentCost] = useState(0)
  
  const MIN_CHARGE = 0.50 

  useEffect(() => {
    const loadParkingData = async () => {
      try {
        const storedParking = localStorage.getItem('activeParking')
        if (!storedParking) {
          window.location.href = "/reservations"
          return
        }

        const parking = JSON.parse(storedParking)
        setActiveParking(parking)

        const zoneResponse = await fetch(`/api/parkingzone/${parking.parkingZoneId}`)
        if (zoneResponse.ok) {
          const zone = await zoneResponse.json()
          setParkingZone(zone)
        } else {
          throw new Error('Failed to load parking zone')
        }

        const balanceResponse = await fetch('/api/balance', {
          headers: {
            'Authorization': `Bearer ${token}`,
          }
        })
        if (balanceResponse.ok) {
          const balanceData = await balanceResponse.json()
          setUserBalance(balanceData.balance)
        }

        setLoading(false)
      } catch (err) {
        console.error('Error loading parking data:', err)
        setError('Failed to load parking information')
        setLoading(false)
      }
    }

    if (token) {
      loadParkingData()
    }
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

  const handleExitAndPay = async () => {
    if (userBalance < currentCost) {
      setShowConfirm(false)
      setShowTopUpModal(true)
      return
    }

    setProcessing(true)
    setError("")
    
    try {
      const debitResponse = await fetch('/api/balance/debit', {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          amount: currentCost,
          description: `Parking at ${parkingZone.name} - ${activeParking.licensePlate}`,
          reference: `PARK-${activeParking.parkingZoneId}-${Date.now()}`
        })
      })

      if (!debitResponse.ok) {
        throw new Error('Payment failed')
      }

      const debitResult = await debitResponse.json()

      const entryTime = new Date(activeParking.entryTime)
      const exitTime = new Date()
      const duration = formatDuration(elapsedSeconds)

      try {
        console.log('🔄 Sending payment to backend:', {
          transactionId: debitResult.transactionId,
          licensePlate: activeParking.licensePlate,
          zoneName: parkingZone.name,
          amount: currentCost
        });

        const paymentResponse = await fetch('/api/payments', {
          method: 'POST',
          headers: {
            'Authorization': `Bearer ${token}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({
            transactionId: debitResult.transactionId,
            licensePlate: activeParking.licensePlate,
            zoneName: parkingZone.name,
            zoneLocation: parkingZone.location,
            entryTime: activeParking.entryTime,
            exitTime: exitTime.toISOString(),
            timestamp: exitTime.toISOString(),
            duration: `${duration.hours}h ${duration.minutes}m`,
            hourlyRate: parkingZone.hourlyRate,
            amount: currentCost,
            paymentMethod: 'Wallet Balance',
            authorizationCode: activeParking.authorizationCode,
          }),
        });

        console.log('📥 Payment response status:', paymentResponse.status);

        if (!paymentResponse.ok) {
          const responseText = await paymentResponse.text();
          console.error('❌ Failed to save payment. Status:', paymentResponse.status);
          console.error('❌ Response:', responseText);
          console.warn('⚠️ Payment not saved in backend, but continuing...');
        } else {
          console.log('✅ Payment saved in backend');
        }
      } catch (saveErr) {
        console.error('❌ Error saving payment to backend:', saveErr);
        console.warn('⚠️ Payment not saved in backend, but continuing...');
      }

      const receiptData = {
        transactionId: debitResult.transactionId,
        licensePlate: activeParking.licensePlate,
        zoneName: parkingZone.name,
        zoneLocation: parkingZone.location,
        entryTime: entryTime.toISOString(),
        exitTime: exitTime.toISOString(),
        duration: `${duration.hours}h ${duration.minutes}m`,
        hourlyRate: parkingZone.hourlyRate,
        amount: currentCost,
        authorizationCode: activeParking.authorizationCode,
        paymentMethod: 'Wallet Balance',
        timestamp: exitTime.toISOString()
      }

      const paymentHistory = JSON.parse(localStorage.getItem('paymentHistory') || '[]')
      paymentHistory.unshift(receiptData)
      localStorage.setItem('paymentHistory', JSON.stringify(paymentHistory))

      let deletionSuccess = false;
      
      if (activeParking.passId) {
        try {
          console.log('🔄 Attempting to delete ParkingPass with ID:', activeParking.passId)
          
          const deleteResponse = await fetch(`/api/parkingpass/${activeParking.passId}`, {
            method: 'DELETE',
            headers: {
              'Authorization': `Bearer ${token}`,
            }
          })
          
          if (deleteResponse.ok || deleteResponse.status === 204) {
            console.log('✅ ParkingPass deleted successfully:', activeParking.passId)
            deletionSuccess = true
          } else {
            console.warn('⚠️ Failed to delete ParkingPass:', activeParking.passId, 'Status:', deleteResponse.status)
          }
        } catch (deleteError) {
          console.error('❌ Error deleting ParkingPass by ID:', deleteError)
        }
      }
      
      if (!deletionSuccess) {
        try {
          console.log('🔄 Fallback: Searching for ParkingPass to delete...')
          
          const passesResponse = await fetch('/api/parkingpass', {
            headers: {
              'Authorization': `Bearer ${token}`,
            }
          })
          
          if (passesResponse.ok) {
            const passes = await passesResponse.json()
            console.log('📋 Total passes found:', passes.length)
            
            const currentPass = passes.find(p => {
              const matchPlate = p.vehicle?.licensePlate === activeParking.licensePlate
              const matchZone = p.zone?.id === activeParking.parkingZoneId
              const matchStatus = p.space?.status === 'OCCUPIED' || p.space?.status === 'RESERVED'
              
              console.log(`  Checking pass ${p.id}:`, {
                plate: p.vehicle?.licensePlate,
                matchPlate,
                zone: p.zone?.id,
                matchZone,
                status: p.space?.status,
                matchStatus
              })
              
              return matchPlate && matchZone && matchStatus
            })
            
            if (currentPass) {
              console.log('🎯 Found matching ParkingPass:', currentPass.id)
              
              const deleteResponse = await fetch(`/api/parkingpass/${currentPass.id}`, {
                method: 'DELETE',
                headers: {
                  'Authorization': `Bearer ${token}`,
                }
              })
              
              if (deleteResponse.ok || deleteResponse.status === 204) {
                console.log('✅ ParkingPass deleted (fallback):', currentPass.id)
                deletionSuccess = true
              } else {
                console.error('❌ Failed to delete in fallback. Status:', deleteResponse.status)
              }
            } else {
              console.warn('⚠️ No matching ParkingPass found for deletion')
              console.log('   Looking for:', {
                plate: activeParking.licensePlate,
                zoneId: activeParking.parkingZoneId
              })
            }
          }
        } catch (deleteError) {
          console.error('❌ Error in fallback deletion:', deleteError)
        }
      }
      
      if (!deletionSuccess) {
        console.warn('⚠️ WARNING: ParkingPass might not have been deleted from backend!')
        console.warn('   This means the reservation might still appear in the list.')
      } else {
        console.log('✅ ParkingPass deletion confirmed!')
      }

      localStorage.removeItem('activeParking')
      
      setExitResult(receiptData)
      setShowConfirm(false)

    } catch (err) {
      console.error('Payment processing error:', err)
      setError(err.message || 'Failed to process payment. Please try again.')
    } finally {
      setProcessing(false)
    }
  }

  const downloadReceipt = () => {
    if (!exitResult) return

    const receiptText = `
═══════════════════════════════════════
       PARKING PAYMENT RECEIPT
═══════════════════════════════════════

Transaction ID: ${exitResult.transactionId}
Date: ${new Date(exitResult.timestamp).toLocaleDateString()}

───────────────────────────────────────
PARKING DETAILS
───────────────────────────────────────
Zone:           ${exitResult.zoneName}
Location:       ${exitResult.zoneLocation}
License Plate:  ${exitResult.licensePlate}

───────────────────────────────────────
TIME & DURATION
───────────────────────────────────────
Entry Time:     ${new Date(exitResult.entryTime).toLocaleString()}
Exit Time:      ${new Date(exitResult.exitTime).toLocaleString()}
Duration:       ${exitResult.duration}

───────────────────────────────────────
PAYMENT DETAILS
───────────────────────────────────────
Hourly Rate:    €${exitResult.hourlyRate.toFixed(2)}/hour
Total Amount:   €${exitResult.amount.toFixed(2)}
Payment Method: ${exitResult.paymentMethod}
Auth Code:      ${exitResult.authorizationCode}

═══════════════════════════════════════
    Thank you for parking with us!
═══════════════════════════════════════
    `

    const blob = new Blob([receiptText], { type: 'text/plain' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `parking-receipt-${exitResult.licensePlate}-${Date.now()}.txt`
    link.click()
    window.URL.revokeObjectURL(url)
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center py-20">
          <div className="text-center">
            <Loader2 className="h-12 w-12 animate-spin text-gray-400 mx-auto mb-4" />
            <p className="text-gray-600">Loading parking information...</p>
          </div>
        </div>
      </div>
    )
  }

  if (!activeParking || !parkingZone) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center py-20 px-4">
          <Card className="p-8 max-w-md">
            <AlertCircle className="h-12 w-12 text-red-500 mx-auto mb-4" />
            <h2 className="text-xl font-bold text-center mb-2">No Active Parking</h2>
            <p className="text-gray-600 text-center mb-4">
              {error || "You don't have an active parking session."}
            </p>
            <Button onClick={() => window.location.href = "/reservations"} className="w-full">
              Go to Reservations
            </Button>
          </Card>
        </div>
      </div>
    )
  }

  const duration = formatDuration(elapsedSeconds)
  const hourlyRate = parkingZone.hourlyRate || 2.50
  const remainingHold = activeParking.holdAmount - currentCost

  if (showTopUpModal) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="max-w-md mx-auto py-20 px-4">
          <Card className="p-8 shadow-2xl border-2 border-red-300">
            <Wallet className="h-16 w-16 text-red-500 mx-auto mb-4" />
            <h2 className="text-2xl font-bold text-center mb-4">
              Insufficient Balance
            </h2>
            <p className="text-gray-600 text-center mb-6">
              You don't have enough balance to complete this payment.
            </p>

            <div className="bg-gray-50 rounded-lg p-4 mb-6 space-y-2">
              <div className="flex justify-between">
                <span className="text-gray-600">Current Balance:</span>
                <span className="font-semibold">€{userBalance.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-600">Amount Required:</span>
                <span className="font-semibold text-red-600">€{currentCost.toFixed(2)}</span>
              </div>
              <div className="flex justify-between pt-2 border-t font-bold">
                <span className="text-gray-900">Need to Add:</span>
                <span className="text-red-600">€{(currentCost - userBalance).toFixed(2)}</span>
              </div>
            </div>

            <div className="flex gap-3">
              <Button
                onClick={() => setShowTopUpModal(false)}
                variant="outline"
                className="flex-1"
              >
                Cancel
              </Button>
              <Button
                onClick={() => window.location.href = "/wallet"}
                className="flex-1 bg-green-600 hover:bg-green-700"
              >
                <Wallet className="mr-2 h-4 w-4" />
                Top Up Wallet
              </Button>
            </div>
          </Card>
        </div>
      </div>
    )
  }

  if (exitResult) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-green-50 to-emerald-100">
        <Navbar />
        <div className="max-w-2xl mx-auto py-8 px-4">
          <Card className="p-8 shadow-2xl border-2 border-green-300">
            <div className="text-center mb-8">
              <div className="inline-flex items-center justify-center w-20 h-20 bg-green-500 rounded-full mb-4">
                <CheckCircle className="h-12 w-12 text-white" />
              </div>
              <h1 className="text-3xl font-bold text-gray-900 mb-2">
                Payment Successful!
              </h1>
              <p className="text-gray-600">
                Thank you for parking with us
              </p>
            </div>

            <div className="bg-white rounded-xl p-6 mb-6 border-2 border-gray-200">
              <h2 className="text-xl font-bold mb-4 flex items-center gap-2">
                <CreditCard className="h-5 w-5" />
                Payment Receipt
              </h2>
              
              <div className="space-y-3">
                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600">Transaction ID</span>
                  <span className="font-mono text-sm">{exitResult.transactionId}</span>
                </div>

                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600 flex items-center gap-2">
                    <MapPin className="h-4 w-4" />
                    Zone
                  </span>
                  <span className="font-semibold">{exitResult.zoneName}</span>
                </div>
                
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
                  <span className="font-semibold">€{exitResult.hourlyRate.toFixed(2)}/hour</span>
                </div>

                <div className="flex justify-between py-2 border-b">
                  <span className="text-gray-600">Payment Method</span>
                  <span className="font-semibold">{exitResult.paymentMethod}</span>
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
                onClick={() => window.location.href = "/payments"}
                className="flex-1 h-12 bg-gray-900 hover:bg-gray-800 text-white"
              >
                View History
              </Button>
            </div>
          </Card>
        </div>
      </div>
    )
  }

  if (showConfirm) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="max-w-md mx-auto py-20 px-4">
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
                <span className="text-gray-600">Your Balance:</span>
                <span className="font-semibold">€{userBalance.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-600">Amount to charge:</span>
                <span className="text-2xl font-bold text-green-600">
                  €{currentCost.toFixed(2)}
                </span>
              </div>
              <div className="flex justify-between text-sm pt-2 border-t">
                <span className="text-gray-600">Remaining Balance:</span>
                <span className="font-semibold">€{(userBalance - currentCost).toFixed(2)}</span>
              </div>
            </div>

            {userBalance < currentCost && (
              <div className="bg-red-50 border-2 border-red-200 rounded-lg p-3 mb-4">
                <p className="text-sm text-red-800 font-semibold">
                  ⚠️ Insufficient balance. Please top up your wallet first.
                </p>
              </div>
            )}

            <div className="flex gap-3">
              <Button
                onClick={() => setShowConfirm(false)}
                variant="outline"
                className="flex-1 h-12"
                disabled={processing}
              >
                Cancel
              </Button>
              <Button
                onClick={handleExitAndPay}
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
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      <Navbar />
      <div className="max-w-4xl mx-auto py-8 px-4">
        <button 
          onClick={() => window.location.href = "/reservations"}
          className="mb-6 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Reservations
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
              <Wallet className="h-5 w-5" />
              Payment Details
            </h3>
            <div className="space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-gray-600">Your Balance:</span>
                <span className="font-semibold">€{userBalance.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-600">Current Charge:</span>
                <span className="font-semibold text-green-600">€{currentCost.toFixed(2)}</span>
              </div>
              <div className="flex justify-between pt-2 border-t">
                <span className="text-gray-600">Balance After Payment:</span>
                <span className={`font-semibold ${userBalance >= currentCost ? 'text-green-600' : 'text-red-600'}`}>
                  €{(userBalance - currentCost).toFixed(2)}
                </span>
              </div>
              <p className="text-xs text-gray-500 mt-2">
                💳 Payment will be deducted from your wallet balance
              </p>
            </div>
          </div>

          <Button
            onClick={() => setShowConfirm(true)}
            className="w-full h-14 bg-green-600 hover:bg-green-700 text-lg font-semibold"
            disabled={processing}
          >
            <DollarSign className="mr-2 h-5 w-5" />
            Pay €{currentCost.toFixed(2)} & Exit Now
          </Button>

          <p className="text-center text-xs text-gray-500 mt-4">
            🔒 Secure payment • Auth: {activeParking.authorizationCode}
          </p>
        </Card>
      </div>
    </div>
  )
}