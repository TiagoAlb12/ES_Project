import React, { useState, useEffect } from "react";
import {
  X,
  MapPin,
  Clock,
  DollarSign,
  Calendar as CalendarIcon,
  Car,
  ArrowLeft,
  User,
  Trash2,
  Crown,
  Users,
  AlertCircle,
  Info,
  AlertTriangle,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import { toast } from 'react-toastify';

const CustomConfirmDialog = ({ isVisible, title, message, onConfirm, onCancel, confirmText = "Confirm", cancelText = "Cancel" }) => {
  useEffect(() => {
    if (isVisible) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = 'unset';
    }

    return () => {
      document.body.style.overflow = 'unset';
    };
  }, [isVisible]);

  if (!isVisible) return null;

  return (
    <div className="fixed inset-0 flex items-center justify-center p-6 z-[10002] bg-black/50">
      <div className="bg-white rounded-xl shadow-2xl border border-gray-200 p-6 max-w-md w-full mx-auto animate-in zoom-in duration-300">
        <div className="flex items-start gap-3 mb-4">
          <div className="flex-shrink-0 p-2 rounded-full bg-red-100">
            <AlertTriangle className="h-6 w-6 text-red-600" />
          </div>
          <div className="flex-1">
            <h3 className="font-semibold text-gray-900 mb-1">{title}</h3>
            <p className="text-gray-600 text-sm whitespace-pre-line">{message}</p>
          </div>
          <button
            onClick={onCancel}
            className="flex-shrink-0 text-gray-400 hover:text-gray-600 transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="flex gap-3 justify-end">
          <button
            onClick={onCancel}
            className="px-4 py-2 rounded-lg text-sm font-medium border border-gray-300 text-gray-700 hover:bg-gray-50 transition-colors"
          >
            {cancelText}
          </button>
          <button
            onClick={onConfirm}
            className={`px-4 py-2 rounded-lg text-sm font-medium text-white transition-colors ${
              confirmText.toLowerCase().includes('delete') 
                ? 'bg-red-600 hover:bg-red-700' 
                : 'bg-blue-600 hover:bg-blue-700'
            }`}
          >
            {confirmText}
          </button>
        </div>
      </div>
    </div>
  );
};

