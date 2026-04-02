import { MapPin, Car, Calendar } from "lucide-react";
import { Button } from "./button";

export default function ReservationCard() {
  return (
    <div className="flex items-center justify-between bg-white shadow-sm border border-gray-200 rounded-2xl p-4 hover:shadow-md transition-all max-w-4xl mx-auto my-4">
      <div className="flex items-start gap-4">
        <div className="flex flex-col items-center justify-center">
          <h2 className="text-3xl font-bold text-green-600">30</h2>
          <p className="text-xs text-gray-500">out of 150</p>
        </div>

        <div className="flex flex-col space-y-1">
          <div className="flex items-center gap-2">
            <h3 className="text-lg font-semibold text-gray-800">
              Parking Lot 1
            </h3>
            <span className="text-xs bg-gray-100 border border-gray-300 text-gray-600 px-2 py-0.5 rounded">
              5 $/hr
            </span>
          </div>

          <div className="flex flex-wrap items-center text-sm text-gray-600 gap-2">
            <MapPin className="h-4 w-4 text-red-500" />
            <span>Cedar Waxing</span>
            <span>• Zone 1</span>
            <Car className="h-4 w-4 text-gray-500 ml-2" />
            <span>Porsche 911 (AA-22-BB)</span>
          </div>

          <div className="flex items-center text-sm text-gray-600 gap-2">
            <Calendar className="h-4 w-4 text-red-500" />
            <span>08:00 – 2 September 2025</span>
          </div>
        </div>
      </div>

      <div className="flex items-center gap-2">
        <Button className="bg-red-600 hover:bg-red-700 text-white rounded-md px-4 py-2">
          Delete
        </Button>
        <Button
          variant="outline"
          className="border-gray-400 hover:bg-gray-100 text-gray-800 rounded-md px-4 py-2"
        >
          Edit
        </Button>
        <Button className="bg-green-600 hover:bg-green-700 text-white rounded-md px-4 py-2">
          See Map →
        </Button>
      </div>
    </div>
  );
}
