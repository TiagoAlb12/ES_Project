import { useState, useEffect } from "react"
import { useAuth } from "../../hooks/useAuth"
import RoleRoute from "../../auth/RoleRoute"
import { MapPin, DollarSign, Clock, Users, ArrowLeft } from "lucide-react"
import { toast } from 'react-toastify'

const EditParkContent = ({ setActivePage, parkId }) => {
  const { token } = useAuth()
  
  const [formData, setFormData] = useState({
    name: "",
    location: "",
    latitude: "",
    longitude: "",
    capacity: "",
    hourlyRate: "",
    dailyRate: "",
    openTime: "",
    closeTime: "",
  })
  const [loading, setLoading] = useState(false)
  const [fetchLoading, setFetchLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    if (parkId) {
      fetchPark()
    }
  }, [parkId])

  const fetchPark = async () => {
    try {
      setFetchLoading(true)
      const response = await fetch(`/api/parkingzone/${parkId}`, {
        headers: {
          'Authorization': `Bearer ${token}`,
        },
      })

      if (!response.ok) {
        throw new Error('Failed to fetch park')
      }

      const park = await response.json()
      
      setFormData({
        name: park.name || "",
        location: park.location || "",
        latitude: park.latitude?.toString() || "",
        longitude: park.longitude?.toString() || "",
        capacity: park.capacity?.toString() || "",
        hourlyRate: park.hourlyRate?.toString() || "",
        dailyRate: park.dailyRate?.toString() || "",
        openTime: park.openTime || "",
        closeTime: park.closeTime || "",
      })
    } catch (err) {
      setError(err.message)
      console.error('Error fetching park:', err)
    } finally {
      setFetchLoading(false)
    }
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setLoading(true)
    setError("")

    try {
      if (!formData.name || !formData.location || !formData.capacity) {
        throw new Error("Park name, location, and capacity are required")
      }

      const parkData = {
        name: formData.name,
        location: formData.location,
        latitude: formData.latitude ? parseFloat(formData.latitude) : null,
        longitude: formData.longitude ? parseFloat(formData.longitude) : null,
        capacity: parseInt(formData.capacity),
        hourlyRate: formData.hourlyRate ? parseFloat(formData.hourlyRate) : null,
        dailyRate: formData.dailyRate ? parseFloat(formData.dailyRate) : null,
        openTime: formData.openTime || null,
        closeTime: formData.closeTime || null,
      }

      const response = await fetch(`/api/parkingzone/${parkId}`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`,
        },
        body: JSON.stringify(parkData),
      })

      if (!response.ok) {
        const errorText = await response.text()
        throw new Error(errorText || `Failed to update park: ${response.status}`)
      }

      const updatedPark = await response.json()
      
      toast.success("Park updated successfully!")
      
      if (setActivePage) {
        setTimeout(() => {
          setActivePage("parks")
        }, 1500)
      }

    } catch (err) {
      console.error("Error updating park:", err)
      toast.error(err.message)
    } finally {
      setLoading(false)
    }
  }

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value,
    })
  }

  const handleBack = () => {
    if (setActivePage) {
      setActivePage("parks")
    }
  }

  if (fetchLoading) {
    return (
      <div className="flex justify-center items-center w-full h-full">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-black"></div>
      </div>
    )
  }

  return (
    <div className="w-full max-w-4xl bg-white rounded-2xl shadow-lg border border-gray-200 p-8">
      <button
        onClick={handleBack}
        className="flex items-center gap-2 text-gray-600 hover:text-gray-900 transition-colors mb-4"
      >
        <ArrowLeft className="h-4 w-4" />
        Back to Parks
      </button>
      
      <h2 className="text-3xl font-bold text-gray-900 tracking-tight mb-6">
        Edit Park
      </h2>

      {error && (
        <div className="mb-4 p-3 bg-red-100 border border-red-400 text-red-700 rounded-lg">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-gray-800 font-semibold mb-2">
            Park Name <span className="text-red-500">*</span>
          </label>
          <input
            type="text"
            name="name"
            value={formData.name}
            onChange={handleChange}
            className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
            placeholder="Enter park name"
            required
          />
        </div>

        <div>
          <label className="flex items-center gap-2 text-gray-800 font-semibold mb-2">
            <MapPin className="h-4 w-4 text-gray-500" />
            Location <span className="text-red-500">*</span>
          </label>
          <input
            type="text"
            name="location"
            value={formData.location}
            onChange={handleChange}
            className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
            placeholder="Street address, city, country"
            required
          />
        </div>

        <div className="grid grid-cols-3 gap-4">
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Latitude</label>
            <input
              type="number"
              name="latitude"
              value={formData.latitude}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
              placeholder="0.000000"
              step="any"
            />
          </div>
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Longitude</label>
            <input
              type="number"
              name="longitude"
              value={formData.longitude}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
              placeholder="0.000000"
              step="any"
            />
          </div>
          <div>
            <label className="flex items-center gap-2 text-gray-800 font-semibold mb-2">
              <Users className="h-4 w-4 text-gray-500" />
              Capacity <span className="text-red-500">*</span>
            </label>
            <input
              type="number"
              name="capacity"
              value={formData.capacity}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
              placeholder="100"
              min="1"
              required
            />
          </div>
        </div>

        <div className="grid grid-cols-4 gap-4">
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Hourly Rate (€)</label>
            <input
              type="number"
              name="hourlyRate"
              value={formData.hourlyRate}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
              placeholder="2.50"
              step="0.01"
            />
          </div>
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Daily Rate (€)</label>
            <input
              type="number"
              name="dailyRate"
              value={formData.dailyRate}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
              placeholder="20.00"
              step="0.01"
            />
          </div>
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Open Time</label>
            <input
              type="time"
              name="openTime"
              value={formData.openTime}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
            />
          </div>
          <div>
            <label className="block text-gray-800 font-semibold mb-2">Close Time</label>
            <input
              type="time"
              name="closeTime"
              value={formData.closeTime}
              onChange={handleChange}
              className="w-full px-4 py-2 rounded-lg bg-gray-50 border border-gray-300 focus:ring-1 focus:ring-black outline-none transition"
            />
          </div>
        </div>

        <div className="pt-4">
          <button
            type="submit"
            disabled={loading}
            className="w-full bg-black text-white font-semibold py-3 rounded-lg shadow-sm hover:bg-gray-900 transition-all disabled:bg-gray-400 disabled:cursor-not-allowed"
          >
            {loading ? "Updating Park..." : "Update Park →"}
          </button>
        </div>
      </form>
    </div>
  )
}

const EditPark = ({ setActivePage, parkId }) => {
  return (
    <RoleRoute requiredRoles={['admin']}>
      <EditParkContent setActivePage={setActivePage} parkId={parkId} />
    </RoleRoute>
  )
}

export default EditPark