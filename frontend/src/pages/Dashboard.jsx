import { useEffect, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import { useAuth } from "../hooks/useAuth";
import Navbar from "../components/ui/Navbar";
import { Car, Calendar, MapPin, Shield, AlertCircle, Clock } from "lucide-react";
import ParkingModal from "../components/ParkingModal";
import ParkingInfoPopup from "../components/ParkingInfoPopup";
import RoleRoute from "../auth/RoleRoute";
import { trace } from '@opentelemetry/api';
import logger from '../observability/logger';

function DashboardContent() {
  const mapRef = useRef(null);
  const [selectedParking, setSelectedParking] = useState(null);
  const [showModal, setShowModal] = useState(false);
  const [parkingLots, setParkingLots] = useState([]);
  const [loading, setLoading] = useState(true);
  const { isAdmin, isSecurity, token } = useAuth();

  const didLog = useRef(false);

  useEffect(() => {
    if (didLog.current) return;
    didLog.current = true;

    logger.logUserAction('dashboard_viewed', {
      'user.role': isAdmin() ? 'admin' : isSecurity() ? 'security' : 'registered',
    });
  }, []);

  const calculateAvailableSpaces = (zone, spaces = []) => {
    if (!spaces || spaces.length === 0) {
      return Math.floor((zone.capacity || 0) * 0.3);
    }
    
    const freeSpaces = spaces.filter(space => 
      space.status === 'FREE'
    ).length;
    
    return freeSpaces;
  };

  const calculateTotalSpaces = (zone, spaces = []) => {
    if (spaces && spaces.length > 0) {
      return spaces.length;
    }
    return zone.capacity || 0;
  };

  const generateSpotsFromSpaces = (spaces) => {
    if (!spaces || spaces.length === 0) return [];
    
    return spaces.map((space, index) => ({
      id: space.id || index + 1,
      number: space.number || `Space ${index + 1}`,
      status: mapStatusToFrontend(space.status),
      floor: 0,
      reservationTime: space.reservationTime,
      isReserved: space.status === 'RESERVED',
      isOccupied: space.status === 'OCCUPIED', 
      reservation: space.reservation
    }));
  };

  const mapStatusToFrontend = (backendStatus) => {
    switch (backendStatus) {
      case 'FREE':
        return 'available';
      case 'OCCUPIED':
        return 'occupied'; 
      case 'RESERVED':
        return 'reserved';
      default:
        return 'available';
    }
  };

  const generatePermanentSpots = (count) => {
    const spots = [];
    for (let i = 1; i <= count; i++) {
      spots.push({
        id: 1000 + i,
        number: `P${i}`,
        status: Math.random() > 0.3 ? "occupied" : "available",
        floor: 0,
      });
    }
    return spots;
  };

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

  const getNextOpeningTime = (zone) => {
    if (!zone.openTime || !zone.closeTime) return null;
    
    const now = new Date();
    const currentTime = now.getHours() * 60 + now.getMinutes();
    const [openHour, openMinute] = zone.openTime.split(':').map(Number);
    const openTimeInMinutes = openHour * 60 + openMinute;
    
    if (currentTime < openTimeInMinutes) {
      return `${zone.openTime} today`;
    } else {
      const tomorrow = new Date(now);
      tomorrow.setDate(tomorrow.getDate() + 1);
      return `${zone.openTime} tomorrow`;
    }
  };

  const isDateToday = (dateString) => {
    const date = new Date(dateString);
    const today = new Date();
    return date.getDate() === today.getDate() &&
           date.getMonth() === today.getMonth() &&
           date.getFullYear() === today.getFullYear();
  };

  const isReservationActiveNow = (validFrom, validUntil) => {
    const now = new Date();
    const from = new Date(validFrom);
    const until = new Date(validUntil);
    return now >= from && now <= until;
  };

  useEffect(() => {
    const fetchData = async () => {
      try {
        const zonesResponse = await fetch('/api/parkingzone', {
          method: 'GET',
          headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${token}`,
          },
        });
  
        if (!zonesResponse.ok) {
          throw new Error(`Failed to fetch parking zones: ${zonesResponse.status}`);
        }
  
        const zonesData = await zonesResponse.json();
        console.log('Parking zones:', zonesData);
        
        let userReservations = [];
        try {
          const passesResponse = await fetch('/api/parkingpass', {
            method: 'GET',
            headers: {
              'Content-Type': 'application/json',
              'Authorization': `Bearer ${token}`,
            },
          });
          
          if (passesResponse.ok) {
            userReservations = await passesResponse.json();
            console.log('User reservations:', userReservations);
          }
        } catch (passError) {
          console.log('Could not fetch reservations:', passError);
        }
        
        const transformedData = zonesData.map(zone => {
          const isOpen = isParkingOpen(zone);
          const nextOpening = isOpen ? null : getNextOpeningTime(zone);
          
          const zoneReservations = userReservations.filter(pass => 
            pass.zone && pass.zone.id === zone.id
          );
          
          const updatedSpaces = zone.spaces ? zone.spaces.map(space => {
            const spaceReservation = zoneReservations.find(pass => 
              pass.space && pass.space.id === space.id
            );
            
            let finalStatus = space.status; 
            
            if (spaceReservation && space.status === 'FREE') {
              const reservationDate = new Date(spaceReservation.validFrom);
              const reservationEnd = new Date(spaceReservation.validUntil);
              const now = new Date();
              
              const isReservationToday = isDateToday(spaceReservation.validFrom);
              
              if (isReservationToday) {
                if (now >= reservationDate && now <= reservationEnd) {
                  finalStatus = 'OCCUPIED';
                } else if (now < reservationDate) {
                  finalStatus = 'RESERVED';
                }
              }
            }
            
            return {
              ...space,
              status: finalStatus,
              reservation: spaceReservation ? {
                date: spaceReservation.validFrom,
                isToday: isDateToday(spaceReservation.validFrom),
                isFuture: new Date(spaceReservation.validFrom) > new Date(),
                isActiveNow: spaceReservation.validFrom && spaceReservation.validUntil 
                  ? isReservationActiveNow(spaceReservation.validFrom, spaceReservation.validUntil)
                  : false
              } : null
            };
          }) : [];
          
          const availableNow = calculateAvailableSpaces(zone, updatedSpaces);
          
          const totalSpaces = calculateTotalSpaces(zone, updatedSpaces);
          
          const occupiedCount = updatedSpaces.filter(s => s.status === 'OCCUPIED').length;
          const reservedCount = updatedSpaces.filter(s => s.status === 'RESERVED').length;
          const freeCount = updatedSpaces.filter(s => s.status === 'FREE').length;
          
          console.log(`Zone ${zone.id} Status Counts:`, {
            total: totalSpaces,
            free: freeCount,
            occupied: occupiedCount,
            reserved: reservedCount,
            calculatedAvailable: availableNow
          });
          
          return {
            id: zone.id,
            lat: zone.latitude || 38.7223 + (Math.random() * 0.1 - 0.05),
            lng: zone.longitude || -9.1393 + (Math.random() * 0.1 - 0.05),
            name: zone.name,
            address: zone.location,
            available: availableNow,
            total: totalSpaces,
            price: zone.hourlyRate || 0,
            hours: zone.openTime && zone.closeTime 
              ? `${zone.openTime} - ${zone.closeTime}` 
              : "24 horas",
            openTime: zone.openTime,
            closeTime: zone.closeTime,
            totalFloors: 1,
            spots: generateSpotsFromSpaces(updatedSpaces),
            permanentSpots: generatePermanentSpots(5),
            isOpen: isOpen,
            nextOpening: nextOpening,
            rawData: zone,
            reservations: zoneReservations,
            spaces: updatedSpaces,
            metadata: {
              capacity: totalSpaces,
              availableToday: availableNow,
              occupiedCount: occupiedCount,
              reservedCount: reservedCount,
              freeCount: freeCount
            }
          };
        });
        
        setParkingLots(transformedData);
        setLoading(false);
      } catch (error) {
        console.error('Error fetching data:', error);
        setLoading(false);
      }
    };
  
    if (token) {
      fetchData();
    }
  }, [token]);

  const openParkingLots = parkingLots.filter(parking => parking.isOpen);
  const closedParkingLots = parkingLots.filter(parking => !parking.isOpen);

  useEffect(() => {
    const urlParams = new URLSearchParams(window.location.search);
    const parkId = urlParams.get('parkId');
    
    if (parkId && parkingLots.length > 0) {
      const selectedPark = parkingLots.find(park => park.id.toString() === parkId);
      if (selectedPark) {
        setSelectedParking(selectedPark);
        setShowModal(true);
        
        const newUrl = window.location.pathname;
        window.history.replaceState({}, '', newUrl);
      }
    }
  }, [parkingLots]);

  const navigateToParking = (parking) => {
    const span = trace.getTracer('dashboard').startSpan('navigate_to_parking');
    span.setAttribute('parking.id', parking.id);
    span.setAttribute('parking.name', parking.name);
    
    logger.logUserAction('parking_navigation_started', {
      'parking.id': parking.id,
      'parking.name': parking.name,
    });

    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (position) => {
          const userLat = position.coords.latitude;
          const userLng = position.coords.longitude;
          const googleMapsUrl = `https://www.google.com/maps/dir/${userLat},${userLng}/${parking.lat},${parking.lng}`;
          
          logger.logUserAction('parking_navigation_success', {
            'parking.id': parking.id,
          });
          
          span.end();
          window.open(googleMapsUrl, "_blank");
        },
        (error) => {
          logger.logError(error, {
            'parking.id': parking.id,
            'error.context': 'geolocation_failed',
          });
          span.end();
          
          const googleMapsUrl = `https://www.google.com/maps/search/?api=1&query=${parking.lat},${parking.lng}`;
          window.open(googleMapsUrl, "_blank");
        }
      );
    } else {
      span.end();
    }
  };

  useEffect(() => {
    if (window.location.hash === '#map') {
      const timer = setTimeout(() => {
        const mapElement = document.getElementById('parking-map');
        if (mapElement) {
          mapElement.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
        window.history.replaceState(null, '', window.location.pathname);
      }, 300);
      return () => clearTimeout(timer);
    }
  }, []);

  useEffect(() => {
    if (!document.querySelector('link[href*="leaflet.css"]')) {
      const link = document.createElement("link");
      link.rel = "stylesheet";
      link.href = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css";
      link.integrity = "sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=";
      link.crossOrigin = "";
      document.head.appendChild(link);
    }

    const initializeMap = () => {
      if (!mapRef.current || mapRef.current._leaflet_id || parkingLots.length === 0) return;

      const L = window.L;
      
      const defaultCenter = [38.7223, -9.1393];
      const initialZoom = 10;

      const map = L.map(mapRef.current).setView(defaultCenter, initialZoom);

      L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
        attribution:
          '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
        maxZoom: 19,
      }).addTo(map);

      const markerBounds = [];
      
      openParkingLots.forEach((parking) => {
        const availabilityPercent = (parking.available / parking.total) * 100;
        let markerColor = "green";
        if (availabilityPercent < 20) markerColor = "red";
        else if (availabilityPercent < 50) markerColor = "orange";

        const customIcon = L.divIcon({
          className: "custom-marker",
          html: `<div style="background-color: ${markerColor}; width: 30px; height: 30px; border-radius: 50%; border: 3px solid white; box-shadow: 0 2px 5px rgba(0,0,0,0.3);"></div>`,
          iconSize: [30, 30],
          iconAnchor: [15, 15],
        });

        const marker = L.marker([parking.lat, parking.lng], { icon: customIcon }).addTo(map);
        markerBounds.push([parking.lat, parking.lng]);

        const popupDiv = document.createElement("div");
        const root = createRoot(popupDiv);

        root.render(
          <ParkingInfoPopup
            parking={parking}
            onNavigate={() => navigateToParking(parking)}
            onViewOccupancy={() => {
              setSelectedParking(parking);
              setShowModal(true);
            }}
          />
        );

        marker.bindPopup(popupDiv, {
          maxWidth: 300,
          className: "custom-popup",
        });
      });

      closedParkingLots.forEach((parking) => {
        const customIcon = L.divIcon({
          className: "custom-marker-closed",
          html: `<div style="background-color: gray; width: 25px; height: 25px; border-radius: 50%; border: 3px solid white; box-shadow: 0 2px 5px rgba(0,0,0,0.3); opacity: 0.6;"></div>`,
          iconSize: [25, 25],
          iconAnchor: [12.5, 12.5],
        });

        const marker = L.marker([parking.lat, parking.lng], { icon: customIcon }).addTo(map);
        markerBounds.push([parking.lat, parking.lng]);

        const popupDiv = document.createElement("div");
        const root = createRoot(popupDiv);

        root.render(
          <div className="p-3">
            <h3 className="font-semibold text-gray-900">{parking.name}</h3>
            <p className="text-sm text-gray-600 mt-1">{parking.address}</p>
            <div className="flex items-center gap-2 mt-2 text-orange-600">
              <AlertCircle className="h-4 w-4" />
              <span className="text-sm font-medium">Currently Closed</span>
            </div>
            {parking.nextOpening && (
              <p className="text-xs text-gray-500 mt-1">
                Opens at {parking.nextOpening}
              </p>
            )}
            <p className="text-xs text-gray-500 mt-2">
              Operating hours: {parking.hours}
            </p>
          </div>
        );

        marker.bindPopup(popupDiv, {
          maxWidth: 300,
          className: "custom-popup",
        });
      });

      if (markerBounds.length > 0) {
        try {
          const bounds = L.latLngBounds(markerBounds);
          map.fitBounds(bounds.pad(0.2), { maxZoom: 14, animate: true });
        } catch (err) {
          console.warn('fitBounds failed, keeping default view', err);
        }
      }

      if (navigator.geolocation) {
        navigator.geolocation.getCurrentPosition(
          (position) => {
            const userLat = position.coords.latitude;
            const userLng = position.coords.longitude;
            L.marker([userLat, userLng], {
              icon: L.divIcon({
                className: "user-marker",
                html: '<div style="background-color: #3b82f6; width: 20px; height: 20px; border-radius: 50%; border: 3px solid white; box-shadow: 0 2px 5px rgba(0,0,0,0.3);"></div>',
                iconSize: [20, 20],
                iconAnchor: [10, 10],
              }),
            })
              .addTo(map)
              .bindPopup("Your location");
          },
          () => {
            console.log("Unable to get your location");
          }
        );
      }
    };

    if (!window.L) {
      const script = document.createElement("script");
      script.src = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js";
      script.integrity = "sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=";
      script.crossOrigin = "";
      script.onload = initializeMap;
      document.head.appendChild(script);
    } else {
      initializeMap();
    }

    return () => {
      if (mapRef.current && mapRef.current._leaflet_id) {
        mapRef.current._leaflet_id = null;
      }
    };
  }, [parkingLots, openParkingLots, closedParkingLots]);

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      <Navbar />

      <main className="p-4 sm:p-6 lg:p-8">
        <div className="max-w-7xl mx-auto space-y-6 sm:space-y-8">
          {(isAdmin() || isSecurity()) && (
            <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-4">
              <div className="flex items-center gap-3">
                <Shield className="h-5 w-5 text-yellow-600" />
                <div>
                  <h3 className="text-sm font-medium text-yellow-800">
                    {isAdmin() ? 'Administrator Access' : 'Security Access'}
                  </h3>
                  <p className="text-sm text-yellow-700 mt-1">
                    {isAdmin() 
                      ? 'You have full administrative privileges.' 
                      : 'You have security monitoring access.'}
                  </p>
                </div>
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 sm:gap-6 lg:gap-8">
            <a href="/cars" className="group" onClick={() => {
                logger.logClick('my-cars-card', 'navigation-card');
                logger.logFeatureUsage('my_cars_access');
              }}>
              <div className="bg-white rounded-2xl overflow-hidden shadow-lg hover:shadow-2xl transition-all duration-300 transform hover:-translate-y-1">
                <div className="relative h-48 sm:h-56 lg:h-64">
                  <img
                    src="/cars.jpg"
                    alt="Manage your registered vehicles"
                    className="object-cover w-full h-full group-hover:scale-105 transition-transform duration-300"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-black/70 via-black/30 to-transparent" />
                  <div className="absolute bottom-4 sm:bottom-6 left-4 sm:left-6 right-4 sm:right-6">
                    <div className="flex items-center gap-2 mb-2">
                      <Car className="h-5 w-5 sm:h-6 sm:w-6 text-white" />
                    </div>
                    <h2 className="text-2xl sm:text-3xl font-bold text-white">
                      My cars
                    </h2>
                    <p className="text-sm text-gray-200 mt-1">
                      Manage your vehicles
                    </p>
                  </div>
                </div>
              </div>
            </a>

            <a href="/reservations" className="group" onClick={() => {
                logger.logClick('my-reservations-card', 'navigation-card');
                logger.logFeatureUsage('my_reservations_access');
              }}>
              <div className="bg-white rounded-2xl overflow-hidden shadow-lg hover:shadow-2xl transition-all duration-300 transform hover:-translate-y-1">
                <div className="relative h-48 sm:h-56 lg:h-64">
                  <img
                    src="/reservations.jpg"
                    alt="View and manage your parking reservations"
                    className="object-cover w-full h-full group-hover:scale-105 transition-transform duration-300"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-black/70 via-black/30 to-transparent" />
                  <div className="absolute bottom-4 sm:bottom-6 left-4 sm:left-6 right-4 sm:right-6">
                    <div className="flex items-center gap-2 mb-2">
                      <Calendar className="h-5 w-5 sm:h-6 sm:w-6 text-white" />
                    </div>
                    <h2 className="text-2xl sm:text-3xl font-bold text-white">
                      My reservations
                    </h2>
                    <p className="text-sm text-gray-200 mt-1">
                      View upcoming bookings
                    </p>
                  </div>
                </div>
              </div>
            </a>
          </div>

          <div id="parking-map" className="bg-white rounded-2xl overflow-hidden shadow-lg scroll-mt-20">
            <div className="p-4 sm:p-6 border-b border-gray-200">
              <div className="flex items-center gap-3 mb-2">
                <MapPin className="h-6 w-6 sm:h-7 sm:w-7 text-black" />
                <h2 className="text-2xl sm:text-3xl font-bold text-black">
                  Parking areas
                </h2>
              </div>
              <p className="text-sm sm:text-base text-gray-600">
                Find available parking lots near you
                {openParkingLots.length > 0 && (
                  <span className="text-green-600 font-medium ml-1">
                    ({openParkingLots.length} open now)
                  </span>
                )}
                {closedParkingLots.length > 0 && (
                  <span className="text-orange-600 font-medium ml-2">
                    ({closedParkingLots.length} closed)
                  </span>
                )}
              </p>
            </div>
            {loading ? (
              <div className="w-full h-[300px] sm:h-[400px] lg:h-[500px] flex items-center justify-center">
                <div className="text-gray-500">Loading parking zones...</div>
              </div>
            ) : parkingLots.length === 0 ? (
              <div className="w-full h-[300px] sm:h-[400px] lg:h-[500px] flex items-center justify-center">
                <div className="text-center">
                  <p className="text-gray-500 text-lg">No parking zones available</p>
                  {isAdmin() && (
                    <a href="/ad/create" className="text-blue-600 hover:underline mt-2 inline-block">
                      Create your first parking zone
                    </a>
                  )}
                </div>
              </div>
            ) : (
              <div
                ref={mapRef}
                className="w-full h-[300px] sm:h-[400px] lg:h-[500px] relative z-0"
                role="application"
                aria-label="Interactive map showing parking locations"
              />
            )}
          </div>

          {closedParkingLots.length > 0 && (
            <div className="bg-orange-50 border border-orange-200 rounded-2xl p-6">
              <div className="flex items-center gap-3 mb-4">
                <AlertCircle className="h-6 w-6 text-orange-600" />
                <h3 className="text-lg font-semibold text-orange-800">
                  Currently Closed Parking Lots
                </h3>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {closedParkingLots.map((parking) => (
                  <div key={parking.id} className="bg-white rounded-lg p-4 border border-orange-100">
                    <h4 className="font-medium text-gray-900">{parking.name}</h4>
                    <p className="text-sm text-gray-600 mt-1">{parking.address}</p>
                    <div className="flex items-center gap-2 mt-2">
                      <Clock className="h-4 w-4 text-orange-600" />
                      <span className="text-sm text-orange-700">
                        Opens at {parking.nextOpening}
                      </span>
                    </div>
                    <p className="text-xs text-gray-500 mt-2">
                      Hours: {parking.hours}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {isAdmin() && (
            <div className="bg-white rounded-2xl overflow-hidden shadow-lg mt-6">
              <div className="p-4 sm:p-6 border-b border-gray-200">
                <div className="flex items-center gap-3 mb-2">
                  <Shield className="h-6 w-6 sm:h-7 sm:w-7 text-red-600" />
                  <h2 className="text-2xl sm:text-3xl font-bold text-black">
                    Admin Panel
                  </h2>
                </div>
                <p className="text-sm sm:text-base text-gray-600">
                  Quick access to administrative functions
                </p>
              </div>
              <div className="p-4 sm:p-6 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                <a
                  href="/ad"
                  className="bg-red-50 border border-red-200 rounded-lg p-4 hover:bg-red-100 transition-colors"
                >
                  <h3 className="font-semibold text-red-800">Admin Home</h3>
                  <p className="text-sm text-red-600 mt-1">System overview</p>
                </a>
                <a
                  href="/ad/stats"
                  className="bg-blue-50 border border-blue-200 rounded-lg p-4 hover:bg-blue-100 transition-colors"
                >
                  <h3 className="font-semibold text-blue-800">Statistics</h3>
                  <p className="text-sm text-blue-600 mt-1">View usage stats</p>
                </a>
                <a
                  href="/ad/create"
                  className="bg-green-50 border border-green-200 rounded-lg p-4 hover:bg-green-100 transition-colors"
                >
                  <h3 className="font-semibold text-green-800">Create Park</h3>
                  <p className="text-sm text-green-600 mt-1">Add new parking</p>
                </a>
                <a
                  href="/ad/gate"
                  className="bg-purple-50 border border-purple-200 rounded-lg p-4 hover:bg-purple-100 transition-colors"
                >
                  <h3 className="font-semibold text-purple-800">Gate Control</h3>
                  <p className="text-sm text-purple-600 mt-1">Manage access</p>
                </a>
              </div>
            </div>
          )}
        </div>
      </main>

      {showModal && selectedParking && (
        <ParkingModal
          parking={selectedParking}
          onClose={() => setShowModal(false)}
        />
      )}
    </div>
  );
}

export default function Dashboard() {
  return (
    <RoleRoute requiredRoles={['registered', 'security', 'admin']}>
      <DashboardContent />
    </RoleRoute>
  );
}