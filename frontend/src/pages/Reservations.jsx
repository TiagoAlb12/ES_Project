import React, { useState, useEffect } from "react";
import {
  MapPin,
  Car,
  Calendar,
  Clock,
  DollarSign,
  Map,
  Trash2,
  AlertCircle,
  X,
  CheckCircle,
  Clock as ClockIcon,
  Zap,
} from "lucide-react";
import Navbar from "../components/ui/Navbar";
import RoleRoute from "../auth/RoleRoute";
import { useAuth } from "../hooks/useAuth";
import { trace, SpanStatusCode } from '@opentelemetry/api'; 
import logger from '../observability/logger'; 

const tracer = trace.getTracer('parking-reservations-tracer');

const ParkSelectionModal = ({ isOpen, onClose, onSelectPark, token }) => {
  const [parkingLots, setParkingLots] = useState([]);
  const [loading, setLoading] = useState(true);
  const [selectedParkId, setSelectedParkId] = useState("");

  const isParkingOpen = (zone) => {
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

  useEffect(() => {
    if (!isOpen) return;

    const fetchParkingZones = async () => {
      const span = tracer.startSpan('fetch_parking_zones_modal'); 
      try {
        const response = await fetch('/api/parkingzone', {
          method: 'GET',
          headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${token}`,
          },
        });

        if (!response.ok) {
          span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch zones' }); 
          throw new Error(`Failed to fetch parking zones: ${response.status}`);
        }

        const data = await response.json();
        
        const openParkingLots = data
          .map(zone => {
            const isOpen = isParkingOpen(zone);
            return {
              id: zone.id,
              name: zone.name,
              address: zone.location,
              available: zone.availableSpaces || Math.floor(zone.capacity * 0.3),
              total: zone.capacity,
              price: zone.hourlyRate || zone.dailyRate || 0,
              hours: zone.openTime && zone.closeTime 
                ? `${zone.openTime} - ${zone.closeTime}` 
                : "24 horas",
              isOpen: isOpen,
              latitude: zone.latitude,
              longitude: zone.longitude,
            };
          })
          .filter(parking => parking.isOpen);

        setParkingLots(openParkingLots);
        setLoading(false);
        span.setStatus({ code: SpanStatusCode.OK }); 
        logger.logEvent('parking_zones_modal_fetch_success', { 
          'zone.count': openParkingLots.length,
          'modal.context': 'reservation_creation'
        });
      } catch (error) {
        console.error('Error fetching parking zones:', error);
        setLoading(false);
        span.recordException(error); 
        logger.logError(error, { 
          'error.context': 'fetch_parking_zones_modal',
          'modal.context': 'reservation_creation'
        });
      } finally {
        span.end(); 
      }
    };

    fetchParkingZones();
  }, [isOpen, token]);

  const handleConfirm = () => {
    const span = tracer.startSpan('select_parking_zone_modal'); 
    try {
      if (selectedParkId) {
        const selectedPark = parkingLots.find(park => park.id.toString() === selectedParkId);
        if (selectedPark) {
          span.setAttribute('parking.zone.id', selectedPark.id); 
          span.setAttribute('parking.zone.name', selectedPark.name); 
          logger.logUserAction('parking_zone_selected_modal', { 
            'parking.zone.id': selectedPark.id,
            'parking.zone.name': selectedPark.name,
            'context': 'reservation_creation'
          });
          onSelectPark(selectedPark);
        }
      } else {
        logger.logEvent('park_selection_attempt_without_zone', { 
          'context': 'reservation_creation_modal'
        });
      }
    } finally {
      span.end(); 
    }
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 bg-transparent flex items-center justify-center z-50 p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full max-h-[80vh] overflow-hidden">
        <div className="flex items-center justify-between p-6 border-b border-gray-200">
          <h3 className="text-xl font-bold text-gray-900">Select Parking Zone</h3>
          <button
            onClick={() => {
              logger.logClick('close_modal_button', 'modal'); 
              onClose();
            }}
            className="text-gray-400 hover:text-gray-600 transition-colors"
          >
            <X className="h-6 w-6" />
          </button>
        </div>

        <div className="p-6">
          {loading ? (
            <div className="text-center py-8">
              <div className="text-gray-500">Loading available parking zones...</div>
            </div>
          ) : parkingLots.length === 0 ? (
            <div className="text-center py-8">
              <AlertCircle className="h-12 w-12 text-gray-400 mx-auto mb-4" />
              <h4 className="text-lg font-semibold text-gray-900 mb-2">
                No Open Parking Zones
              </h4>
              <p className="text-gray-600 text-sm">
                There are currently no open parking zones available. Please check back during business hours.
              </p>
            </div>
          ) : (
            <>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">
                  Choose a parking zone:
                </label>
                <select
                  value={selectedParkId}
                  onChange={(e) => {
                    logger.logEvent('parking_zone_selection_change', { 
                      'selected.zone.id': e.target.value
                    });
                    setSelectedParkId(e.target.value);
                  }}
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-black focus:border-transparent"
                >
                  <option value="">Select a parking zone</option>
                  {parkingLots.map((parking) => (
                    <option key={parking.id} value={parking.id}>
                      {parking.name} - {parking.available}/{parking.total} available - ${parking.price}/hr
                    </option>
                  ))}
                </select>
              </div>

              {selectedParkId && (
                <div className="bg-gray-50 rounded-lg p-4 mb-4">
                  <h4 className="font-semibold text-gray-900 text-sm mb-2">
                    Selected Zone:
                  </h4>
                  {(() => {
                    const selected = parkingLots.find(p => p.id.toString() === selectedParkId);
                    return selected ? (
                      <div className="text-sm text-gray-600">
                        <p><strong>Name:</strong> {selected.name}</p>
                        <p><strong>Location:</strong> {selected.address}</p>
                        <p><strong>Available:</strong> {selected.available} spots</p>
                        <p><strong>Price:</strong> ${selected.price}/hour</p>
                        <p><strong>Hours:</strong> {selected.hours}</p>
                      </div>
                    ) : null;
                  })()}
                </div>
              )}
            </>
          )}
        </div>

        <div className="flex gap-3 p-6 border-t border-gray-200 bg-gray-50">
          <button
            onClick={() => {
              logger.logClick('cancel_modal_button', 'modal'); 
              onClose();
            }}
            className="flex-1 bg-white border border-gray-300 text-gray-700 rounded-lg px-4 py-2 font-semibold hover:bg-gray-50 transition-colors"
          >
            Cancel
          </button>
          <button
            onClick={handleConfirm}
            disabled={!selectedParkId || loading}
            className="flex-1 bg-black text-white rounded-lg px-4 py-2 font-semibold hover:bg-gray-800 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            Select & View on Map
          </button>
        </div>
      </div>
    </div>
  );
};

const getReservationStatus = (reservation) => {
  const now = new Date();
  const startDate = new Date(reservation.validFrom);
  const endDate = new Date(reservation.validUntil || reservation.validFrom); 
  
  if (reservation.isPermanent) {
    return {
      status: "PERMANENT",
      label: "Permanent",
      color: "bg-purple-100 text-purple-800",
      icon: Zap,
      description: "Premium reserved spot"
    };
  }

  if (endDate < now) {
    return {
      status: "COMPLETED",
      label: "Completed",
      color: "bg-gray-100 text-gray-800",
      icon: CheckCircle,
      description: "Reservation completed"
    };
  }

  if (startDate <= now && now <= endDate) {
    if (reservation.spaceStatus === "OCCUPIED") {
      return {
        status: "ACTIVE_OCCUPIED",
        label: "Active (Occupied)",
        color: "bg-red-100 text-red-800",
        icon: Car,
        description: "Vehicle currently parked"
      };
    } else if (reservation.spaceStatus === "RESERVED") {
      return {
        status: "ACTIVE_RESERVED",
        label: "Active (Reserved)",
        color: "bg-yellow-100 text-yellow-800",
        icon: ClockIcon,
        description: "Spot reserved for you"
      };
    }
  }

  if (startDate > now) {
    const daysUntil = Math.ceil((startDate - now) / (1000 * 60 * 60 * 24));
    
    if (daysUntil === 0) {
      return {
        status: "TODAY",
        label: "Today",
        color: "bg-blue-100 text-blue-800",
        icon: Calendar,
        description: "Reservation for today"
      };
    } else if (daysUntil === 1) {
      return {
        status: "TOMORROW",
        label: "Tomorrow",
        color: "bg-green-100 text-green-800",
        icon: Calendar,
        description: "Reservation for tomorrow"
      };
    } else {
      return {
        status: "UPCOMING",
        label: `In ${daysUntil} days`,
        color: "bg-indigo-100 text-indigo-800",
        icon: Calendar,
        description: `Reservation in ${daysUntil} days`
      };
    }
  }

  return {
    status: "UNKNOWN",
    label: "Unknown",
    color: "bg-gray-100 text-gray-800",
    icon: AlertCircle,
    description: "Status unknown"
  };
};

const ReservationCard = ({ reservation, onDelete, isDeleting }) => {
  const [showConfirm, setShowConfirm] = useState(false);

  const handleDeleteClick = () => {
    logger.logClick('delete_reservation_button', 'reservation_card', { 
      'reservation.id': reservation.id,
      'reservation.status': reservation.status
    });
    setShowConfirm(true);
  };

  const handleConfirmDelete = () => {
    logger.logUserAction('reservation_deletion_confirmed', { 
      'reservation.id': reservation.id
    });
    onDelete(reservation.id);
    setShowConfirm(false);
  };

  const handleCancelDelete = () => {
    logger.logClick('cancel_delete_reservation_button', 'reservation_card'); 
    setShowConfirm(false);
  };

  const handleViewMapClick = () => {
    logger.logUserAction('view_reservation_on_map', { 
      'reservation.id': reservation.id,
      'parking.zone.id': reservation.zoneId,
      'space.number': reservation.spaceNumber
    });
    window.location.href = `/dashboard?parkId=${reservation.zoneId}`;
  };

  const handlePayToLeaveClick = () => {
    const activeParkingData = {
      passId: reservation.id,
      licensePlate: reservation.plate,
      parkingZoneId: reservation.zoneId,
      entryTime: reservation.validFrom,
      holdAmount: reservation.price * 10,
      authorizationCode: `AUTH-${Date.now()}`,
    };

    try {
      localStorage.setItem(
        "activeParking",
        JSON.stringify(activeParkingData)
      );
      logger.logUserAction('pay_to_leave_initiated', { 
        'reservation.id': reservation.id,
        'parking.zone.id': reservation.zoneId,
        'plate.number': reservation.plate
      });
      window.location.href = "/client-pay";
    } catch (error) {
      logger.logError(error, { 
        'error.context': 'localStorage_pay_to_leave',
        'reservation.id': reservation.id
      });
      console.error("Error saving to localStorage:", error);
    }
  };

  const reservationStatus = getReservationStatus(reservation);
  const StatusIcon = reservationStatus.icon;

  const startDate = new Date(reservation.validFrom);
  const now = new Date();
  const hoursUntil = Math.floor((startDate - now) / (1000 * 60 * 60));
  const minutesUntil = Math.floor(((startDate - now) / (1000 * 60)) % 60);

  return (
    <div className="relative bg-white shadow-md border-2 border-black rounded-lg p-6 hover:shadow-xl transition-all max-w-4xl mx-auto my-4">
      <div className={`absolute -top-2 -right-2 ${reservationStatus.color} px-3 py-1 rounded-full text-xs font-bold flex items-center gap-1`}>
        <StatusIcon className="h-3 w-3" />
        {reservationStatus.label}
      </div>

      <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-6">
        {/* Left Section: Space Number & Details */}
        <div className="flex items-start gap-6 flex-1">
          {/* Parking Space Number */}
          <div className="flex flex-col items-center justify-center min-w-fit bg-gray-100 text-gray-900 p-4 rounded-lg border border-gray-300">
            <h2 className="text-4xl sm:text-5xl font-bold">
              {reservation.spaceNumber || `#${reservation.spaceId}`}
            </h2>
            <p className="text-xs font-medium mt-1 text-gray-600">
              PARKING SPACE
            </p>
          </div>

          {/* Details */}
          <div className="flex flex-col space-y-3 flex-1">
            {/* Zone Name & Price */}
            <div className="flex items-center gap-3 flex-wrap">
              <h3 className="text-xl sm:text-2xl font-bold text-black">
                {reservation.name}
              </h3>

              <span className="text-xs bg-black text-white px-3 py-1.5 rounded font-bold">
                ${reservation.price}/hr
              </span>

              <span
                className={`text-xs font-bold px-3 py-1.5 rounded ${
                  reservation.spaceStatus === "OCCUPIED"
                    ? "bg-red-600 text-white"
                    : reservation.spaceStatus === "RESERVED"
                    ? "bg-yellow-400 text-black"
                    : reservation.spaceStatus === "FREE"
                    ? "bg-green-500 text-white"
                    : "bg-gray-300 text-black"
                }`}
                title={`Current space status: ${reservation.spaceStatus}`}
              >
                Space: {reservation.spaceStatus}
              </span>
            </div>

            {/* Location */}
            <div className="flex flex-wrap items-center text-sm text-gray-800 gap-3">
              <div className="flex items-center gap-1.5">
                <MapPin className="h-4 w-4 text-black" />
                <span className="font-semibold">{reservation.location}</span>
              </div>
            </div>

            {/* Vehicle Info */}
            <div className="flex flex-wrap items-center text-sm text-gray-800 gap-3">
              <div className="flex items-center gap-1.5">
                <Car className="h-4 w-4 text-black" />
                <span>{reservation.vehicle}</span>
              </div>
              <span className="text-gray-400">•</span>
              <span className="font-bold">{reservation.plate}</span>
            </div>

            {/* Date & Time */}
            <div className="flex items-center text-sm text-gray-800 gap-1.5">
              <Calendar className="h-4 w-4 text-black" />
              <span>{reservation.date}</span>
              <span className="text-gray-400">•</span>
              <Clock className="h-4 w-4 text-black" />
              <span className="font-bold">{reservation.startTime}</span>
              {reservation.validUntil && (
                <>
                  <span className="text-gray-400">•</span>
                  <span className="text-gray-600">to</span>
                  <span className="font-bold">
                    {new Date(reservation.validUntil).toLocaleTimeString([], {
                      hour: "2-digit",
                      minute: "2-digit",
                    })}
                  </span>
                </>
              )}
            </div>

            <div className="text-xs text-gray-600 bg-gray-50 p-2 rounded border border-gray-200">
              <p className="font-medium">{reservationStatus.description}</p>
              
              {reservationStatus.status.startsWith("UPCOMING") || reservationStatus.status === "TODAY" ? (
                <p className="mt-1">
                  Starts in:{" "}
                  <span className="font-bold">
                    {hoursUntil > 0 ? `${hoursUntil}h ` : ""}
                    {minutesUntil}m
                  </span>
                </p>
              ) : reservationStatus.status === "ACTIVE_RESERVED" ? (
                <p className="mt-1">
                  Your spot is reserved and waiting for you
                </p>
              ) : reservationStatus.status === "ACTIVE_OCCUPIED" ? (
                <p className="mt-1">
                  Your vehicle is currently parked in this spot
                </p>
              ) : reservationStatus.status === "PERMANENT" ? (
                <p className="mt-1 text-purple-600">
                  Premium permanent parking spot
                </p>
              ) : null}
            </div>

            {reservation.isPermanent && (
              <div className="flex items-center gap-2 text-xs text-purple-700 bg-purple-50 p-2 rounded border border-purple-200">
                <Zap className="h-3 w-3" />
                <span className="font-bold">PERMANENT RESERVATION</span>
              </div>
            )}
          </div>
        </div>

        {/* Right Section: Actions */}
        <div className="flex flex-col gap-3 sm:ml-4 w-44">
          <button
            onClick={handleViewMapClick}
            className="w-full bg-black hover:bg-gray-800 text-white rounded-lg px-5 py-2.5 font-bold text-sm transition-all flex items-center justify-center gap-2 border-2 border-black"
          >
            <Map className="h-4 w-4" /> VIEW MAP
          </button>

          {reservationStatus.status === "ACTIVE_OCCUPIED" && (
            <button
              onClick={handlePayToLeaveClick}
              className="w-full bg-green-600 hover:bg-green-700 text-white rounded-lg px-5 py-2.5 font-bold text-sm transition-all flex items-center justify-center gap-2 border-2 border-green-600"
            >
              <DollarSign className="h-4 w-4" />
              PAY TO LEAVE
            </button>
          )}

          {!reservation.isPermanent && 
           (reservationStatus.status.startsWith("UPCOMING") || 
            reservationStatus.status === "TODAY" || 
            reservationStatus.status === "TOMORROW" || 
            reservationStatus.status === "ACTIVE_RESERVED") &&
           (!showConfirm ? (
              <button
                onClick={handleDeleteClick}
                disabled={isDeleting}
                className="w-full bg-white hover:bg-gray-100 text-black border-2 border-black rounded-lg px-5 py-2.5 font-bold text-sm transition-all flex items-center justify-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed"
              >
                <Trash2 className="h-4 w-4" />
                {isDeleting ? "DELETING..." : "DELETE"}
              </button>
            ) : (
              <div className="w-full bg-gray-100 border-2 border-black rounded-lg p-3">
                <div className="flex items-start gap-2 mb-2">
                  <AlertCircle className="h-4 w-4 text-black mt-0.5" />
                  <p className="text-xs text-black font-bold">
                    Delete this reservation?
                  </p>
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={handleConfirmDelete}
                    disabled={isDeleting}
                    className="flex-1 bg-black hover:bg-gray-800 text-white rounded px-3 py-1.5 text-xs font-bold transition-all disabled:opacity-50"
                  >
                    YES
                  </button>
                  <button
                    onClick={handleCancelDelete}
                    disabled={isDeleting}
                    className="flex-1 bg-white hover:bg-gray-100 text-black border-2 border-black rounded px-3 py-1.5 text-xs font-bold transition-all disabled:opacity-50"
                  >
                    CANCEL
                  </button>
                </div>
              </div>
            ))}
        </div>
      </div>
    </div>
  );
};

const ReservationPage = () => {
  const { isAuthenticated, token } = useAuth();
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState(null);
  const [error, setError] = useState(null);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [sortOrder, setSortOrder] = useState("DESC");
  const [showParkModal, setShowParkModal] = useState(false);
  const [toast, setToast] = useState({
    show: false,
    type: 'success',
    title: '',
    message: '',
    icon: '✅'
  });

  useEffect(() => {
    if (isAuthenticated && token) {
      logger.logPageView('reservations_page_viewed'); 
      fetchReservations();
    }
  }, [isAuthenticated, token]);

  const fetchReservations = async () => {
    const span = tracer.startSpan('fetch_user_reservations'); 
    span.setAttribute('user.authenticated', isAuthenticated); 
    
    setLoading(true);
    setError(null);
    try {
      const response = await fetch("/api/parkingpass", {
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
      });

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch reservations' }); 
        throw new Error("Failed to fetch reservations");
      }

      const data = await response.json();

      // Format reservations
      const formatted = data.map((r) => {
        const startDate = new Date(r.validFrom);
        const endDate = r.validUntil ? new Date(r.validUntil) : null;
        
        return {
          id: r.id,
          zoneId: r.zone?.id,
          spaceId: r.space?.id,
          spaceNumber: r.space?.number || `Space ${r.space?.id}`,
          spaceStatus: r.space?.status || "UNKNOWN",
          status: r.space?.status || "UNKNOWN", 
          name: r.zone?.name || "Unknown Zone",
          price: r.zone?.hourlyRate || 0,
          location: r.zone?.location || "Unknown Location",
          vehicle:
            `${r.vehicle?.make || ""} ${r.vehicle?.model || ""}`.trim() ||
            "Unknown Vehicle",
          plate: r.vehicle?.licensePlate || "N/A",
          date: startDate.toLocaleDateString(),
          startTime: startDate.toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit",
          }),
          validFrom: r.validFrom,
          validUntil: r.validUntil,
          isPermanent: r.isPermanent || false,
          isActive: startDate <= new Date() && (!endDate || new Date() <= endDate),
          isFuture: startDate > new Date(),
          isPast: endDate && endDate < new Date(),
        };
      });

      // Sort by date (newest first)
      formatted.sort((a, b) => new Date(b.validFrom) - new Date(a.validFrom));

      setReservations(formatted);
      span.setStatus({ code: SpanStatusCode.OK }); 
      span.setAttribute('reservations.count', formatted.length); 
      logger.logEvent('reservations_fetch_success', { 
        'reservations.count': formatted.length
      });
    } catch (err) {
      console.error("Error fetching reservations:", err);
      setError(err.message);
      span.recordException(err); 
      logger.logError(err, { 
        'error.context': 'fetch_reservations_api'
      });
    } finally {
      setLoading(false);
      span.end(); 
    }
  };

  const deleteReservation = async (id) => {
    const span = tracer.startSpan('delete_reservation'); 
    span.setAttribute('reservation.id', id); 
    
    setDeletingId(id);
    try {
      const response = await fetch(`/api/parkingpass/${id}`, {
        method: "DELETE",
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      if (!response.ok) {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to delete reservation' }); 
        throw new Error("Failed to delete reservation");
      }

      const deletedReservation = reservations.find(r => r.id === id);
      
      setReservations(reservations.filter((r) => r.id !== id));

      span.setStatus({ code: SpanStatusCode.OK }); 
      logger.logUserAction('reservation_deleted_success', { 
        'reservation.id': id
      });
      
      setToast({
        show: true,
        type: 'success',
        title: 'Reservation Cancelled',
        message: deletedReservation 
          ? `Successfully cancelled reservation for ${deletedReservation.name} on ${deletedReservation.date}`
          : 'Reservation cancelled successfully!',
        icon: '🗑️'
      });

      setTimeout(() => {
        setToast(prev => ({ ...prev, show: false }));
      }, 5000);
      
    } catch (err) {
      console.error("Error deleting reservation:", err);
      span.recordException(err); 
      logger.logError(err, { 
        'error.context': 'delete_reservation_api',
        'reservation.id': id
      });
      
      setToast({
        show: true,
        type: 'error',
        title: 'Deletion Failed',
        message: 'Failed to cancel reservation. Please try again.',
        icon: '❌'
      });
    } finally {
      setDeletingId(null);
      span.end(); 
    }
  };

  const ToastNotification = () => {
    if (!toast.show) return null;

    const bgColor = {
      'success': 'bg-green-50 border-green-200',
      'error': 'bg-red-50 border-red-200',
    }[toast.type] || 'bg-gray-50 border-gray-200';

    const textColor = {
      'success': 'text-green-800',
      'error': 'text-red-800',
    }[toast.type] || 'text-gray-800';

    return (
      <div className="fixed top-4 right-4 z-50 animate-slide-in">
        <div className={`${bgColor} border rounded-lg shadow-lg max-w-sm`}>
          <div className="flex items-start p-4">
            <div className="flex-shrink-0 mr-3 text-xl">{toast.icon}</div>
            <div className="flex-1">
              <h4 className={`font-bold ${textColor}`}>{toast.title}</h4>
              <p className={`text-sm mt-1 ${textColor.replace('800', '700')}`}>
                {toast.message}
              </p>
            </div>
            <button
              onClick={() => setToast(prev => ({ ...prev, show: false }))}
              className="ml-4 text-gray-400 hover:text-gray-600"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
          <div className="h-1 w-full bg-gray-200 overflow-hidden">
            <div 
              className={`h-full ${
                toast.type === 'success' ? 'bg-green-500' : 'bg-red-500'
              } animate-progress`}
              style={{ animationDuration: '5s' }}
            />
          </div>
        </div>
      </div>
    );
  };

  const handleSelectPark = (selectedPark) => {
    logger.logUserAction('redirect_to_parking_map', { 
      'parking.zone.id': selectedPark.id,
      'parking.zone.name': selectedPark.name,
      'context': 'from_reservation_page'
    });
    window.location.href = `/dashboard?parkId=${selectedPark.id}`;
  };

  const handleCreateReservationClick = () => {
    logger.logClick('create_new_reservation_button', 'page_header'); 
    setShowParkModal(true);
  };

  const handleStatusFilterChange = (e) => {
    logger.logEvent('reservation_status_filter_change', { 
      'filter.value': e.target.value,
      'filter.type': 'reservation_status'
    });
    setStatusFilter(e.target.value);
  };

  const handleSortOrderChange = (e) => {
    logger.logEvent('reservation_sort_order_change', { 
      'sort.order': e.target.value,
      'sort.type': 'date'
    });
    setSortOrder(e.target.value);
  };

  const filterReservations = (reservations) => {
    if (statusFilter === "ALL") return reservations;
    
    return reservations.filter(reservation => {
      const status = getReservationStatus(reservation);
      
      switch (statusFilter) {
        case "ACTIVE":
          return status.status.startsWith("ACTIVE_");
        case "UPCOMING":
          return status.status.startsWith("UPCOMING") || 
                 status.status === "TODAY" || 
                 status.status === "TOMORROW";
        case "COMPLETED":
          return status.status === "COMPLETED";
        case "PERMANENT":
          return status.status === "PERMANENT";
        case "OCCUPIED":
          return reservation.spaceStatus === "OCCUPIED";
        case "RESERVED":
          return reservation.spaceStatus === "RESERVED";
        case "FREE":
          return reservation.spaceStatus === "FREE";
        default:
          return true;
      }
    });
  };

  if (!isAuthenticated) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 via-blue-50 to-slate-100">
        <Navbar />
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 text-center">
          <div className="bg-white rounded-2xl shadow-lg p-8">
            <h2 className="text-2xl font-bold text-gray-900 mb-4">
              Authentication Required
            </h2>
            <p className="text-gray-600 mb-6">
              Please sign in to view your reservations.
            </p>
            <button
              onClick={() => {
                logger.logClick('sign_in_button', 'authentication_required'); 
                window.location.href = "/signin";
              }}
              className="bg-blue-600 hover:bg-blue-700 text-white px-6 py-3 rounded-lg font-semibold transition-colors"
            >
              Sign In
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-blue-50 to-slate-100">
      <style>{`
        @keyframes slide-in {
          from { transform: translateX(100%); opacity: 0; }
          to { transform: translateX(0); opacity: 1; }
        }
        
        @keyframes progress {
          from { width: 100%; }
          to { width: 0%; }
        }
        
        .animate-slide-in {
          animation: slide-in 0.3s ease-out forwards;
        }
        
        .animate-progress {
          animation: progress 5s linear forwards;
        }
      `}</style>
      
      <ToastNotification />
      
      <Navbar />
      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {/* Header */}
        <div className="text-center mb-8">
          <h1 className="text-4xl font-bold text-gray-900 mb-2">
            My Reservations
          </h1>
          <p className="text-gray-600">
            View and manage your parking reservations
          </p>

          {/* Create New Reservation Button */}
          <div className="mt-6">
            <button
              onClick={handleCreateReservationClick}
              className="inline-flex items-center gap-2 bg-black hover:bg-gray-900 text-white px-6 py-3 rounded-lg font-semibold transition-colors"
            >
              <Calendar className="h-5 w-5" />
              Create New Reservation
            </button>
          </div>
        </div>

        {/* Error Message */}
        {error && (
          <div className="bg-red-50 border border-red-200 rounded-lg p-4 mb-6 max-w-4xl mx-auto">
            <div className="flex items-start gap-2">
              <AlertCircle className="h-5 w-5 text-red-600 mt-0.5" />
              <div>
                <h3 className="font-semibold text-red-800">
                  Error Loading Reservations
                </h3>
                <p className="text-sm text-red-700 mt-1">{error}</p>
              </div>
            </div>
          </div>
        )}

        {/* Loading State */}
        {loading ? (
          <div className="flex items-center justify-center py-12">
            <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600"></div>
          </div>
        ) : reservations.length === 0 ? (
          /* Empty State */
          <div className="text-center py-12">
            <div className="bg-white rounded-2xl shadow-lg p-12 max-w-2xl mx-auto">
              <Calendar className="h-16 w-16 text-gray-400 mx-auto mb-4" />
              <h3 className="text-2xl font-bold text-gray-900 mb-2">
                No Reservations Yet
              </h3>
              <p className="text-gray-600 mb-6">
                You haven't made any parking reservations. Start by creating
                your first one!
              </p>
              <button
                onClick={handleCreateReservationClick}
                className="inline-flex items-center gap-2 bg-blue-600 hover:bg-blue-700 text-white px-6 py-3 rounded-lg font-semibold transition-colors"
              >
                <Map className="h-5 w-5" />
                Browse Parking Zones
              </button>
            </div>
          </div>
        ) : (
          /* Reservations List */
          <div className="space-y-4">
            {/* Filters */}
            <div className="flex flex-wrap items-center justify-between mb-6 gap-4 max-w-4xl mx-auto">
              {/* Status Filter */}
              <div className="flex items-center gap-2">
                <label className="text-sm font-semibold text-gray-700">
                  Filter by:
                </label>
                <select
                  value={statusFilter}
                  onChange={handleStatusFilterChange}
                  className="border border-gray-300 rounded-lg px-3 py-1.5 text-sm bg-white shadow-sm focus:outline-none focus:ring-2 focus:ring-black"
                >
                  <option value="ALL">All Reservations</option>
                  <option value="ACTIVE">Active (Now)</option>
                  <option value="UPCOMING">Upcoming</option>
                  <option value="COMPLETED">Completed</option>
                  <option value="PERMANENT">Permanent</option>
                  <option value="OCCUPIED">Space: Occupied</option>
                  <option value="RESERVED">Space: Reserved</option>
                  <option value="FREE">Space: Free</option>
                </select>
              </div>

              {/* Sort Filter */}
              <div className="flex items-center gap-2">
                <label className="text-sm font-semibold text-gray-700">
                  Sort by date:
                </label>
                <select
                  value={sortOrder}
                  onChange={handleSortOrderChange}
                  className="border border-gray-300 rounded-lg px-3 py-1.5 text-sm bg-white shadow-sm focus:outline-none focus:ring-2 focus:ring-black"
                >
                  <option value="DESC">Newest First</option>
                  <option value="ASC">Oldest First</option>
                </select>
              </div>
            </div>

            {filterReservations(reservations)
              .sort((a, b) =>
                sortOrder === "DESC"
                  ? new Date(b.validFrom) - new Date(a.validFrom)
                  : new Date(a.validFrom) - new Date(b.validFrom)
              )
              .map((reservation) => (
                <ReservationCard
                  key={reservation.id}
                  reservation={reservation}
                  onDelete={deleteReservation}
                  isDeleting={deletingId === reservation.id}
                />
              ))}
          </div>
        )}
      </main>

      <ParkSelectionModal
        isOpen={showParkModal}
        onClose={() => setShowParkModal(false)}
        onSelectPark={handleSelectPark}
        token={token}
      />
    </div>
  );
};

const ProtectedReservationPage = () => (
  <RoleRoute requiredRoles={["registered", "admin", "security"]}>
    <ReservationPage />
  </RoleRoute>
);

export default ProtectedReservationPage;