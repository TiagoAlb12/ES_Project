import { MapPin, Navigation, Eye, Info } from 'lucide-react'
import { useState } from 'react'

export default function ParkingInfoPopup({ parking, onNavigate, onViewOccupancy }) {
  const [showInfo, setShowInfo] = useState(false)
  
  return (
    <div className="p-4 min-w-[280px]">
      <h3 className="text-lg font-bold text-gray-900 mb-2">{parking.name}</h3>
      
      <div className="space-y-2 mb-4">
        <div className="flex items-center gap-2 text-sm text-gray-600">
          <MapPin className="h-4 w-4" />
          <span>{parking.address}</span>
        </div>
        <div className="text-sm relative">
          <div className="flex items-center gap-1">
            <span className="font-semibold text-gray-900">{parking.available}</span>
            <span className="text-gray-600"> of {parking.total} spots available</span>
            <button 
              onClick={() => setShowInfo(!showInfo)}
              className="text-gray-400 hover:text-gray-600 ml-1"
            >
              <Info className="h-3 w-3" />
            </button>
          </div>
          
          {showInfo && (
            <div className="absolute top-full left-0 right-0 mt-1 bg-gray-900 text-white text-xs rounded-lg p-2 z-10 shadow-lg">
              <p className="mb-1">ℹ️ <strong>Current status:</strong></p>
              <p>• <strong>{parking.available} spots</strong> available right now</p>
              <p>• <strong>{parking.metadata?.occupiedCount || 0} spots</strong> occupied</p>
              <p>• <strong>{parking.metadata?.reservedCount || 0} spots</strong> reserved</p>
              <p>• Future dates may have different availability</p>
              <div className="text-right mt-1">
                <button 
                  onClick={() => setShowInfo(false)}
                  className="text-blue-300 hover:text-blue-100 text-xs"
                >
                  Close
                </button>
              </div>
            </div>
          )}
        </div>
        <div className="text-sm text-gray-600">
          Price: <span className="font-semibold text-gray-900">{parking.price}€/hour</span>
        </div>
      </div>

      <div className="flex gap-2">
        <button
          onClick={onNavigate}
          className="flex-1 flex items-center justify-center gap-2 bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 rounded-lg text-sm font-medium transition-colors"
        >
          <Navigation className="h-4 w-4" />
          Navigate
        </button>
        <button
          onClick={onViewOccupancy}
          className="flex-1 flex items-center justify-center gap-2 bg-gray-900 hover:bg-gray-800 text-white px-4 py-2 rounded-lg text-sm font-medium transition-colors"
        >
          <Eye className="h-4 w-4" />
          View Occupancy
        </button>
      </div>
    </div>
  )
}