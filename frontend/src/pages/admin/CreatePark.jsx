import { useState } from "react"
import { MapPin, Users } from "lucide-react"
import { useAuth } from '../../hooks/useAuth'
import RoleRoute from "../../auth/RoleRoute"
import { useNavigate } from "react-router-dom"
import { toast } from 'react-toastify'

const CreateParkContent = () => {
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

  const { token } = useAuth()
  const navigate = useNavigate()

  const handleSubmit = async (e) => {
    e.preventDefault()
    setLoading(true)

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

      const response = await fetch('/api/parkingzone', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`,
        },
        body: JSON.stringify(parkData),
      })

      if (!response.ok) {
        const errorText = await response.text()
        throw new Error(errorText || `Failed to create park: ${response.status}`)
      }

      const createdPark = await response.json()
      toast.success("Park created successfully!")

      setFormData({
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

      setTimeout(() => navigate('/ad/parks'), 2000)

    } catch (err) {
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

  return (
    <div className="h-screen bg-white flex items-center justify-center overflow-hidden">
      <div className="w-full max-w-4xl bg-white rounded-2xl shadow-lg border border-gray-200 p-8">
        <h2 className="text-3xl font-bold text-gray-900 tracking-tight mb-6">
          Create a New Park
        </h2>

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
              {loading ? "Creating Park..." : "Create Park →"}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

const CreatePark = () => {
  return (
    <RoleRoute requiredRoles={['admin']}>
      <CreateParkContent />
    </RoleRoute>
  )
}

export default CreatePark