const ParkingSpaceSelector = ({ spaces, selectedSpace, onSpaceSelect, reservations }) => {
  const getSpaceStatus = (space) => {
    const reservation = reservations.find((r) => r.space?.id === space.id);
    if (reservation && reservation.isPermanent) {
      return "permanent";
    }
    
    switch (space.status) {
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
      case "available": return "bg-green-500 hover:bg-green-600";
      case "occupied": return "bg-red-400 cursor-not-allowed";
      case "reserved": return "bg-yellow-500 hover:bg-yellow-600 cursor-pointer";
      case "permanent": return "bg-purple-500 hover:bg-purple-600 cursor-pointer";
      default: return "bg-gray-300";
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
                {orderedSpaces.filter((s) => getSpaceStatus(s) === "available").length} / {orderedSpaces.length} available
              </span>
            </div>
            <div className="grid grid-cols-5 sm:grid-cols-6 md:grid-cols-8 lg:grid-cols-10 gap-2">
              {orderedSpaces.map((space) => {
                const status = getSpaceStatus(space);
                const isSelected = selectedSpace === space.id;

                return (
                  <button
                    key={space.id}
                    onClick={() => onSpaceSelect(space.id)}
                    disabled={status === "occupied"}
                    className={`relative p-2 rounded-lg text-xs font-medium text-white transition-all ${
                      isSelected ? "ring-2 ring-blue-500 ring-offset-2 transform scale-105" : ""
                    } ${getStatusColor(status)} ${
                      status !== "occupied" ? "hover:scale-105" : ""
                    }`}
                    title={`${space.number} - ${status === "permanent" ? "Permanent Reservation" : status}`}
                  >
                    {space.number.replace("Space ", "")}
                    {status === "permanent" && (
                      <Crown className="absolute -top-1 -right-1 w-3 h-3 text-yellow-300" />
                    )}
                    {isSelected && status !== "permanent" && (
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
        <div className="flex items-center gap-2">
          <div className="w-4 h-4 bg-purple-500 rounded"></div>
          <span className="text-gray-700">Permanent</span>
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

const UserSelectionModal = ({ isOpen, onClose, onUserSelect, token }) => {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(false);
  const [searchTerm, setSearchTerm] = useState("");

  useEffect(() => {
    if (isOpen) fetchUsers();
  }, [isOpen]);

  const fetchUsers = async () => {
    setLoading(true);
    try {
      const response = await fetch("/api/users/premium", {
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      });
      if (response.ok) {
        const data = await response.json();
        setUsers(data);
      }
    } catch (error) {
      console.error("Error fetching users:", error);
    } finally {
      setLoading(false);
    }
  };

  const filteredUsers = users.filter(
    (user) =>
      user.name?.toLowerCase().includes(searchTerm.toLowerCase()) ||
      user.email?.toLowerCase().includes(searchTerm.toLowerCase())
  );

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-[10001] p-4">
      <div className="bg-white rounded-2xl max-w-2xl w-full max-h-[80vh] overflow-hidden">
        <div className="border-b border-gray-200 p-6">
          <div className="flex items-center justify-between">
            <h3 className="text-xl font-bold text-gray-900">Select User</h3>
            <button onClick={onClose} className="p-2 hover:bg-gray-100 rounded-lg">
              <X className="h-5 w-5" />
            </button>
          </div>
          <div className="mt-4">
            <input
              type="text"
              placeholder="Search users by name or email..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
            />
          </div>
        </div>

        <div className="p-4 max-h-96 overflow-y-auto">
          {loading ? (
            <div className="text-center py-8">Loading users...</div>
          ) : filteredUsers.length === 0 ? (
            <div className="text-center py-8 text-gray-500">No users found</div>
          ) : (
            <div className="space-y-2">
              {filteredUsers.map((user) => (
                <button
                  key={user.id}
                  onClick={() => onUserSelect(user)}
                  className="w-full p-4 text-left border border-gray-200 rounded-lg hover:bg-gray-50 transition-colors"
                >
                  <div className="flex items-center justify-between">
                    <div>
                      <h4 className="font-semibold text-gray-900">{user.name}</h4>
                      <p className="text-sm text-gray-600">{user.email}</p>
                      {user.subscription && (
                        <div className="flex items-center gap-1 mt-1">
                          <Crown className="h-4 w-4 text-yellow-500" />
                          <span className="text-xs text-yellow-600 font-medium">
                            {user.subscription.plan} Subscription
                            {user.hasActiveSubscription && " (Active)"}
                          </span>
                        </div>
                      )}
                    </div>
                    <div className="text-right">
                      <div className={`px-2 py-1 rounded-full text-xs font-medium ${
                        user.role === "ADMIN" ? "bg-purple-100 text-purple-800" :
                        user.role === "PREMIUM" ? "bg-yellow-100 text-yellow-800" :
                        "bg-blue-100 text-blue-800"
                      }`}>
                        {user.role}
                      </div>
                    </div>
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

const ReservationCalendar = ({ reservations, onSelectReservation, selectedDate, onDateChange }) => {
  const [currentMonth, setCurrentMonth] = useState(new Date());
  
  const getDaysInMonth = (date) => {
    const year = date.getFullYear();
    const month = date.getMonth();
    const firstDay = new Date(year, month, 1);
    const lastDay = new Date(year, month + 1, 0);
    return { firstDay, lastDay, daysInMonth: lastDay.getDate() };
  };

  const { firstDay, lastDay, daysInMonth } = getDaysInMonth(currentMonth);

  const getReservationsForDate = (date) => {
    return reservations.filter(res => {
      const resDate = new Date(res.validFrom);
      return resDate.getDate() === date.getDate() &&
             resDate.getMonth() === date.getMonth() &&
             resDate.getFullYear() === date.getFullYear();
    });
  };

  const handlePrevMonth = () => {
    setCurrentMonth(new Date(currentMonth.getFullYear(), currentMonth.getMonth() - 1, 1));
  };

  const handleNextMonth = () => {
    setCurrentMonth(new Date(currentMonth.getFullYear(), currentMonth.getMonth() + 1, 1));
  };

  const formatDate = (date) => {
    return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
  };

  const isToday = (date) => {
    const today = new Date();
    return date.getDate() === today.getDate() &&
           date.getMonth() === today.getMonth() &&
           date.getFullYear() === today.getFullYear();
  };

  const isSelected = (date) => {
    if (!selectedDate) return false;
    return date.getDate() === selectedDate.getDate() &&
           date.getMonth() === selectedDate.getMonth() &&
           date.getFullYear() === selectedDate.getFullYear();
  };

  const renderCalendarDays = () => {
    const days = [];
    const firstDayOfMonth = firstDay.getDay();
    
    for (let i = 0; i < firstDayOfMonth; i++) {
      days.push(<div key={`empty-${i}`} className="h-10"></div>);
    }

    for (let day = 1; day <= daysInMonth; day++) {
      const date = new Date(currentMonth.getFullYear(), currentMonth.getMonth(), day);
      const dayReservations = getReservationsForDate(date);
      const hasReservations = dayReservations.length > 0;

      days.push(
        <button
          key={day}
          onClick={() => onDateChange(date)}
          className={`h-10 rounded-lg flex flex-col items-center justify-center transition-all ${
            isSelected(date)
              ? 'bg-blue-600 text-white'
              : isToday(date)
              ? 'bg-blue-100 text-blue-700 font-semibold'
              : hasReservations
              ? 'bg-red-50 text-red-700 hover:bg-red-100'
              : 'text-gray-700 hover:bg-gray-100'
          }`}
        >
          <span className="text-sm">{day}</span>
          {hasReservations && (
            <div className="flex gap-0.5 mt-0.5">
              {dayReservations.slice(0, 2).map((res, idx) => (
                <div
                  key={idx}
                  className={`w-1.5 h-1.5 rounded-full ${
                    res.isPermanent ? 'bg-purple-500' : 'bg-red-500'
                  }`}
                  title={`${res.isPermanent ? 'Permanent' : 'Reservation'}: ${res.space?.number}`}
                ></div>
              ))}
              {dayReservations.length > 2 && (
                <div className="w-1.5 h-1.5 rounded-full bg-gray-400" title={`+${dayReservations.length - 2} more`}></div>
              )}
            </div>
          )}
        </button>
      );
    }

    return days;
  };

  return (
    <div className="bg-white border border-gray-200 rounded-xl p-4">
      <div className="flex items-center justify-between mb-4">
        <h4 className="font-semibold text-gray-900">Reservation Calendar</h4>
        <div className="flex items-center gap-2">
          <button
            onClick={handlePrevMonth}
            className="p-1 hover:bg-gray-100 rounded"
          >
            <ChevronLeft className="h-4 w-4" />
          </button>
          <span className="text-sm font-medium text-gray-700">
            {currentMonth.toLocaleDateString('en-US', { month: 'long', year: 'numeric' })}
          </span>
          <button
            onClick={handleNextMonth}
            className="p-1 hover:bg-gray-100 rounded"
          >
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>
      </div>

      <div className="grid grid-cols-7 gap-1 mb-2">
        {['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((day) => (
          <div key={day} className="text-center text-xs font-medium text-gray-500 py-1">
            {day}
          </div>
        ))}
      </div>

      <div className="grid grid-cols-7 gap-1">
        {renderCalendarDays()}
      </div>

      {selectedDate && (
        <div className="mt-4 pt-4 border-t border-gray-200">
          <h5 className="font-medium text-gray-900 mb-2">
            Reservations for {formatDate(selectedDate)}
          </h5>
          <div className="space-y-2 max-h-40 overflow-y-auto">
            {getReservationsForDate(selectedDate).length === 0 ? (
              <p className="text-sm text-gray-500 text-center py-2">No reservations</p>
            ) : (
              getReservationsForDate(selectedDate).map((res) => (
                <div
                  key={res.id}
                  className={`p-2 rounded-lg border text-sm ${
                    res.isPermanent 
                      ? 'bg-purple-50 border-purple-200' 
                      : 'bg-yellow-50 border-yellow-200'
                  }`}
                >
                  <div className="flex justify-between items-start">
                    <div>
                      <div className="font-medium text-gray-900">Space {res.space?.number}</div>
                      <div className="text-xs text-gray-600 mt-0.5">
                        {res.issuedBy?.name} • {res.vehicle?.licensePlate}
                      </div>
                    </div>
                    <button
                      onClick={() => onSelectReservation(res)}
                      className="text-red-600 hover:text-red-800 text-xs font-medium"
                    >
                      Delete
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
};

export default function ParkingModalAdmin({ parking, onClose }) {
  const { token } = useAuth();
  const [step, setStep] = useState("occupancy");
  const [allSpaces, setAllSpaces] = useState([]);
  const [selectedSpace, setSelectedSpace] = useState("");
  const [reservations, setReservations] = useState([]);
  const [selectedReservation, setSelectedReservation] = useState(null);
  const [loading, setLoading] = useState(false);
  const [showUserModal, setShowUserModal] = useState(false);
  const [selectedUser, setSelectedUser] = useState(null);
  const [showPermanentForm, setShowPermanentForm] = useState(false);
  const [showCalendar, setShowCalendar] = useState(false);
  const [selectedDate, setSelectedDate] = useState(null);

  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [showFinalDeleteConfirm, setShowFinalDeleteConfirm] = useState(false);
  const [deletingReservationId, setDeletingReservationId] = useState(null);
  const [alertTitle, setAlertTitle] = useState("");
  const [alertMessage, setAlertMessage] = useState("");

  useEffect(() => {
    fetchParkingSpaces();
    fetchReservations();
  }, [parking.id]);

  useEffect(() => {
    return () => {
      document.body.style.overflow = 'unset';
    };
  }, []);

  const fetchParkingSpaces = async () => {
    try {
      const response = await fetch(`/api/parkingzone/${parking.id}`, {
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      });
      if (response.ok) {
        const data = await response.json();
        const spaces = data.spaces.map((space) => ({ ...space, floor: 0 }));
        setAllSpaces(spaces);
      } else {
        setAllSpaces(parking.spots || []);
      }
    } catch (error) {
      console.error("Error fetching spaces:", error);
      setAllSpaces(parking.spots || []);
    }
  };

  const fetchReservations = async () => {
    try {
      const response = await fetch(`/api/parkingpass/zone/${parking.id}`, {
        headers: { 
          Authorization: `Bearer ${token}`, 
          "Content-Type": "application/json" 
        },
      });
      
      if (response.ok) {
        const data = await response.json();
        
        let reservationsArray = [];
        
        if (data.passes && Array.isArray(data.passes)) {
          reservationsArray = data.passes;
        } else if (Array.isArray(data)) {
          reservationsArray = data;
        } else {
          Object.values(data).forEach(value => {
            if (Array.isArray(value)) {
              reservationsArray = value;
            }
          });
        }
        
        setReservations(reservationsArray);
      } else {
        setReservations([]);
      }
    } catch (error) {
      console.error("Error fetching reservations:", error);
      setReservations([]);
    }
  };

  const handleSpaceSelect = (spaceId) => {
    setSelectedSpace(spaceId);
    
    const reservation = reservations.find((r) => r.space?.id === spaceId);
    if (reservation) {
      setSelectedReservation(reservation);
      setStep("reservation-details");
    } else {
      setSelectedReservation(null);
      const space = allSpaces.find((s) => s.id === spaceId);
      if (space && space.status === "FREE") {
        setShowPermanentForm(true);
      } else {
        toast.info(`Space ${space?.number} is ${space?.status}. Please select a FREE space.`);
      }
    }
  };

  const handleDeleteReservationClick = (reservation) => {
    setSelectedReservation(reservation);
    
    if (reservation.isPermanent) {
      setAlertTitle(`Delete Permanent Reservation?`);
      setAlertMessage(`Are you sure you want to delete this PERMANENT reservation for space ${reservation.space?.number}?\n\nThis will free up the space for other users.`);
    } else {
      setAlertTitle(`Delete Reservation?`);
      setAlertMessage(`Are you sure you want to delete this reservation for space ${reservation.space?.number}?\n\nThis will free up the parking space immediately.`);
    }
    
    setShowDeleteConfirm(true);
  };

  const handleDeleteConfirm = () => {
    setShowDeleteConfirm(false);
    
    if (!selectedReservation) return;
    
    setDeletingReservationId(selectedReservation.id);
    
    if (selectedReservation.isPermanent) {
      setAlertTitle(`⚠️ FINAL WARNING: Delete Permanent Reservation`);
      setAlertMessage(`Deleting this PERMANENT reservation will:\n\n• Immediately free up space ${selectedReservation.space?.number}\n• Remove permanent access for ${selectedReservation.issuedBy?.name}\n• This action cannot be undone\n\nAre you absolutely sure?`);
    } else {
      setAlertTitle(`⚠️ FINAL WARNING: Delete Reservation`);
      setAlertMessage(`Deleting this reservation will:\n\n• Free up space ${selectedReservation.space?.number}\n• Cancel parking access for ${selectedReservation.issuedBy?.name}\n• This action cannot be undone\n\nAre you absolutely sure?`);
    }
    
    setShowFinalDeleteConfirm(true);
  };

  const handleFinalDeleteConfirm = async () => {
    setShowFinalDeleteConfirm(false);
    
    if (!selectedReservation) return;
    
    try {
      let deleteUrl = `/api/parkingpass/${selectedReservation.id}`;
      
      if (selectedReservation.isPermanent) {
        deleteUrl = `/api/parkingpass/permanent/${selectedReservation.id}`;
      }

      const deleteResponse = await fetch(deleteUrl, {
        method: "DELETE",
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      });

      if (!deleteResponse.ok) {
        const errorText = await deleteResponse.text();
        
        if (deleteResponse.status === 409 || errorText.includes('DataIntegrityViolation') || errorText.includes('constraint')) {
          throw new Error('Cannot delete reservation due to existing dependencies.');
        }
        
        if (deleteResponse.status === 404) {
          throw new Error('Reservation not found. It may have already been deleted.');
        }
        
        throw new Error(errorText || `Failed to delete reservation: ${deleteResponse.status}`);
      }

      const updatedSpaces = allSpaces.map((space) => {
        if (space.id === selectedReservation.space?.id) {
          return { ...space, status: "FREE" };
        }
        return space;
      });
      setAllSpaces(updatedSpaces);

      const updatedReservations = reservations.filter((r) => r.id !== selectedReservation.id);
      setReservations(updatedReservations);

      setTimeout(async () => {
        await fetchParkingSpaces();
        await fetchReservations();
      }, 500);

      setSelectedReservation(null);
      setSelectedSpace("");
      setStep("occupancy");

      const successMessage = selectedReservation.isPermanent 
        ? 'Permanent reservation deleted successfully!'
        : 'Reservation deleted successfully!';
      
      toast.success(successMessage);
      
    } catch (err) {
      console.error('Error deleting reservation:', err);
      
      let errorMessage = err.message;
      if (err.message.includes('DataIntegrityViolation') || err.message.includes('constraint')) {
        errorMessage = "Cannot delete reservation due to existing dependencies.";
      }
      
      toast.error(`Failed to delete reservation: ${errorMessage}`);
      
      setTimeout(async () => {
        await fetchParkingSpaces();
        await fetchReservations();
      }, 500);
    } finally {
      setDeletingReservationId(null);
    }
  };

  const handleCreatePermanentReservation = async () => {
    if (!selectedUser || !selectedSpace) {
      toast.warning('Please select a user and a parking space.');
      return;
    }

    setLoading(true);
    try {
      const subscriptionCheck = await fetch(`/api/subscriptions/check-active?userId=${selectedUser.id}`, {
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      });

      if (!subscriptionCheck.ok) {
        const errorText = await subscriptionCheck.text();
        throw new Error(`Failed to check user subscription: ${errorText}`);
      }

      const subscriptionData = await subscriptionCheck.json();

      if (!subscriptionData.hasActiveSubscription || !["PREMIUM", "ENTERPRISE"].includes(subscriptionData.subscription?.plan)) {
        toast.warning('User must have an active PREMIUM or ENTERPRISE subscription for permanent reservations');
        return;
      }

      const vehiclesResponse = await fetch(`/api/vehicles/user/${selectedUser.id}`, {
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      });

      if (!vehiclesResponse.ok) {
        const errorText = await vehiclesResponse.text();
        throw new Error(`Failed to fetch user vehicles: ${errorText}`);
      }

      const vehicles = await vehiclesResponse.json();

      if (vehicles.length === 0) {
        toast.warning('User has no vehicles registered. Please add a vehicle first.');
        return;
      }

      const vehicle = vehicles[0];

      const reservationData = {
        vehicleId: vehicle.id,
        zoneId: parking.id,
        spaceId: selectedSpace,
        validFrom: new Date().toISOString(),
        isPermanent: true,
      };

      const response = await fetch("/api/parkingpass/permanent", {
        method: "POST",
        headers: { 
          Authorization: `Bearer ${token}`, 
          "Content-Type": "application/json" 
        },
        body: JSON.stringify(reservationData),
      });

      if (!response.ok) {
        let errorMessage = "Failed to create permanent reservation";
        try {
          const errorData = await response.json();
          errorMessage = errorData.message || errorMessage;
          
          if (response.status === 409) {
            if (errorData.status === "SPACE_ALREADY_PERMANENT") {
              errorMessage = "This space already has a permanent reservation";
            } else if (errorData.status === "SPACE_HAS_ACTIVE_RESERVATION") {
              errorMessage = "Space has active reservations. Please delete them first or choose another space.";
            } else if (errorData.status === "SPACE_UNAVAILABLE") {
              errorMessage = "Space is not available. Please select a different space.";
            }
          }
        } catch (e) {
          errorMessage = response.statusText || errorMessage;
        }
        
        throw new Error(errorMessage);
      }

      const result = await response.json();
      
      toast.success('Permanent reservation created successfully!');
      
      setShowPermanentForm(false);
      setSelectedUser(null);
      setSelectedSpace("");
      
      await fetchReservations();
      await fetchParkingSpaces();
      
      setStep("occupancy");

    } catch (error) {
      console.error("Error creating permanent reservation:", error);
      
      if (error.message.includes("subscription")) {
        toast.error(`Subscription issue: ${error.message}`);
      } else if (error.message.includes("vehicle")) {
        toast.error(`Vehicle issue: ${error.message}`);
      } else if (error.message.includes("active reservations")) {
        toast.error(error.message);
        if (confirm("Would you like to view the existing reservations for this space?")) {
          handleSpaceSelect(selectedSpace);
        }
      } else {
        toast.error(error.message || 'Failed to create permanent reservation');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleBackToOccupancy = () => {
    setStep("occupancy");
    setSelectedReservation(null);
    setSelectedSpace("");
    setShowPermanentForm(false);
    setSelectedUser(null);
    setShowCalendar(false);
    setSelectedDate(null);
  };

  const handleUserSelect = (user) => {
    setSelectedUser(user);
    setShowUserModal(false);
  };

  const handleCalendarReservationSelect = (reservation) => {
    setSelectedReservation(reservation);
    setShowCalendar(false);
    setStep("reservation-details");
  };

  const handleDateSelect = (date) => {
    setSelectedDate(date);
  };

  const freeSpaces = allSpaces.filter((s) => s.status === "FREE").length;
  const occupiedSpaces = allSpaces.filter((s) => s.status === "OCCUPIED").length;
  const reservedSpaces = allSpaces.filter((s) => s.status === "RESERVED").length;
  const totalSpaces = allSpaces.length;
  const selectedSpaceData = allSpaces.find((s) => s.id === selectedSpace);

  return (
    <>
      <CustomConfirmDialog
        isVisible={showDeleteConfirm}
        title={alertTitle}
        message={alertMessage}
        onConfirm={handleDeleteConfirm}
        onCancel={() => {
          setShowDeleteConfirm(false);
          setSelectedReservation(null);
        }}
        confirmText="Yes, Continue"
        cancelText="Cancel"
      />

      <CustomConfirmDialog
        isVisible={showFinalDeleteConfirm}
        title={alertTitle}
        message={alertMessage}
        onConfirm={handleFinalDeleteConfirm}
        onCancel={() => {
          setShowFinalDeleteConfirm(false);
          setSelectedReservation(null);
          setDeletingReservationId(null);
        }}
        confirmText={selectedReservation?.isPermanent ? "Delete Permanent" : "Delete Reservation"}
        cancelText="Cancel"
      />

      <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-[10000] p-4">
        <div className="bg-white rounded-2xl max-w-6xl w-full max-h-[90vh] overflow-y-auto">
          <div className="sticky top-0 bg-white border-b border-gray-200 p-6 z-10">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3">
                {(step === "reservation-details" || showPermanentForm || showCalendar) && (
                  <button onClick={handleBackToOccupancy} className="p-2 hover:bg-gray-100 rounded-lg transition-colors">
                    <ArrowLeft className="h-5 w-5" />
                  </button>
                )}
                <div>
                  <h2 className="text-2xl font-bold text-gray-900">{parking.name}</h2>
                  <div className="flex items-center gap-2 text-sm text-gray-600 mt-1">
                    <MapPin className="h-4 w-4" />
                    <span>{parking.address}</span>
                  </div>
                </div>
              </div>
              <button onClick={onClose} className="p-2 hover:bg-gray-100 rounded-lg transition-colors">
                <X className="h-6 w-6" />
              </button>
            </div>
          </div>

          <div className="p-6 space-y-6">
            <div className="grid grid-cols-4 gap-4">
              <div className="bg-green-50 border border-green-200 rounded-lg p-4 text-center">
                <div className="text-3xl font-bold text-green-700">{freeSpaces}</div>
                <div className="text-sm text-green-600 mt-1">Available</div>
              </div>
              <div className="bg-red-50 border border-red-200 rounded-lg p-4 text-center">
                <div className="text-3xl font-bold text-red-700">{occupiedSpaces}</div>
                <div className="text-sm text-red-600 mt-1">Occupied</div>
              </div>
              <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-4 text-center">
                <div className="text-3xl font-bold text-yellow-700">{reservedSpaces}</div>
                <div className="text-sm text-yellow-600 mt-1">Reserved</div>
              </div>
              <div className="bg-blue-50 border border-blue-200 rounded-lg p-4 text-center">
                <div className="text-3xl font-bold text-blue-700">{totalSpaces}</div>
                <div className="text-sm text-blue-600 mt-1">Total Spots</div>
              </div>
            </div>

            {step === "occupancy" && !showPermanentForm && !showCalendar ? (
              <>
                <div className="flex justify-between items-center">
                  <h3 className="text-lg font-semibold text-gray-900">
                    Parking Spaces Overview
                    {selectedSpace && (
                      <span className="text-green-600 ml-2 text-base">
                        • Selected: {selectedSpaceData?.number}
                      </span>
                    )}
                  </h3>
                  <div className="flex gap-2">
                    <button
                      onClick={() => setShowCalendar(true)}
                      className="bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 rounded-lg font-semibold transition-colors flex items-center gap-2"
                    >
                      <CalendarIcon className="h-4 w-4" />
                      View Calendar
                    </button>
                    <button
                      onClick={() => setShowPermanentForm(true)}
                      className="bg-purple-600 hover:bg-purple-700 text-white px-4 py-2 rounded-lg font-semibold transition-colors flex items-center gap-2"
                    >
                      <Crown className="h-4 w-4" />
                      Create Permanent Reservation
                    </button>
                  </div>
                </div>

                <div className="border border-gray-200 rounded-lg p-4 bg-gray-50">
                  <ParkingSpaceSelector
                    spaces={allSpaces}
                    selectedSpace={selectedSpace}
                    onSpaceSelect={handleSpaceSelect}
                    reservations={reservations}
                  />
                </div>

                <div className="grid grid-cols-2 gap-4">
                  <div className="bg-gray-50 rounded-lg p-4">
                    <div className="flex items-center gap-2 mb-2">
                      <Clock className="h-5 w-5 text-gray-700" />
                      <h4 className="font-semibold text-gray-900">Opening Hours</h4>
                    </div>
                    <p className="text-sm text-gray-600">{parking.hours || "24 hours"}</p>
                  </div>

                  <div className="bg-gray-50 rounded-lg p-4">
                    <div className="flex items-center gap-2 mb-2">
                      <DollarSign className="h-5 w-5 text-gray-700" />
                      <h4 className="font-semibold text-gray-900">Pricing</h4>
                    </div>
                    <p className="text-sm text-gray-600">${parking.price}/hour</p>
                  </div>
                </div>

                <div className="flex gap-3">
                  <button
                    onClick={onClose}
                    className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                  >
                    Close
                  </button>
                </div>
              </>
            ) : showCalendar ? (
              <div className="space-y-6">
                <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
                  <div className="flex items-center gap-2 mb-2">
                    <CalendarIcon className="h-6 w-6 text-blue-600" />
                    <h3 className="text-xl font-bold text-blue-900">Reservation Calendar</h3>
                  </div>
                  <p className="text-blue-700">
                    View and delete reservations by date. Click on a date to see reservations for that day.
                  </p>
                </div>

                <ReservationCalendar
                  reservations={reservations}
                  onSelectReservation={handleCalendarReservationSelect}
                  selectedDate={selectedDate}
                  onDateChange={handleDateSelect}
                />

                <div className="flex gap-3">
                  <button
                    onClick={handleBackToOccupancy}
                    className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                  >
                    Back to Overview
                  </button>
                </div>
              </div>
            ) : showPermanentForm ? (
              <div className="space-y-6">
                <div className="bg-purple-50 border border-purple-200 rounded-lg p-4">
                  <div className="flex items-center gap-2 mb-2">
                    <Crown className="h-6 w-6 text-purple-600" />
                    <h3 className="text-xl font-bold text-purple-900">Create Permanent Reservation</h3>
                  </div>
                  <p className="text-purple-700">
                    Assign a permanent parking space to a user with PREMIUM or ENTERPRISE subscription.
                    <br />
                    <span className="text-sm text-purple-600 mt-1 block">
                      <Info className="h-4 w-4 inline mr-1" />
                      Note: Existing reservations for this space will be automatically deleted (admin override).
                    </span>
                  </p>
                </div>

                {selectedSpace && (
                  <div className="bg-blue-50 border border-blue-200 rounded-lg p-4">
                    <div className="flex justify-between items-center">
                      <div>
                        <h4 className="font-semibold text-blue-900 mb-1">Selected Parking Space</h4>
                        <p className="text-2xl font-bold text-blue-700">{selectedSpaceData?.number}</p>
                        <p className="text-sm text-blue-600 mt-1">
                          Status: <span className="font-bold">{selectedSpaceData?.status}</span>
                        </p>
                      </div>
                      <button
                        onClick={handleBackToOccupancy}
                        className="text-blue-600 hover:text-blue-800 text-sm font-medium"
                      >
                        Change Space
                      </button>
                    </div>
                  </div>
                )}

                <div className="bg-white border border-gray-200 rounded-lg p-4">
                  <h4 className="font-semibold text-gray-900 mb-3">Select User</h4>
                  {selectedUser ? (
                    <div className="flex items-center justify-between p-3 bg-green-50 border border-green-200 rounded-lg">
                      <div>
                        <h5 className="font-semibold text-gray-900">{selectedUser.name}</h5>
                        <p className="text-sm text-gray-600">{selectedUser.email}</p>
                        {selectedUser.subscription && (
                          <div className="flex items-center gap-1 mt-1">
                            <Crown className="h-4 w-4 text-yellow-500" />
                            <span className="text-xs text-yellow-600 font-medium">
                              {selectedUser.subscription.plan} Subscription
                              {selectedUser.hasActiveSubscription && " (Active)"}
                            </span>
                          </div>
                        )}
                      </div>
                      <button onClick={() => setSelectedUser(null)} className="text-red-600 hover:text-red-800">
                        Change
                      </button>
                    </div>
                  ) : (
                    <button
                      onClick={() => setShowUserModal(true)}
                      className="w-full p-4 border-2 border-dashed border-gray-300 rounded-lg hover:border-gray-400 transition-colors flex items-center justify-center gap-2"
                    >
                      <Users className="h-5 w-5" />
                      <span>Select User</span>
                    </button>
                  )}
                </div>

                {selectedSpace && selectedUser && (
                  <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-4">
                    <div className="flex items-start gap-2">
                      <AlertCircle className="h-5 w-5 text-yellow-600 mt-0.5" />
                      <div>
                        <h4 className="font-semibold text-yellow-800">Important Information</h4>
                        <p className="text-sm text-yellow-700 mt-1">
                          1. This will create a <span className="font-bold">permanent reservation</span> that overrides any existing reservations.
                          <br />
                          2. The space will be marked as <span className="font-bold">RESERVED</span> permanently.
                          <br />
                          3. User must maintain their PREMIUM/ENTERPRISE subscription.
                        </p>
                      </div>
                    </div>
                  </div>
                )}

                <div className="flex gap-3">
                  <button
                    onClick={handleBackToOccupancy}
                    className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                  >
                    Cancel
                  </button>
                  <button
                    onClick={handleCreatePermanentReservation}
                    disabled={!selectedUser || !selectedSpace || loading}
                    className="flex-1 bg-purple-600 hover:bg-purple-700 text-white py-3 rounded-lg font-semibold disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
                  >
                    <Crown className="h-5 w-5" />
                    {loading ? "Creating..." : "Create Permanent Reservation"}
                  </button>
                </div>
              </div>
            ) : step === "reservation-details" && selectedReservation ? (
              <div className="space-y-6">
                <div className={`border rounded-lg p-4 ${
                  selectedReservation.isPermanent ? "bg-purple-50 border-purple-200" : "bg-yellow-50 border-yellow-200"
                }`}>
                  <div className="flex items-center gap-2 mb-1">
                    <h4 className="font-semibold text-gray-900">Reserved Spot</h4>
                    {selectedReservation.isPermanent && (
                      <div className="flex items-center gap-1 bg-purple-100 text-purple-800 px-2 py-1 rounded-full text-xs font-medium">
                        <Crown className="h-3 w-3" />
                        Permanent
                      </div>
                    )}
                  </div>
                  <p className="text-2xl font-bold text-gray-900">{selectedReservation.space?.number}</p>
                </div>

                <div className="bg-white border border-gray-200 rounded-lg p-4">
                  <h4 className="font-semibold text-gray-900 mb-3 flex items-center gap-2">
                    <Car className="h-5 w-5" />
                    Vehicle Information
                  </h4>
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Make</label>
                      <p className="text-lg font-semibold text-gray-900">{selectedReservation.vehicle?.make}</p>
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Model</label>
                      <p className="text-lg font-semibold text-gray-900">{selectedReservation.vehicle?.model}</p>
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-600">License Plate</label>
                      <p className="text-lg font-semibold text-gray-900">{selectedReservation.vehicle?.licensePlate}</p>
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Color</label>
                      <p className="text-lg font-semibold text-gray-900">{selectedReservation.vehicle?.color || "N/A"}</p>
                    </div>
                  </div>
                </div>

                <div className="bg-white border border-gray-200 rounded-lg p-4">
                  <h4 className="font-semibold text-gray-900 mb-3 flex items-center gap-2">
                    <CalendarIcon className="h-5 w-5" />
                    Reservation Details
                  </h4>
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Valid From</label>
                      <p className="text-sm font-semibold text-gray-900">
                        {new Date(selectedReservation.validFrom).toLocaleString()}
                      </p>
                    </div>
                    {selectedReservation.validUntil && (
                      <div>
                        <label className="block text-sm font-medium text-gray-600">Valid Until</label>
                        <p className="text-sm font-semibold text-gray-900">
                          {new Date(selectedReservation.validUntil).toLocaleString()}
                        </p>
                      </div>
                    )}
                    {selectedReservation.isPermanent && (
                      <div className="col-span-2">
                        <label className="block text-sm font-medium text-gray-600">Status</label>
                        <p className="text-sm font-semibold text-purple-600">Active until subscription ends</p>
                      </div>
                    )}
                  </div>
                </div>

                <div className="bg-white border border-gray-200 rounded-lg p-4">
                  <h4 className="font-semibold text-gray-900 mb-3 flex items-center gap-2">
                    <User className="h-5 w-5" />
                    Reserved By
                  </h4>
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Name</label>
                      <p className="text-sm font-semibold text-gray-900">{selectedReservation.issuedBy?.name}</p>
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-600">Email</label>
                      <p className="text-sm font-semibold text-gray-900">{selectedReservation.issuedBy?.email}</p>
                    </div>
                  </div>
                </div>

                <div className="flex gap-3">
                  <button
                    onClick={handleBackToOccupancy}
                    className="flex-1 bg-gray-200 hover:bg-gray-300 text-gray-700 py-3 rounded-lg font-semibold transition-colors"
                  >
                    Back to Overview
                  </button>
                  <button
                    onClick={() => handleDeleteReservationClick(selectedReservation)}
                    disabled={deletingReservationId === selectedReservation.id}
                    className="flex-1 bg-red-600 hover:bg-red-700 text-white py-3 rounded-lg font-semibold disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
                  >
                    {deletingReservationId === selectedReservation.id ? (
                      <>
                        <div className="h-5 w-5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                        Checking...
                      </>
                    ) : (
                      <>
                        <Trash2 className="h-5 w-5" />
                        {selectedReservation.isPermanent ? "Delete Permanent" : "Delete Reservation"}
                      </>
                    )}
                  </button>
                </div>
              </div>
            ) : null}
          </div>
        </div>
      </div>

      <UserSelectionModal
        isOpen={showUserModal}
        onClose={() => setShowUserModal(false)}
        onUserSelect={handleUserSelect}
        token={token}
      />
    </>
  );
}