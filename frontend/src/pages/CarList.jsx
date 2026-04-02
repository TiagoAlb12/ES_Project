import { useState, useEffect, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import Navbar from '../components/ui/Navbar';
import RoleRoute from "../auth/RoleRoute";
import { useAuth } from "../hooks/useAuth";

const CarListContent = () => {
  const [cars, setCars] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [currentImageIndex, setCurrentImageIndex] = useState({});
  const [currentCarIndex, setCurrentCarIndex] = useState(0);
  const [currentUser, setCurrentUser] = useState(null); 

  const { user: keycloakUser, token } = useAuth(); 
  const navigate = useNavigate();
  const location = useLocation();
  const searchParams = new URLSearchParams(location.search);
  const searchTerm = searchParams.get('search') || '';
  useEffect(() => {
    const fetchCurrentUser = async () => {
      if (!token) return;
      
      try {
        const response = await fetch('/api/users/me', {
          headers: {
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json',
          },
        });

        if (!response.ok) {
          throw new Error(`Failed to fetch user: ${response.status}`);
        }

        const userData = await response.json();
        console.log(userData)

        setCurrentUser(userData);
      } catch (err) {
        console.error('Error fetching current user:', err);
        setError('Error loading user data: ' + err.message);
      }
    };

    fetchCurrentUser();
  }, [token]);

  const fetchUserAndCars = useCallback(async () => {
    if (!currentUser?.id || !token) {
      setLoading(false);
      return;
    }

    try {
      setLoading(true);
      setError('');

      console.log('Fetching vehicles for user:', currentUser.id);
      
      const carsResponse = await fetch(`/api/vehicles/user/${currentUser.id}`, {
        headers: { 
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json'
        },
      });

      if (!carsResponse.ok) {
        throw new Error(`Failed to fetch vehicles: ${carsResponse.status}`);
      }

      const carsData = await carsResponse.json();
      console.log('Cars data:', carsData);
      setCars(Array.isArray(carsData) ? carsData : []);
    } catch (err) {
      console.error('Error fetching cars:', err);
      setError(err.message);
      setCars([]);
    } finally {
      setLoading(false);
    }
  }, [currentUser?.id, token]); 


  useEffect(() => {
    let isMounted = true;
    let abortController = new AbortController();

    const fetchData = async () => {
      if (!currentUser?.id || !token) {
        if (isMounted) setLoading(false);
        return;
      }

      try {
        if (isMounted) setLoading(true);
        
        const carsResponse = await fetch(`/api/vehicles/user/${currentUser.id}`, {
          headers: { 
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json'
          },
          signal: abortController.signal
        });

        if (!carsResponse.ok) {
          throw new Error(`Failed to fetch vehicles: ${carsResponse.status}`);
        }

        const carsData = await carsResponse.json();
        
        if (isMounted) {
          setCars(Array.isArray(carsData) ? carsData : []);
          setLoading(false);
        }
      } catch (err) {
        if (err.name !== 'AbortError' && isMounted) {
          console.error('Error fetching cars:', err);
          setError(err.message);
          setCars([]);
          setLoading(false);
        }
      }
    };

    const timeoutId = setTimeout(() => {
      fetchData();
    }, 100);

    return () => {
      isMounted = false;
      abortController.abort();
      clearTimeout(timeoutId);
    };
  }, [currentUser?.id, token]); 

  if (loading && !currentUser) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center min-h-[calc(100vh-100px)]">
          <p className="text-xl">Loading user data...</p>
        </div>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center min-h-[calc(100vh-100px)]">
          <p className="text-xl">Loading cars...</p>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center min-h-[calc(100vh-100px)]">
          <div className="text-center">
            <p className="text-xl text-red-600 mb-4">Error: {error}</p>
            <button
              onClick={() => window.location.reload()}
              className="bg-black text-white px-6 py-3 rounded-3xl font-medium hover:bg-gray-800 transition-colors"
            >
              Retry
            </button>
          </div>
        </div>
      </div>
    );
  }

  const filteredCars = Array.isArray(cars) ? cars.filter(car =>
    car.make?.toLowerCase().includes(searchTerm.toLowerCase()) ||
    car.model?.toLowerCase().includes(searchTerm.toLowerCase()) ||
    car.licensePlate?.toLowerCase().includes(searchTerm.toLowerCase())
  ) : [];

  const handleDeleteCar = async (id) => {
    try {
      const response = await fetch(`/api/vehicles/${id}`, {
        method: 'DELETE',
        headers: { 
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json'
        },
      });
      if (!response.ok) throw new Error('Failed to delete car');
      setCars(cars.filter(car => car.id !== id));
      if (currentCarIndex >= filteredCars.length - 1) {
        setCurrentCarIndex(Math.max(0, filteredCars.length - 2));
      }
    } catch (err) {
      setError('Error deleting car: ' + err.message);
    }
  };

  const handleNextImage = (carId, totalImages) => {
    setCurrentImageIndex(prev => ({
      ...prev,
      [carId]: ((prev[carId] || 0) + 1) % totalImages
    }));
  };

  const handlePrevImage = (carId, totalImages) => {
    setCurrentImageIndex(prev => ({
      ...prev,
      [carId]: ((prev[carId] || 0) - 1 + totalImages) % totalImages
    }));
  };

  const handleNextCar = () => setCurrentCarIndex((prev) => (prev + 1) % filteredCars.length);
  const handlePrevCar = () => setCurrentCarIndex((prev) => (prev - 1 + filteredCars.length) % filteredCars.length);

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      <Navbar />
      <main className="px-4 sm:px-6 lg:px-8 py-12 flex flex-col items-center justify-center min-h-[calc(100vh-100px)] gap-8">
        {searchTerm && (
          <div className="text-center">
            <p className="text-lg text-gray-600">
              {filteredCars.length === 0 
                ? `No cars found for "${searchTerm}"`
                : `Found ${filteredCars.length} car${filteredCars.length !== 1 ? 's' : ''} for "${searchTerm}"`
              }
            </p>
          </div>
        )}

        {filteredCars.length === 0 ? (
          <div className="text-center">
            <p className="text-2xl text-gray-600 mb-4">
              {cars.length === 0 ? 'No cars available' : 'No cars found matching your search'}
            </p>
            {cars.length === 0 && (
              <button
                onClick={() => navigate('/car-form')}
                className="bg-black text-white px-6 py-3 rounded-3xl font-medium hover:bg-gray-800 transition-colors"
              >
                Add Your First Car
              </button>
            )}
          </div>
        ) : (
          <div className="relative w-full max-w-6xl flex items-center justify-center">
            {filteredCars.length > 1 && (
              <button
                className="absolute -left-24 bg-black text-white w-[70px] h-[70px] rounded-full text-3xl z-10 flex items-center justify-center shadow-lg hover:bg-gray-800 hover:scale-110 transition-all"
                onClick={handlePrevCar}
              >
                ←
              </button>
            )}

            <div className="overflow-hidden w-full">
              <div
                className="flex transition-transform duration-500 ease-in-out"
                style={{ transform: `translateX(-${currentCarIndex * 100}%)` }}
              >
                {filteredCars.map((car) => {
                  const currentIndex = currentImageIndex[car.id] || 0;
                  const images = car.images?.length
                    ? car.images.map(img => img.startsWith('/uploads') ? img : `/uploads/${img}`)
                    : ['/placeholder.svg'];

                  return (
                    <div key={car.id} className="min-w-full bg-white rounded-3xl p-8 grid grid-cols-2 gap-8 shadow-md">
                      <div className="flex flex-col justify-center">
                        <h2 className="text-5xl font-bold mb-2">
                          {[car.make, car.model].filter(Boolean).join(' ') || 'Unnamed Vehicle'}
                        </h2>
                        
                        {car.color && (
                          <p className="text-lg text-gray-500 mb-4">
                            Color: {car.color}
                          </p>
                        )}
                        
                        <p className="text-base text-gray-600 mb-8">
                          Licence Plate → <span className="font-semibold">{car.licensePlate}</span>
                        </p>
                        
                        <div className="flex gap-4">
                          <button
                            className="bg-black text-white px-6 py-3 rounded-3xl font-medium hover:bg-gray-800 transition-colors"
                            onClick={() => navigate(`/car-form/${car.id}`, { state: { car } })}
                          >
                            Edit Car
                          </button>
                          <button
                            className="bg-transparent text-black border border-black px-6 py-3 rounded-3xl font-medium hover:bg-red-500 hover:text-white hover:border-red-500 transition-all"
                            onClick={() => handleDeleteCar(car.id)}
                          >
                            Delete
                          </button>
                        </div>
                      </div>
                      
                      <div className="relative rounded-2xl overflow-hidden h-[400px]">
                        <img
                          src={images[currentIndex]}
                          alt={`${car.make} ${car.model}` || 'Car'}
                          className="w-full h-full object-cover rounded-2xl"
                        />
                        {images.length > 1 && (
                          <div className="absolute bottom-4 left-1/2 -translate-x-1/2 flex gap-2">
                            <button
                              className="bg-black/70 text-white w-10 h-10 rounded-full hover:bg-black/90 transition-colors"
                              onClick={() => handlePrevImage(car.id, images.length)}
                            >
                              ←
                            </button>
                            <button
                              className="bg-black/70 text-white w-10 h-10 rounded-full hover:bg-black/90 transition-colors"
                              onClick={() => handleNextImage(car.id, images.length)}
                            >
                              →
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            {filteredCars.length > 1 && (
              <button
                className="absolute -right-24 bg-black text-white w-[70px] h-[70px] rounded-full text-3xl z-10 flex items-center justify-center shadow-lg hover:bg-gray-800 hover:scale-110 transition-all"
                onClick={handleNextCar}
              >
                →
              </button>
            )}
          </div>
        )}
      </main>
    </div>
  );
};

export default function CarList() {
  return (
    <RoleRoute requiredRoles={['registered', 'security', 'admin']}>
      <CarListContent />
    </RoleRoute>
  );
}