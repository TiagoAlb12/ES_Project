import { useState, useEffect, useRef } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import Navbar from '../components/ui/Navbar';
import { useAuth } from '../hooks/useAuth';
import RoleRoute from "../auth/RoleRoute";

const CarFormContent = () => {
  const [formData, setFormData] = useState({
    make: '',
    model: '',
    licensePlate: '',
    color: '',
  });
  const [imageFiles, setImageFiles] = useState([]); 
  const [imagePreviews, setImagePreviews] = useState([]); 
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [licensePlateError, setLicensePlateError] = useState('');
  const [colorError, setColorError] = useState('');
  const [currentUser, setCurrentUser] = useState(null); 

  const navigate = useNavigate();
  const { id } = useParams(); 
  const isEditing = !!id;
  const fileInputRef = useRef(null); 
  const { user: keycloakUser, token } = useAuth(); 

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
        console.log('Current user from backend:', userData);
        setCurrentUser(userData);
      } catch (err) {
        console.error('Error fetching current user:', err);
        setError('Error loading user data: ' + err.message);
      }
    };

    fetchCurrentUser();
  }, [token]);

  const validateLicensePlate = (plate) => /^[A-Z]{2}-[0-9]{2}-[A-Z]{2}$/.test(plate);
  
  const validateColor = (color) => {
    if (!color) return true;
    return /^[A-Za-z\s]+$/.test(color);
  };

  const formatLicensePlate = (value) => {
    const cleaned = value.replace(/[^a-zA-Z0-9]/g, '').toUpperCase();
    if (cleaned.length <= 2) return cleaned;
    if (cleaned.length <= 4) return `${cleaned.slice(0, 2)}-${cleaned.slice(2)}`;
    return `${cleaned.slice(0, 2)}-${cleaned.slice(2, 4)}-${cleaned.slice(4, 6)}`;
  };

  const handleLicensePlateChange = (value) => {
    const formatted = formatLicensePlate(value);
    setFormData(prev => ({ ...prev, licensePlate: formatted }));
    if (formatted.length === 8 && !validateLicensePlate(formatted)) {
      setLicensePlateError('Formato inválido. Use: AA-00-AA');
    } else {
      setLicensePlateError('');
    }
  };

  const handleColorChange = (value) => {
    setFormData(prev => ({ ...prev, color: value }));
    
    if (value && !validateColor(value)) {
      setColorError('Color must contain only letters');
    } else {
      setColorError('');
    }
  };

  useEffect(() => {
    if (isEditing && token) {
      const fetchCar = async () => {
        try {
          setLoading(true);
          const response = await fetch(`/api/vehicles/${id}`, {
            headers: {
              Authorization: `Bearer ${token}`,
            },
          });
          if (!response.ok) throw new Error(`Failed to fetch car data: ${response.status}`);
          const carData = await response.json();
          setFormData({
            make: carData.make || '',
            model: carData.model || '',
            licensePlate: carData.licensePlate || '',
            color: carData.color || '',
          });
          
          if (carData.color && !validateColor(carData.color)) {
            setColorError('Color contains invalid characters');
          }
          
          if (carData.images && carData.images.length > 0) {
            setImagePreviews(carData.images.map(img => 
              img.startsWith('http') ? img : `http://localhost${img}`
            ));
          }
        } catch (err) {
          setError('Error loading car data: ' + err.message);
        } finally {
          setLoading(false);
        }
      };
      fetchCar();
    }
  }, [id, isEditing, token]);

  const handleImageUpload = (e) => {
    const files = Array.from(e.target.files);
    const validFiles = [];
    const newPreviews = [];

    setImageFiles([]);
    setImagePreviews([]);

    files.forEach(file => {
      if (!file.type.startsWith('image/')) {
        setError('Please upload only image files');
        return;
      }
      if (file.size > 5 * 1024 * 1024) {
        setError('Image size should be less than 5MB');
        return;
      }

      validFiles.push(file);
      const reader = new FileReader();
      reader.onloadend = () => {
        newPreviews.push(reader.result);
        if (newPreviews.length === files.length) {
          setImagePreviews(newPreviews);
        }
      };
      reader.readAsDataURL(file);
    });

    setImageFiles(validFiles);
    setError(''); 
  };

  const removeImage = (index) => {
    setImagePreviews(prev => prev.filter((_, i) => i !== index));
    setImageFiles(prev => prev.filter((_, i) => i !== index));
  };

  const handleBoxClick = () => {
    fileInputRef.current?.click();
  };

  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!formData.make || !formData.model || !formData.licensePlate) {
      setError('Please fill in all required fields');
      return;
    }

    if (!validateLicensePlate(formData.licensePlate)) {
      setLicensePlateError('Formato inválido. Use: AA-00-AA');
      return;
    }

    if (formData.color && !validateColor(formData.color)) {
      setColorError('Color must contain only letters');
      return;
    }

    if (!currentUser?.id || !token) {
      setError('User not authenticated. Please log in again.');
      return;
    }

    try {
      setLoading(true);
      setError('');

      const submitData = new FormData();
      submitData.append('make', formData.make);
      submitData.append('model', formData.model);
      submitData.append('licensePlate', formData.licensePlate);
      submitData.append('color', formData.color || '');
      submitData.append('ownerId', currentUser.id.toString());
      
      imageFiles.forEach((file) => {
        submitData.append('images', file);
      });

      const url = isEditing ? `/api/vehicles/${id}` : '/api/vehicles';
      const method = isEditing ? 'PUT' : 'POST';

      console.log('Submitting vehicle data:', {
        make: formData.make,
        model: formData.model,
        licensePlate: formData.licensePlate,
        color: formData.color,
        ownerId: currentUser.id, 
        imageCount: imageFiles.length
      });

      const response = await fetch(url, {
        method,
        body: submitData,
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      if (!response.ok) {
        const errorText = await response.text();
        console.error('Server response error:', errorText);
        throw new Error(errorText || `HTTP ${response.status}`);
      }

      const result = await response.json();
      
      navigate('/cars');
    } catch (err) {
      console.error('Error saving vehicle:', err);
      setError(`Error ${isEditing ? 'updating' : 'creating'} car: ` + err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleCancel = () => navigate('/cars');

  if ((!currentUser && !isEditing) || (loading && isEditing)) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center min-h-[calc(100vh-100px)]">
          <p className="text-xl">Loading...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 to-slate-100">
      <Navbar />
      <main className="px-4 sm:px-6 lg:px-8 py-12 max-w-7xl mx-auto">
        {error && (
          <div className="mb-6 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="bg-white rounded-3xl p-12 grid grid-cols-2 gap-12 shadow-md">
          <div className="flex flex-col gap-6">
            <h1 className="text-3xl font-bold mb-4">
              {isEditing ? 'Edit Car' : 'Add New Car'}
            </h1>

            <div className="flex flex-col gap-2">
              <label className="text-xl font-semibold">Make *</label>
              <input
                type="text"
                className="px-4 py-3 border border-gray-300 rounded-lg outline-none focus:border-black transition-colors"
                value={formData.make}
                onChange={(e) => setFormData({ ...formData, make: e.target.value })}
                placeholder="Enter car make"
                required
              />
            </div>

            <div className="flex flex-col gap-2">
              <label className="text-xl font-semibold">Model *</label>
              <input
                type="text"
                className="px-4 py-3 border border-gray-300 rounded-lg outline-none focus:border-black transition-colors"
                value={formData.model}
                onChange={(e) => setFormData({ ...formData, model: e.target.value })}
                placeholder="Enter car model"
                required
              />
            </div>

            <div className="flex flex-col gap-2">
              <label className="text-xl font-semibold">License Plate *</label>
              <input
                type="text"
                className={`px-4 py-3 border rounded-lg outline-none focus:border-black transition-colors ${
                  licensePlateError ? 'border-red-500' : 'border-gray-300'
                }`}
                value={formData.licensePlate}
                onChange={(e) => handleLicensePlateChange(e.target.value)}
                placeholder="AA-00-AA"
                maxLength={8}
                required
              />
              {licensePlateError && (
                <p className="text-red-500 text-sm">{licensePlateError}</p>
              )}
              <p className="text-sm text-gray-500">Format: 2 letters, 2 numbers, 2 letters (AA-00-AA)</p>
            </div>

            <div className="flex flex-col gap-2">
              <label className="text-xl font-semibold">Color</label>
              <input
                type="text"
                className={`px-4 py-3 border rounded-lg outline-none focus:border-black transition-colors ${
                  colorError ? 'border-red-500' : 'border-gray-300'
                }`}
                value={formData.color}
                onChange={(e) => handleColorChange(e.target.value)}
                placeholder="Enter car color (letters only)"
              />
              {colorError && (
                <p className="text-red-500 text-sm">{colorError}</p>
              )}
              <p className="text-sm text-gray-500">Only letters and spaces allowed</p>
            </div>

            <div className="flex gap-4 mt-4">
              <button
                type="submit"
                disabled={loading || !!licensePlateError || !!colorError || !currentUser}
                className="bg-black text-white px-6 py-3 rounded-full font-semibold hover:bg-gray-800 transition-all disabled:bg-gray-400 disabled:cursor-not-allowed"
              >
                {loading ? 'Saving...' : isEditing ? 'Save Changes' : 'Add Car'}
              </button>

              <button
                type="button"
                onClick={handleCancel}
                disabled={loading}
                className="bg-transparent text-gray-600 border border-gray-300 px-6 py-3 rounded-full hover:border-black hover:text-black transition-all"
              >
                Cancel
              </button>
            </div>
          </div>

          <div className="flex items-center justify-center">
            <div
              className="w-full h-[400px] rounded-2xl border-2 border-dashed border-gray-300 flex flex-col items-center justify-center cursor-pointer hover:bg-gray-50 transition"
              onClick={handleBoxClick}
            >
              {imagePreviews.length > 0 ? (
                <div className="relative w-full h-full">
                  <img
                    src={imagePreviews[0]}
                    alt="Car preview"
                    className="w-full h-full object-cover rounded-2xl"
                  />
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      removeImage(0);
                    }}
                    className="absolute top-3 right-3 bg-red-500 text-white w-8 h-8 rounded-full text-lg hover:bg-red-600 flex items-center justify-center"
                  >
                    ×
                  </button>
                </div>
              ) : (
                <div className="text-center">
                  <p className="text-gray-500 text-lg">Click to upload car image</p>
                  <p className="text-gray-400 text-sm mt-2">Supports JPG, PNG, GIF</p>
                </div>
              )}
            </div>
            <input
              type="file"
              accept="image/*"
              multiple
              onChange={handleImageUpload}
              ref={fileInputRef}
              className="hidden"
            />
          </div>
        </form>
      </main>
    </div>
  );
};

const CarForm = () => {
  return (
    <RoleRoute requiredRoles={['registered', 'security', 'admin']}>
      <CarFormContent />
    </RoleRoute>
  );
};

export default CarForm;