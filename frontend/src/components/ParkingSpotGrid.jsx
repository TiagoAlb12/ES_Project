import React from "react";

function ParkingSpotVisual({ spot, isSelected }) {
  const getColors = () => {
    if (isSelected) return { bg: "bg-blue-500", border: "border-blue-600", lines: "bg-blue-700" };
    if (spot.status === "occupied") return { bg: "bg-red-500", border: "border-red-600", lines: "bg-red-700" };
    if (spot.status === "reserved") return { bg: "bg-orange-500", border: "border-orange-600", lines: "bg-orange-700" };
    return { bg: "bg-green-500", border: "border-green-600", lines: "bg-green-700" };
  };

  const colors = getColors();

  return (
    <div className={`relative w-full h-full ${colors.bg} ${colors.border} border-2 rounded-md overflow-hidden`}>
      <div className={`absolute left-0 top-0 bottom-0 w-1 ${colors.lines}`} />
      <div className={`absolute right-0 top-0 bottom-0 w-1 ${colors.lines}`} />
      <div className={`absolute top-0 left-0 right-0 h-1 ${colors.lines}`} />
      <div className={`absolute bottom-0 left-0 right-0 h-1 ${colors.lines}`} />
      <div className="absolute inset-0 flex items-center justify-center">
        <span className="text-white font-bold text-sm drop-shadow-lg">{spot.number}</span>
      </div>
    </div>
  );
}

export default function ParkingSpotGrid({
  spots,
  onSpotSelect,
  selectedSpot,
  totalFloors,
  permanentSpots,
}) {
  const getSpotHoverClass = (spot) => {
    if (spot.status === "occupied" || spot.status === "reserved") return "cursor-not-allowed opacity-70";
    return "hover:scale-105 cursor-pointer";
  };

  const spotsByFloor = Array.from({ length: totalFloors }, (_, floorIndex) => {
    return spots.filter((spot) => spot.floor === floorIndex);
  });

  return (
    <div className="bg-gray-50 p-6 rounded-lg space-y-8">
      <div className="flex items-center justify-center gap-6 flex-wrap bg-white p-4 rounded-lg shadow-sm">
        {[
          { color: "green", label: "Available" },
          { color: "orange", label: "Reserved" },
          { color: "red", label: "Occupied" },
          { color: "blue", label: "Selected" },
          { color: "purple", label: "Permanent" },
        ].map(({ color, label }) => (
          <div key={label} className="flex items-center gap-2">
            <div className={`w-12 h-8 bg-${color}-500 border-2 border-${color}-600 rounded-md relative`}>
              <div className={`absolute left-0 top-0 bottom-0 w-0.5 bg-${color}-700`} />
              <div className={`absolute right-0 top-0 bottom-0 w-0.5 bg-${color}-700`} />
            </div>
            <span className="text-sm font-medium text-gray-700">{label}</span>
          </div>
        ))}
      </div>

      {permanentSpots?.length > 0 && (
        <div className="border-2 border-purple-300 rounded-xl p-6 bg-gradient-to-br from-purple-50 to-purple-100">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h4 className="text-lg font-bold text-purple-900">Permanent Spots (VIP)</h4>
              <p className="text-xs text-purple-700">
                Exclusive for customers with an active monthly subscription
              </p>
            </div>
            <span className="text-sm text-purple-700 font-semibold bg-white px-3 py-1 rounded-full">
              {permanentSpots.filter((s) => s.status === "available").length} available
            </span>
          </div>

          <div className="grid grid-cols-4 sm:grid-cols-6 md:grid-cols-8 lg:grid-cols-10 gap-3">
            {permanentSpots.map((spot) => (
              <button
                key={spot.id}
                onClick={() => spot.status === "available" && onSpotSelect(spot.number)}
                disabled={spot.status !== "available"}
                className={`h-16 transition-all transform ${getSpotHoverClass(spot)}`}
                title={`Lugar Permanente ${spot.number} - ${
                  spot.status === "available"
                    ? "Disponível"
                    : spot.status === "occupied"
                    ? "Ocupado"
                    : "Reservado"
                }`}
              >
                <div className="relative w-full h-full bg-purple-500 border-2 border-purple-600 rounded-md overflow-hidden">
                  <div className="absolute left-0 top-0 bottom-0 w-1 bg-purple-700" />
                  <div className="absolute right-0 top-0 bottom-0 w-1 bg-purple-700" />
                  <div className="absolute top-0 left-0 right-0 h-1 bg-purple-700" />
                  <div className="absolute bottom-0 left-0 right-0 h-1 bg-purple-700" />
                  <div className="absolute inset-0 flex items-center justify-center">
                    <span className="text-white font-bold text-sm drop-shadow-lg">{spot.number}</span>
                  </div>
                  {spot.status === "occupied" && <div className="absolute inset-0 bg-black/30" />}
                </div>
              </button>
            ))}
          </div>
        </div>
      )}

      <div className="space-y-6">
        {spotsByFloor.map((floorSpots, floorIndex) => (
          <div key={floorIndex} className="border-2 border-gray-300 rounded-xl p-6 bg-white shadow-sm">
            <div className="flex items-center justify-between mb-4">
              <h4 className="text-lg font-bold text-gray-900">Floor {floorIndex}</h4>
              <span className="text-sm text-gray-600 font-semibold bg-gray-100 px-3 py-1 rounded-full">
                {floorSpots.filter((s) => s.status === "available").length} / {floorSpots.length} available
              </span>
            </div>

            <div className="grid grid-cols-4 sm:grid-cols-6 md:grid-cols-8 lg:grid-cols-10 gap-3">
              {floorSpots.map((spot) => (
                <button
                  key={spot.id}
                  onClick={() => spot.status === "available" && onSpotSelect(spot.number)}
                  disabled={spot.status !== "available"}
                  className={`h-16 transition-all transform ${getSpotHoverClass(spot)}`}
                  title={`Lugar ${spot.number} - ${
                    spot.status === "available"
                      ? "Disponível"
                      : spot.status === "occupied"
                      ? "Ocupado"
                      : "Reservado"
                  }`}
                >
                  <ParkingSpotVisual spot={spot} isSelected={spot.number === selectedSpot} />
                </button>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
