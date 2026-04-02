import { useState, useEffect } from "react"
import { Clock, Calendar, CreditCard, AlertCircle } from 'lucide-react'

export default function ReservationForm({ parking, selectedSpot, onSubmit }) {
  const [entryTime, setEntryTime] = useState("")
  const [entryDate, setEntryDate] = useState("")
  const [validationError, setValidationError] = useState("")
  const [availableTimeSlots, setAvailableTimeSlots] = useState([])

  useEffect(() => {
    if (parking && parking.openTime && parking.closeTime) {
      generateTimeSlots()
    }
  }, [parking, entryDate])

  const generateTimeSlots = () => {
    const slots = []
    const [openHour, openMinute] = parking.openTime.split(':').map(Number)
    const [closeHour, closeMinute] = parking.closeTime.split(':').map(Number)
    
    const openTimeInMinutes = openHour * 60 + openMinute
    const closeTimeInMinutes = closeHour * 60 + closeMinute
    
    const totalMinutes = closeTimeInMinutes < openTimeInMinutes 
      ? (24 * 60 - openTimeInMinutes) + closeTimeInMinutes
      : closeTimeInMinutes - openTimeInMinutes
    
    for (let i = 0; i <= totalMinutes; i += 30) {
      const slotMinutes = (openTimeInMinutes + i) % (24 * 60)
      const hours = Math.floor(slotMinutes / 60)
      const minutes = slotMinutes % 60
      const timeString = `${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}`
      slots.push(timeString)
    }
    
    setAvailableTimeSlots(slots)
  }

  const validateReservation = () => {
    if (!entryDate || !entryTime) {
      return "Please select both date and time"
    }

    const selectedDateTime = new Date(`${entryDate}T${entryTime}`)
    const now = new Date()

    if (selectedDateTime < now) {
      return "Cannot make reservation in the past"
    }

    const maxDate = new Date()
    maxDate.setDate(now.getDate() + 30)
    if (selectedDateTime > maxDate) {
      return "Reservations can only be made up to 30 days in advance"
    }

    if (parking.openTime && parking.closeTime) {
      const selectedTime = entryTime
      const [selectedHour, selectedMinute] = selectedTime.split(':').map(Number)
      const selectedTimeInMinutes = selectedHour * 60 + selectedMinute
      
      const [openHour, openMinute] = parking.openTime.split(':').map(Number)
      const [closeHour, closeMinute] = parking.closeTime.split(':').map(Number)
      
      const openTimeInMinutes = openHour * 60 + openMinute
      const closeTimeInMinutes = closeHour * 60 + closeMinute
      
      let isWithinHours = false
      
      if (closeTimeInMinutes < openTimeInMinutes) {
        isWithinHours = selectedTimeInMinutes >= openTimeInMinutes || selectedTimeInMinutes < closeTimeInMinutes
      } else {
        isWithinHours = selectedTimeInMinutes >= openTimeInMinutes && selectedTimeInMinutes <= closeTimeInMinutes
      }
      
      if (!isWithinHours) {
        return `Reservation time must be within operating hours: ${parking.openTime} - ${parking.closeTime}`
      }
    }

    return null
  }

  const handleSubmit = (e) => {
    e.preventDefault()
    
    const error = validateReservation()
    if (error) {
      setValidationError(error)
      return
    }
    
    setValidationError("")
    onSubmit({
      parkingId: parking.id,
      spotNumber: selectedSpot,
      entryDate,
      entryTime,
      pricePerHour: parking.price,
    })
  }

  const getMinDate = () => {
    const today = new Date()
    return today.toISOString().split('T')[0]
  }

  const getMaxDate = () => {
    const maxDate = new Date()
    maxDate.setDate(maxDate.getDate() + 30)
    return maxDate.toISOString().split('T')[0]
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
        <p className="text-sm text-blue-900">
          <span className="font-semibold">Selected spot:</span> #{selectedSpot}
        </p>
        {parking.openTime && parking.closeTime && (
          <p className="text-sm text-blue-700 mt-1">
            <span className="font-semibold">Operating hours:</span> {parking.openTime} - {parking.closeTime}
          </p>
        )}
      </div>

      {validationError && (
        <div className="bg-red-50 border border-red-200 rounded-lg p-4 flex items-start gap-3">
          <AlertCircle className="h-5 w-5 text-red-600 mt-0.5 flex-shrink-0" />
          <p className="text-sm text-red-700">{validationError}</p>
        </div>
      )}

      <div className="grid grid-cols-2 gap-4">
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            <Calendar className="inline h-4 w-4 mr-1" />
            Entry Date
          </label>
          <input
            type="date"
            value={entryDate}
            onChange={(e) => {
              setEntryDate(e.target.value)
              setValidationError("")
            }}
            min={getMinDate()}
            max={getMaxDate()}
            required
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            <Clock className="inline h-4 w-4 mr-1" />
            Entry Time
          </label>
          {parking.openTime && parking.closeTime ? (
            <select
              value={entryTime}
              onChange={(e) => {
                setEntryTime(e.target.value)
                setValidationError("")
              }}
              required
              className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent"
            >
              <option value="">Select time</option>
              {availableTimeSlots.map((time) => (
                <option key={time} value={time}>
                  {time}
                </option>
              ))}
            </select>
          ) : (
            <input
              type="time"
              value={entryTime}
              onChange={(e) => {
                setEntryTime(e.target.value)
                setValidationError("")
              }}
              required
              className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent"
            />
          )}
        </div>
      </div>

      <div className="bg-gray-50 rounded-lg p-4 space-y-2">
        <div className="flex justify-between text-sm">
          <span className="text-gray-600">Price per hour:</span>
          <span className="font-semibold">{parking.price}€</span>
        </div>
        <p className="text-xs text-gray-500 mt-2">
          * Payment will be calculated at the time of exit from the parking
        </p>
        <p className="text-xs text-gray-500">
          * Reservation will be automatically cancelled if parking is closed at the selected time
        </p>
      </div>

      <button
        type="submit"
        disabled={!selectedSpot || !entryDate || !entryTime}
        className="w-full bg-green-600 hover:bg-green-700 disabled:bg-gray-400 disabled:cursor-not-allowed text-white py-3 rounded-lg font-semibold flex items-center justify-center gap-2 transition-colors"
      >
        <CreditCard className="h-5 w-5" />
        Confirm Reservation
      </button>
    </form>
  )
}