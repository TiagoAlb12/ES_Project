import React, { useState, useEffect } from "react";
import {
  X,
  MapPin,
  Clock,
  DollarSign,
  Calendar,
  Car,
  ArrowLeft,
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  CheckCircle,
  XCircle,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import { toast } from 'react-toastify';

const ParkingSpaceSelector = ({ spaces, selectedSpace, onSpaceSelect }) => {
  const getSpaceStatus = (space) => {
    const status = space.currentStatus || space.status;
    switch (status) {
      case "FREE":
        return "available";
      case "OCCUPIED":
        return "occupied"; 
      case "RESERVED":
        return "reserved";
      default:
        return "unknown";
    }
  };

  const getStatusColor = (status) => {
    switch (status) {
      case "available":
        return "bg-green-500 hover:bg-green-600";
      case "occupied":
        return "bg-red-400 cursor-not-allowed";
      case "reserved":
        return "bg-yellow-500 cursor-not-allowed";
      default:
        return "bg-gray-300 cursor-not-allowed";
    }
  };

  const getStatusText = (status) => {
    switch (status) {
      case "available":
        return "Available";
      case "occupied":
        return "Occupied";
      case "reserved":
        return "Reserved";
      default:
        return "Unknown";
    }
  };

  const groupedSpaces = spaces.reduce((acc, space) => {
    const floor = space.floor || 0;
    if (!acc[floor]) acc[floor] = [];
    acc[floor].push(space);
    return acc;
  }, {});

  return (
    <div className="space-y-6">
      {Object.entries(groupedSpaces).map(([floor, floorSpaces]) => {
        const orderedSpaces = [...floorSpaces].sort((a, b) => {
          const numA = parseInt(a.number.replace(/\D/g, ""), 10);
          const numB = parseInt(b.number.replace(/\D/g, ""), 10);
          return numA - numB;
        });

        return (
          <div key={floor} className="space-y-3">
            <div className="flex items-center justify-between">
              <h4 className="font-semibold text-gray-700">
                {floor === "0" ? "Ground Floor" : `Floor ${floor}`}
              </h4>
              <span className="text-sm text-gray-600 bg-gray-100 px-3 py-1 rounded-full">
                {
                  orderedSpaces.filter((s) => getSpaceStatus(s) === "available")
                    .length
                }{" "}
                / {orderedSpaces.length} available
              </span>
            </div>
            <div className="grid grid-cols-5 sm:grid-cols-6 md:grid-cols-8 lg:grid-cols-10 gap-2">
              {orderedSpaces.map((space) => {
                const status = getSpaceStatus(space);
                const isSelected = selectedSpace === space.id;
                const isAvailable = status === "available";

                return (
                  <button
                    key={space.id}
                    onClick={() => isAvailable && onSpaceSelect(space.id)}
                    disabled={!isAvailable}
                    className={`
                      relative p-2 rounded-lg text-xs font-medium text-white transition-all
                      ${
                        isSelected
                          ? "ring-2 ring-blue-500 ring-offset-2 transform scale-105"
                          : ""
                      }
                      ${getStatusColor(status)}
                      ${isAvailable ? "hover:scale-105 cursor-pointer" : "cursor-not-allowed"}
                    `}
                    title={`${space.number} - ${getStatusText(status)}`}
                  >
                    {space.number.replace("Space ", "")}
                    {isSelected && (
                      <div className="absolute -top-1 -right-1 w-3 h-3 bg-blue-500 rounded-full"></div>
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        );
      })}

      <div className="flex flex-wrap gap-4 text-xs pt-4 border-t border-gray-200">
        <div className="flex items-center gap-2">
          <div className="w-4 h-4 bg-green-500 rounded"></div>
          <span className="text-gray-700">Available</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-4 h-4 bg-red-400 rounded"></div>
          <span className="text-gray-700">Occupied</span>
        </div>
        <div className="flex items-center gap-2">
          <div className="w-4 h-4 bg-yellow-500 rounded"></div>
          <span className="text-gray-700">Reserved</span>
        </div>
        {selectedSpace && (
          <div className="flex items-center gap-2">
            <div className="w-4 h-4 bg-blue-500 rounded ring-2 ring-blue-500"></div>
            <span className="text-gray-700 font-semibold">Selected</span>
          </div>
        )}
      </div>
    </div>
  );
};

const getLisbonDateTime = () => {
  const now = new Date();
  const lisbonTime = new Date(
    now.toLocaleString("en-US", { timeZone: "Europe/Lisbon" })
  );
  return lisbonTime;
};

const formatDateForInput = (date) => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
};

const formatTimeForInput = (date) => {
  const hours = String(date.getHours()).padStart(2, "0");
  const minutes = String(date.getMinutes()).padStart(2, "0");
  return `${hours}:${minutes}`;
};

const isDateTimeInPast = (dateStr, timeStr) => {
  const selected = new Date(`${dateStr}T${timeStr}:00`);
  const now = getLisbonDateTime();
  return selected < now;
};

export default function ParkingModal({ parking, onClose }) {
  const { token } = useAuth();
  const [step, setStep] = useState("date");
  const [allSpaces, setAllSpaces] = useState([]);
  const [availableSpaces, setAvailableSpaces] = useState([]);
  const [selectedSpace, setSelectedSpace] = useState("");
  const [vehicles, setVehicles] = useState([]);
  const [selectedVehicle, setSelectedVehicle] = useState("");
  const [reservationDate, setReservationDate] = useState("");
  const [startTime, setStartTime] = useState("");
  const [minDate, setMinDate] = useState("");
  const [minTime, setMinTime] = useState("");
  const [loading, setLoading] = useState(false);
  const [dateTimeError, setDateTimeError] = useState("");
  const [currentMonth, setCurrentMonth] = useState(new Date());
  const [dateAvailability, setDateAvailability] = useState({});
  const [checkingAvailability, setCheckingAvailability] = useState(false);

  useEffect(() => {
    const lisbonNow = getLisbonDateTime();
    setCurrentMonth(lisbonNow);

    const todayStr = formatDateForInput(lisbonNow);
    setMinDate(todayStr);
    setReservationDate(todayStr);

    const futureTime = new Date(lisbonNow.getTime() + 15 * 60000);
    const timeStr = formatTimeForInput(futureTime);
    setStartTime(timeStr);
    setMinTime(timeStr);

    fetchParkingSpaces();
    fetchUserVehicles();
  }, []);

  useEffect(() => {
    if (reservationDate && allSpaces.length > 0) {
      checkDateAvailability(reservationDate);
    }
  }, [reservationDate, allSpaces]);

  useEffect(() => {
    const lisbonNow = getLisbonDateTime();
    const todayStr = formatDateForInput(lisbonNow);

    if (reservationDate === todayStr) {
      const futureTime = new Date(lisbonNow.getTime() + 15 * 60000);
      const timeStr = formatTimeForInput(futureTime);
      setMinTime(timeStr);

      if (startTime < timeStr) {
        setStartTime(timeStr);
      }
    } else {
      setMinTime("00:00");
    }
  }, [reservationDate]);

  useEffect(() => {
    if (reservationDate && startTime) {
      if (isDateTimeInPast(reservationDate, startTime)) {
        setDateTimeError(
          "Selected time is in the past. Please choose a future time."
        );
      } else {
        setDateTimeError("");
      }
    }
  }, [reservationDate, startTime]);

  const fetchParkingSpaces = async () => {
    try {
      const response = await fetch(`/api/parkingzone/${parking.id}`, {
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
      });

      if (response.ok) {
        const data = await response.json();
        const spaces = data.spaces.map((space) => ({
          ...space,
          floor: 0,
        }));
        setAllSpaces(spaces);
      } else {
        setAllSpaces(parking.spots || []);
      }
    } catch (error) {
      console.error("Error fetching spaces:", error);
      setAllSpaces(parking.spots || []);
    }
  };

  const fetchUserVehicles = async () => {
    try {
      const userResponse = await fetch("/api/users/me", {
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
      });

      if (!userResponse.ok) return;

      const userData = await userResponse.json();

      const vehiclesResponse = await fetch(
        `/api/vehicles/user/${userData.id}`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
            "Content-Type": "application/json",
          },
        }
      );

      if (!vehiclesResponse.ok) return;

      const userVehicles = await vehiclesResponse.json();
      setVehicles(Array.isArray(userVehicles) ? userVehicles : []);
      if (userVehicles.length > 0) {
        setSelectedVehicle(userVehicles[0].id);
      }
    } catch (error) {
      console.error("Error fetching vehicles:", error);
    }
  };

  const checkDateAvailability = async (date) => {
    setCheckingAvailability(true);
    try {
      const response = await fetch(`/api/parkingpass/zone/${parking.id}/availability/${date}`, {
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
      });

      if (!response.ok) {
        throw new Error('Failed to check availability');
      }

      const data = await response.json();
      
      const isToday = new Date(date).toDateString() === new Date().toDateString();
      
      const availableSpacesIds = data.availableSpacesList.map(space => space.id);
      
      const spacesForDate = allSpaces.map(space => {
        const isAvailable = availableSpacesIds.includes(space.id);
        
        if (isAvailable) {
          return {
            ...space,
            currentStatus: "FREE",
            availableForDate: true
          };
        } else {
          if (isToday) {
            const originalSpace = allSpaces.find(s => s.id === space.id);
            if (originalSpace && originalSpace.status === "OCCUPIED") {
              return {
                ...space,
                currentStatus: "OCCUPIED", 
                availableForDate: false
              };
            } else {
              return {
                ...space,
                currentStatus: "RESERVED", 
                availableForDate: false
              };
            }
          } else {
            return {
              ...space,
              currentStatus: "RESERVED",
              availableForDate: false
            };
          }
        }
      });
      
      setAvailableSpaces(spacesForDate);
      
      setDateAvailability(prev => ({
        ...prev,
        [date]: {
          available: data.availableSpaces,
          total: data.totalSpaces,
          hasAvailability: data.availableSpaces > 0,
          availableSpacesList: data.availableSpacesList
        }
      }));
    } catch (error) {
      console.error("Error checking availability:", error);
      toast.error("Failed to check availability. Please try again.");
    } finally {
      setCheckingAvailability(false);
    }
  };

  const getDaysInMonth = (date) => {
    return new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate();
  };

  const getFirstDayOfMonth = (date) => {
    return new Date(date.getFullYear(), date.getMonth(), 1).getDay();
  };

  const prevMonth = () => {
    setCurrentMonth(new Date(currentMonth.getFullYear(), currentMonth.getMonth() - 1, 1));
  };

  const nextMonth = () => {
    setCurrentMonth(new Date(currentMonth.getFullYear(), currentMonth.getMonth() + 1, 1));
  };

  const isDateDisabled = (date) => {
    const selectedDate = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const minDateObj = new Date(minDate);
    const minCompareDate = new Date(minDateObj.getFullYear(), minDateObj.getMonth(), minDateObj.getDate());
    return selectedDate < minCompareDate;
  };

  const isToday = (date) => {
    const today = getLisbonDateTime();
    return (
      date.getDate() === today.getDate() &&
      date.getMonth() === today.getMonth() &&
      date.getFullYear() === today.getFullYear()
    );
  };

  const isSelected = (date) => {
    if (!reservationDate) return false;
    const selected = new Date(reservationDate);
    return (
      date.getDate() === selected.getDate() &&
      date.getMonth() === selected.getMonth() &&
      date.getFullYear() === selected.getFullYear()
    );
  };

  const generateCalendarDays = () => {
    const daysInMonth = getDaysInMonth(currentMonth);
    const firstDayOfMonth = getFirstDayOfMonth(currentMonth);
    const days = [];

    const prevMonthDays = getDaysInMonth(
      new Date(currentMonth.getFullYear(), currentMonth.getMonth() - 1, 1)
    );
    
    for (let i = firstDayOfMonth - 1; i >= 0; i--) {
      const date = new Date(currentMonth.getFullYear(), currentMonth.getMonth() - 1, prevMonthDays - i);
      days.push({
        date,
        isCurrentMonth: false,
        isDisabled: true,
      });
    }

    for (let i = 1; i <= daysInMonth; i++) {
      const date = new Date(currentMonth.getFullYear(), currentMonth.getMonth(), i);
      days.push({
        date,
        isCurrentMonth: true,
        isDisabled: isDateDisabled(date),
      });
    }

    const totalCells = 42;
    const nextMonthDays = totalCells - days.length;
    
    for (let i = 1; i <= nextMonthDays; i++) {
      const date = new Date(currentMonth.getFullYear(), currentMonth.getMonth() + 1, i);
      days.push({
        date,
        isCurrentMonth: false,
        isDisabled: true,
      });
    }

    return days;
  };

  const handleDateSelect = (date) => {
    const dateStr = formatDateForInput(date);
    setReservationDate(dateStr);
    setSelectedSpace("");
  };

  const handleContinueToSpots = () => {
    if (!reservationDate) {
      toast.warning("Please select a date first");
      return;
    }
    
    const availability = dateAvailability[reservationDate];
    if (!availability || !availability.hasAvailability) {
      toast.warning("No available spots for the selected date. Please choose another date.");
      return;
    }
    
    setStep("occupancy");
  };

  const handleContinueToReservation = () => {
    if (!selectedSpace) {
      toast.warning("Please select a parking spot first");
      return;
    }
    setStep("reserve");
  };

  const handleBackToDate = () => {
    setStep("date");
  };

  const handleBackToOccupancy = () => {
    setStep("occupancy");
  };

  const handleReservation = async () => {
    if (!selectedVehicle || !selectedSpace || !reservationDate || !startTime) {
      toast.warning("Please fill all fields");
      return;
    }

    if (isDateTimeInPast(reservationDate, startTime)) {
      toast.error("Cannot create reservation in the past. Please select a future date/time.");
      return;
    }

    setLoading(true);
    try {
      const validFrom = `${reservationDate}T${startTime}:00`;

      const parkingPassData = {
        validFrom: validFrom,
      };

      const url = `/api/parkingpass/vehicle/${selectedVehicle}/zone/${parking.id}/space/${selectedSpace}`;

      const response = await fetch(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(parkingPassData),
      });

      if (!response.ok) {
        const errorData = await response.json().catch(() => ({ error: "Unknown error" }));
        
        if (response.status === 404) {
          toast.error("Parking zone, vehicle or space not found");
        } else if (response.status === 409) {
          toast.error("This parking spot is already reserved for the selected date");
        } else if (response.status === 400) {
          toast.error(errorData.message || "Invalid reservation time");
        } else if (response.status === 500) {
          toast.error("Server error. Please try again.");
        } else {
          toast.error(errorData.error || `Server error: ${response.status}`);
        }
        return;
      }

      const result = await response.json();

      toast.success("Reservation created successfully! You can view it in the 'My Reservations' section.", {
        autoClose: 3000,
        onClose: () => {
          onClose();
          window.location.reload();
        }
      });
      
    } catch (error) {
      console.error("Error creating reservation:", error);
      toast.error("An unexpected error occurred. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  const monthNames = [
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
  ];

  const dayNames = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

  const calendarDays = generateCalendarDays();
  
  const freeSpaces = allSpaces.filter((s) => s.status === "FREE").length;
  const reservedSpaces = allSpaces.filter((s) => s.status === "RESERVED").length;
  const occupiedSpaces = allSpaces.filter((s) => s.status === "OCCUPIED").length;
  const totalSpaces = allSpaces.length;
  
  const selectedSpaceData = availableSpaces.find((s) => s.id === selectedSpace);
  
  const selectedDateAvailability = dateAvailability[reservationDate];
  
  const spacesToDisplay = step === "occupancy" ? availableSpaces : allSpaces;

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-[10000] p-4">
      <div className="bg-white rounded-2xl max-w-6xl w-full max-h-[90vh] overflow-y-auto">
        <div className="sticky top-0 bg-white border-b border-gray-200 p-6 z-10">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              {step !== "date" && (
                <button
                  onClick={step === "occupancy" ? handleBackToDate : handleBackToOccupancy}
                  className="p-2 hover:bg-gray-100 rounded-lg transition-colors"
                >
                  <ArrowLeft className="h-5 w-5" />
                </button>
              )}
              <div>
                <h2 className="text-2xl font-bold text-gray-900">
                  {parking.name}
                </h2>
                <div className="flex items-center gap-2 text-sm text-gray-600 mt-1">
                  <MapPin className="h-4 w-4" />
                  <span>{parking.address}</span>
                </div>
              </div>
            </div>
            <button
              onClick={onClose}
              className="p-2 hover:bg-gray-100 rounded-lg transition-colors"
            >
              <X className="h-6 w-6" />
            </button>
          </div>
        </div>

        <div className="p-6 space-y-6">
          <div className="grid grid-cols-4 gap-4">
            <div className="bg-green-50 border border-green-200 rounded-lg p-4 text-center">
              <div className="text-3xl font-bold text-green-700">
                {freeSpaces}
              </div>
              <div className="text-sm text-green-600 mt-1">Available</div>
              <div className="text-xs text-green-500 mt-1">(now)</div>
            </div>
            <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-4 text-center">
              <div className="text-3xl font-bold text-yellow-700">
                {reservedSpaces}
              </div>
              <div className="text-sm text-yellow-600 mt-1">Reserved</div>
              <div className="text-xs text-yellow-500 mt-1">(today)</div>
            </div>
            <div className="bg-red-50 border border-red-200 rounded-lg p-4 text-center">
              <div className="text-3xl font-bold text-red-700">
                {occupiedSpaces}
              </div>
              <div className="text-sm text-red-600 mt-1">Occupied</div>
              <div className="text-xs text-red-500 mt-1">(now)</div>
            </div>
            <div className="bg-purple-50 border border-purple-200 rounded-lg p-4 text-center">
              <div className="text-3xl font-bold text-purple-700">
                ${parking.price}
              </div>
              <div className="text-sm text-purple-600 mt-1">Per Hour</div>
            </div>
          </div>

          {step === "date" ? (
            <>
              <div className="bg-white border border-gray-200 rounded-lg p-4">
                <div className="flex items-center justify-between mb-4">
                  <button
                    onClick={prevMonth}
                    className="p-2 hover:bg-gray-100 rounded-lg transition-colors"
                  >
                    <ChevronLeft className="h-5 w-5 text-gray-600" />
                  </button>
                  
                  <h3 className="text-lg font-semibold text-gray-900">
                    {monthNames[currentMonth.getMonth()]} {currentMonth.getFullYear()}
                  </h3>
                  
                  <button
                    onClick={nextMonth}
                    className="p-2 hover:bg-gray-100 rounded-lg transition-colors"
                  >
                    <ChevronRight className="h-5 w-5 text-gray-600" />
                  </button>
                </div>

                <div className="grid grid-cols-7 gap-1 mb-2">
                  {dayNames.map((day) => (
                    <div key={day} className="text-center text-sm font-medium text-gray-500 py-2">
                      {day}
                    </div>
                  ))}
                </div>

                <div className="grid grid-cols-7 gap-1">
                  {calendarDays.map((day, index) => {
                    const isTodayFlag = day.isCurrentMonth && isToday(day.date);
                    const isSelectedFlag = day.isCurrentMonth && isSelected(day.date);
                    const isDisabled = day.isDisabled;
                    const dateStr = formatDateForInput(day.date);

                    return (
                      <button
                        key={index}
                        onClick={() => !isDisabled && handleDateSelect(day.date)}
                        disabled={isDisabled}
                        className={`
                          relative h-10 w-10 rounded-lg text-sm font-medium transition-all
                          flex items-center justify-center flex-col
                          ${!day.isCurrentMonth ? "text-gray-300" : ""}
                          ${isDisabled ? "cursor-not-allowed text-gray-400" : "hover:bg-gray-100"}
                          ${isTodayFlag ? "bg-blue-50 text-blue-600 font-semibold" : ""}
                          ${isSelectedFlag ? "bg-blue-600 text-white hover:bg-blue-700" : ""}
                          ${day.isCurrentMonth && !isDisabled && !isSelectedFlag ? "text-gray-900" : ""}
                        `}
                      >
                        {day.date.getDate()}
                        {checkingAvailability && isSelectedFlag && (
                          <div className="absolute -bottom-1 w-3 h-3 animate-spin rounded-full border-2 border-blue-600 border-t-transparent"></div>
                        )}
                      </button>
                    );
                  })}
                </div>

                <div className="mt-4 pt-4 border-t border-gray-200">
                  <div className="flex flex-wrap gap-4 justify-center text-xs">
                    <div className="flex items-center gap-2">
                      <div className="w-3 h-3 bg-blue-600 rounded"></div>
                      <span className="text-gray-700">Selected</span>
                    </div>
                    <div className="flex items-center gap-2">
                      <div className="w-3 h-3 bg-blue-50 rounded border border-blue-200"></div>
                      <span className="text-gray-700">Today</span>
                    </div>
                  </div>
                </div>
              </div>

              {reservationDate && (
                <div className={`rounded-lg p-4 ${
                  selectedDateAvailability?.hasAvailability 
                    ? 'bg-green-50 border border-green-200' 
                    : 'bg-red-50 border border-red-200'
                }`}>
                  <div className="flex items-center justify-between">
                    <div>
                      <h4 className="font-semibold text-gray-900">
                        {new Date(reservationDate).toLocaleDateString('en-US', {
                          weekday: 'long',
                          year: 'numeric',
                          month: 'long',
                          day: 'numeric'
                        })}
                      </h4>
                      {checkingAvailability ? (
                        <div className="flex items-center gap-2 mt-1">
                          <div className="w-3 h-3 animate-spin rounded-full border-2 border-blue-600 border-t-transparent"></div>
                          <span className="text-sm text-gray-600">Checking availability...</span>
                        </div>
                      ) : selectedDateAvailability ? (
                        <div className="flex items-center gap-2 mt-1">
                          {selectedDateAvailability.hasAvailability ? (
                            <>
                              <CheckCircle className="h-4 w-4 text-green-600" />
                              <span className="text-sm text-green-700">
                                {selectedDateAvailability.available} spots available for this date
                              </span>
                            </>
                          ) : (
                            <>
                              <XCircle className="h-4 w-4 text-red-600" />
                              <span className="text-sm text-red-700">
                                No spots available for this date
                              </span>
                            </>
                          )}
                        </div>
                      ) : null}
                    </div>
                    <div className="text-right">
                      <div className="text-2xl font-bold text-gray-900">
                        ${parking.price}<span className="text-sm font-normal">/hour</span>
                      </div>
                      <p className="text-xs text-gray-600">Rate for selected date</p>
                    </div>
                  </div>
                </div>
              )}

              <div className="bg-gray-50 rounded-lg p-4">
                <div className="flex items-center gap-2 mb-2">
                  <Clock className="h-5 w-5 text-gray-700" />
                  <h4 className="font-semibold text-gray-900">Opening Hours</h4>
                </div>
                <p className="text-sm text-gray-600">
                  {parking.hours || "24 hours"}
                </p>
              </div>

              <div className="flex gap-3">
                <button
                  onClick={onClose}
                  className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                >
                  Close
                </button>
                <button
                  onClick={handleContinueToSpots}
                  disabled={!reservationDate || !selectedDateAvailability?.hasAvailability || checkingAvailability}
                  className="flex-1 bg-blue-600 hover:bg-blue-700 text-white py-3 rounded-lg font-semibold disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
                >
                  <Calendar className="h-5 w-5" />
                  {checkingAvailability ? "Checking..." : "View Available Spots"}
                </button>
              </div>
            </>
          ) : step === "occupancy" ? (
            <>
              <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <h4 className="font-semibold text-blue-900">Selected Date</h4>
                    <p className="text-lg font-bold text-blue-700">
                      {new Date(reservationDate).toLocaleDateString('en-US', {
                        weekday: 'long',
                        month: 'long',
                        day: 'numeric'
                      })}
                    </p>
                  </div>
                  <div className="text-right">
                    <div className="text-sm text-blue-600">
                      {selectedDateAvailability?.available || 0} spots available for this date
                    </div>
                    <button
                      onClick={handleBackToDate}
                      className="text-sm text-blue-600 hover:text-blue-800 underline mt-1"
                    >
                      Change date
                    </button>
                  </div>
                </div>
              </div>

              <div>
                <h3 className="text-lg font-semibold text-gray-900 mb-4">
                  Select a Parking Spot
                  {selectedSpace && (
                    <span className="text-green-600 ml-2 text-base">
                      • Selected: {selectedSpaceData?.number}
                    </span>
                  )}
                </h3>
                <div className="border border-gray-200 rounded-lg p-4 bg-gray-50">
                  <ParkingSpaceSelector
                    spaces={spacesToDisplay}
                    selectedSpace={selectedSpace}
                    onSpaceSelect={setSelectedSpace}
                  />
                </div>
              </div>

              <div className="flex gap-3">
                <button
                  onClick={handleBackToDate}
                  className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                >
                  Back to Calendar
                </button>
                <button
                  onClick={handleContinueToReservation}
                  disabled={!selectedSpace}
                  className="flex-1 bg-blue-600 hover:bg-blue-700 text-white py-3 rounded-lg font-semibold disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
                >
                  <Calendar className="h-5 w-5" />
                  Continue to Reservation
                </button>
              </div>
            </>
          ) : (
            <div className="space-y-6">
              <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
                <h4 className="font-semibold text-blue-900 mb-1">
                  Selected Spot
                </h4>
                <p className="text-2xl font-bold text-blue-700">
                  {selectedSpaceData?.number}
                </p>
                <p className="text-sm text-blue-700 mt-1">
                  For {new Date(reservationDate).toLocaleDateString('en-US', {
                    weekday: 'long',
                    month: 'long',
                    day: 'numeric'
                  })}
                </p>
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <Car className="inline h-4 w-4 mr-1" />
                  Select Vehicle
                </label>
                {vehicles.length === 0 ? (
                  <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-4 text-center">
                    <p className="text-yellow-800 mb-2">
                      No vehicles registered
                    </p>
                    <a
                      href="/cars"
                      className="text-blue-600 hover:underline font-semibold"
                    >
                      Add a vehicle first
                    </a>
                  </div>
                ) : (
                  <select
                    value={selectedVehicle}
                    onChange={(e) => setSelectedVehicle(e.target.value)}
                    className="w-full border border-gray-300 rounded-lg px-4 py-3 focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                  >
                    {vehicles.map((v) => (
                      <option key={v.id} value={v.id}>
                        {v.make} {v.model} - {v.licensePlate}
                      </option>
                    ))}
                  </select>
                )}
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  <Clock className="inline h-4 w-4 mr-1" />
                  Select Start Time
                </label>
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-medium text-gray-600 mb-1">
                      Date (locked)
                    </label>
                    <input
                      type="date"
                      value={reservationDate}
                      disabled
                      className="w-full border border-gray-300 rounded-lg px-4 py-3 bg-gray-50 cursor-not-allowed"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-600 mb-1">
                      Start Time
                    </label>
                    <input
                      type="time"
                      value={startTime}
                      onChange={(e) => setStartTime(e.target.value)}
                      min={reservationDate === minDate ? minTime : "00:00"}
                      className="w-full border border-gray-300 rounded-lg px-4 py-3 focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                    />
                  </div>
                </div>
              </div>

              {dateTimeError && (
                <div className="bg-red-50 border-2 border-red-200 rounded-lg p-3 flex items-start gap-2">
                  <AlertCircle className="h-5 w-5 text-red-600 flex-shrink-0 mt-0.5" />
                  <p className="text-sm text-red-800 font-semibold">
                    {dateTimeError}
                  </p>
                </div>
              )}

              <div className="bg-blue-50 border border-blue-200 rounded-lg p-3">
                <p className="text-sm text-blue-800">
                  🕐 <strong>Timezone:</strong> Europe/Lisbon (Portugal)
                </p>
              </div>

              <div className="bg-gray-50 rounded-lg p-4">
                <div className="flex items-center gap-2 mb-2">
                  <DollarSign className="h-5 w-5 text-gray-700" />
                  <h4 className="font-semibold text-gray-900">Pricing</h4>
                </div>
                <p className="text-sm text-gray-600">
                  ${parking.price}/hour - Payment calculated at exit
                </p>
              </div>

              <div className="flex gap-3">
                <button
                  onClick={handleBackToOccupancy}
                  className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                >
                  Back to Spots
                </button>
                <button
                  onClick={handleReservation}
                  disabled={loading || vehicles.length === 0 || !!dateTimeError}
                  className="flex-1 bg-green-600 hover:bg-green-700 text-white py-3 rounded-lg font-semibold disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
                >
                  {loading ? "Processing..." : "Confirm Reservation"}
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}