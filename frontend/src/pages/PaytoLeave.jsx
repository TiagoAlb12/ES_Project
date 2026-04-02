import React, { useState } from 'react';
import {
  MapPin,
  Car,
  Calendar,
  Clock,
  DollarSign,
} from 'lucide-react';

const Payments = ({ onBack }) => {
  const [parkingData] = useState({
    daysUsed: 3, 
    totalDays: 150, 
    parkingName: 'Central Plaza Parking',
    hourlyRate: '5 $/hr',
    location: 'Cedar Waxing',
    zone: 'Zone 1',
    licensePlate: 'AA-22-BB',
    startTime: '08:00',
    date: '02 September 2025',
    currentPrice: '20.3$', 
  });

  return (
    <div className="min-h-screen w-full flex flex-col overflow-hidden bg-gradient-to-b from-white via-gray-100 to-gray-200">
      <div className="flex-1 flex flex-col justify-center items-center px-6 sm:px-8 py-12 relative">
        <a href="/" className="absolute top-6 sm:top-8 left-6 sm:left-8">
          <h1 className="text-3xl sm:text-4xl lg:text-5xl font-bold tracking-tight text-black cursor-pointer hover:opacity-80 transition-opacity">
            ParkingLot
          </h1>
        </a>

        <button className="bg-black text-white px-16 py-5 rounded-2xl text-2xl font-semibold mb-16 hover:bg-gray-800 hover:-translate-y-1 transition-all shadow-lg hover:shadow-xl">
          Pay to leave
        </button>

        <div className="bg-white rounded-3xl p-10 shadow-2xl border border-gray-100 grid grid-cols-[auto_1fr_auto] gap-12 items-center max-w-4xl w-full">
          
          <div className="text-center border-r-2 border-gray-100 pr-12 min-w-[120px]">
            <h2 className="text-6xl font-bold text-teal-500 leading-none">{parkingData.daysUsed}</h2>
            <p className="text-sm text-gray-400 mt-2 font-medium">Days/Hours Used</p>
          </div>

          <div className="flex flex-col gap-3">
            <h3 className="text-2xl font-bold text-black flex items-center gap-4">
              {parkingData.parkingName}
              <span className="bg-teal-100 text-teal-800 px-4 py-2 rounded-full text-sm font-semibold">
                {parkingData.hourlyRate}
              </span>
            </h3>
            
            <div className="flex items-center gap-3 text-base text-gray-600 font-medium">
              <MapPin className="h-4 w-4 text-teal-500" />
              <span>{parkingData.location} • {parkingData.zone} • <span className="font-bold text-black">{parkingData.licensePlate}</span></span>
            </div>
            
            <div className="flex items-center gap-3 text-base text-gray-600 font-medium">
              <Calendar className="h-4 w-4 text-teal-500" />
              <span>{parkingData.date}</span>
              <Clock className="h-4 w-4 text-teal-500" />
              <span>{parkingData.startTime}</span>
            </div>
          </div>

          <div className="flex flex-col items-end gap-4 min-w-[150px]">
            <div className="text-right">
              <p className="text-sm text-gray-400 mb-1 font-medium">Total due:</p>
              <p className="text-4xl font-extrabold text-teal-600 flex items-baseline gap-1">
                <DollarSign className="h-6 w-6" />
                {parkingData.currentPrice.replace('$', '')}
              </p>
            </div>
            <button className="bg-teal-500 text-white px-10 py-3 rounded-xl font-semibold text-lg hover:bg-teal-600 hover:-translate-y-1 transition-all shadow-md hover:shadow-lg">
              Pay Now
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Payments;