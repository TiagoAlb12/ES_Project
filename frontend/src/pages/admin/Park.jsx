import React, { useState, useEffect } from "react"
import { useAuth } from "../../hooks/useAuth"
import RoleRoute from "../../auth/RoleRoute"
import { Edit, Trash2, Plus, Map, ParkingCircle, X, AlertTriangle, Check } from "lucide-react"
import ParkingModal from "../../components/ParkingModalAdmin"
import { toast } from 'react-toastify'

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
    <div className="fixed inset-0 flex items-center justify-center p-6 z-[10000] bg-black/50">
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
            className="px-4 py-2 rounded-lg text-sm font-medium bg-red-600 text-white hover:bg-red-700 transition-colors"
          >
            {confirmText}
          </button>
        </div>
      </div>
    </div>
  );
};

const ParkContent = ({ setActivePage, setSelectedParkId }) => {
  const [parks, setParks] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [selectedPark, setSelectedPark] = useState(null)
  const [showParkingModal, setShowParkingModal] = useState(false)
  const [deletingParkId, setDeletingParkId] = useState(null)
  const [editingParkId, setEditingParkId] = useState(null)
  const { token } = useAuth()

  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false)
  const [showFinalDeleteConfirm, setShowFinalDeleteConfirm] = useState(false)
  const [parkToDelete, setParkToDelete] = useState(null)
  const [alertTitle, setAlertTitle] = useState("")
  const [alertMessage, setAlertMessage] = useState("")

  useEffect(() => {
    fetchParks()
  }, [])

  const fetchParks = async () => {
    try {
      setLoading(true)
      const response = await fetch('/api/parkingzone', {
        headers: {
          'Authorization': `Bearer ${token}`,
        },
      })

      if (!response.ok) {
        throw new Error('Failed to fetch parks')
      }

      const data = await response.json()
      setParks(data)
    } catch (err) {
      setError(err.message)
      console.error('Error fetching parks:', err)
      toast.error(`Failed to load parks: ${err.message}`)
    } finally {
      setLoading(false)
    }
  }

  const checkReservations = async (parkId) => {
    try {
      console.log(`Checking reservations for zone ${parkId}...`)
      
      const response = await fetch(`/api/parkingpass/zone/${parkId}`, {
        headers: {
          'Authorization': `Bearer ${token}`,
        },
      })
  
      console.log(`Response status for zone ${parkId}:`, response.status)
      
      if (!response.ok) {
        let errorDetails = ''
        try {
          const errorBody = await response.text()
          console.log('Error response body:', errorBody)
          errorDetails = errorBody
        } catch (e) {
          console.log('Could not read error response body')
        }
        
        throw new Error(`Failed to check reservations: ${response.status} - ${errorDetails}`)
      }
  
      const result = await response.json()
      console.log('API Response:', result)
      
      if (result.passes && Array.isArray(result.passes)) {
        const reservations = result.passes
        console.log(`Found ${reservations.length} reservations for zone ${parkId}`)
        
        const activeReservations = reservations.filter(res => {
          if (res.validUntil) {
            const now = new Date()
            const validUntil = new Date(res.validUntil)
            return validUntil > now
          }
          return true
        })
        
        console.log(`Found ${activeReservations.length} active reservations`)
        return activeReservations.length > 0
      } else if (result.hasActiveReservations !== undefined) {
        return result.hasActiveReservations
      } else if (Array.isArray(result)) {
        const activeReservations = result.filter(res => {
          if (res.validUntil) {
            const now = new Date()
            const validUntil = new Date(res.validUntil)
            return validUntil > now
          }
          return true
        })
        return activeReservations.length > 0
      } else {
        console.error('Unexpected response structure:', result)
        if (result.count > 0 && result.permanentCount > 0) {
          return true
        }
        if (result.activeCount > 0) {
          return true
        }
        return false
      }
    } catch (err) {
      console.error('Error checking reservations:', err)
      console.error('Full error:', err.stack)
      
      toast.warn('Unable to verify reservations. Please check manually before editing.')
      return true
    }
  }

  const handleDeleteClick = (parkId) => {
    const park = parks.find(p => p.id === parkId)
    if (!park) {
      toast.error("Park not found")
      return
    }

    setParkToDelete(park)
    setAlertTitle(`Delete "${park.name}"?`)
    setAlertMessage(`Are you sure you want to delete "${park.name}"?\n\nThis action will also remove all associated parking spaces and cannot be undone.`)
    setShowDeleteConfirm(true)
  }

  const handleDeleteConfirm = async () => {
    setShowDeleteConfirm(false)
    
    if (!parkToDelete) return
    
    setDeletingParkId(parkToDelete.id)
    
    try {
      const hasActiveReservations = await checkReservations(parkToDelete.id)
      
      if (hasActiveReservations) {
        toast.error(`Cannot delete "${parkToDelete.name}" because it has active reservations. Please cancel or complete all reservations first.`)
        setDeletingParkId(null)
        return
      }

      setAlertTitle(`⚠️ FINAL WARNING`)
      setAlertMessage(`Deleting "${parkToDelete.name}" will permanently remove:\n\n• All parking spaces (${parkToDelete.capacity} spaces)\n• All reservation history\n• All associated data\n\nAre you absolutely sure?`)
      setShowFinalDeleteConfirm(true)
      
    } catch (err) {
      console.error('Error checking reservations:', err)
      setDeletingParkId(null)
    }
  }

  const handleFinalDeleteConfirm = async () => {
    setShowFinalDeleteConfirm(false)
    
    try {
      toast.info(`Deleting "${parkToDelete.name}"...`)
      
      const response = await fetch(`/api/parkingzone/${parkToDelete.id}`, {
        method: 'DELETE',
        headers: {
          'Authorization': `Bearer ${token}`,
        },
      })

      if (!response.ok) {
        const errorText = await response.text()
        
        if (response.status === 409 || errorText.includes('DataIntegrityViolation') || errorText.includes('constraint')) {
          throw new Error('Cannot delete park because it has active reservations. Please cancel all reservations first.')
        }
        
        if (response.status === 404) {
          throw new Error('Park not found. It may have already been deleted.')
        }
        
        throw new Error(errorText || `Failed to delete park: ${response.status}`)
      }

      setParks(parks.filter(p => p.id !== parkToDelete.id))
      
      toast.success(`"${parkToDelete.name}" deleted successfully!`)
      
    } catch (err) {
      console.error('Error deleting park:', err)
      
      let errorMessage = err.message
      if (err.message.includes('DataIntegrityViolation') || err.message.includes('constraint')) {
        errorMessage = "Cannot delete park because it has active reservations or historical data. Please cancel all reservations first."
      } else if (err.message.includes('Failed to check reservations')) {
        errorMessage = "Unable to verify reservations. Please check manually in the reservations section before deleting."
      }
      
      toast.error(`Failed to delete park: ${errorMessage}`)
    } finally {
      setDeletingParkId(null)
      setParkToDelete(null)
    }
  }

  const handleEdit = async (parkId) => {
    if (editingParkId) return
    
    setEditingParkId(parkId)
    
    try {
      const park = parks.find(p => p.id === parkId)
      if (!park) {
        toast.error("Park not found")
        setEditingParkId(null)
        return
      }

      const hasActiveReservations = await checkReservations(parkId)
      
      if (hasActiveReservations) {
        toast.error(`Cannot edit "${park.name}" because it has active reservations. Please cancel or complete all reservations first.`)
        setEditingParkId(null)
        return
      }

      if (setSelectedParkId && setActivePage) {
        setSelectedParkId(parkId);
        setActivePage("edit");
      } else {
        window.location.href = `/ad/edit/${parkId}`;
      }
    } catch (err) {
      console.error('Error checking reservations before edit:', err)
      toast.error(`Unable to verify reservations. Please try again or check manually.`)
    } finally {
      setEditingParkId(null)
    }
  }

  const handleOpenMap = (park) => {
    setSelectedPark(park)
    setShowParkingModal(true)
  }

  const handleCloseModal = () => {
    setShowParkingModal(false)
    setSelectedPark(null)
  }

  const handleCreatePark = () => {
    if (setActivePage) {
      setActivePage("create");
    } else {
      window.location.href = '/ad/create';
    }
  }

  if (loading) {
    return (
      <div className="flex items-center justify-center w-full h-full">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-black"></div>
      </div>
    )
  }

  return (
    <div className="w-full max-w-[1400px] mx-auto">
      <CustomConfirmDialog
        isVisible={showDeleteConfirm}
        title={alertTitle}
        message={alertMessage}
        onConfirm={handleDeleteConfirm}
        onCancel={() => {
          setShowDeleteConfirm(false)
          setParkToDelete(null)
        }}
        confirmText="Yes, Delete"
        cancelText="Cancel"
      />

      <CustomConfirmDialog
        isVisible={showFinalDeleteConfirm}
        title={alertTitle}
        message={alertMessage}
        onConfirm={handleFinalDeleteConfirm}
        onCancel={() => {
          setShowFinalDeleteConfirm(false)
          setParkToDelete(null)
          setDeletingParkId(null)
        }}
        confirmText="Yes, Delete Permanently"
        cancelText="Cancel"
      />

      <div className="bg-white rounded-2xl shadow-lg border border-gray-200 p-8">
        <div className="flex justify-between items-center mb-8">
          <h2 className="text-3xl font-bold text-gray-900 tracking-tight">Park Management</h2>
          <button
            onClick={handleCreatePark}
            className="bg-black text-white font-semibold py-3 px-6 rounded-lg hover:bg-gray-900 transition-all text-base flex items-center gap-2"
          >
            <Plus className="h-5 w-5" />
            Create New Park
          </button>
        </div>

        {error && (
          <div className="mb-6 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg">
            <p className="font-semibold">Error loading parks:</p>
            <p>{error}</p>
          </div>
        )}

        {parks.length === 0 ? (
          <div className="text-center py-12">
            <div className="w-20 h-20 bg-gray-100 rounded-full flex items-center justify-center mx-auto mb-6">
              <ParkingCircle className="h-10 w-10 text-gray-500" />
            </div>
            <h3 className="text-2xl font-bold text-gray-900 mb-3">No Parking Zones Found</h3>
            <p className="text-gray-500 mb-8 text-lg">
              It looks like you haven't added any parking zones yet.
            </p>
            <button
              onClick={handleCreatePark}
              className="bg-black text-white font-semibold py-3 px-8 rounded-lg hover:bg-gray-900 transition-all text-base"
            >
              <div className="flex items-center gap-2 justify-center">
                <Plus className="h-5 w-5" />
                Create Your First Park
              </div>
            </button>
          </div>
        ) : (
          <>
            <div className="border border-gray-200 rounded-xl overflow-hidden">
              <table className="w-full">
                <thead>
                  <tr className="bg-gray-50 border-b border-gray-200">
                    <th className="py-4 px-6 text-left font-semibold text-gray-900">Name</th>
                    <th className="py-4 px-6 text-left font-semibold text-gray-900">Location</th>
                    <th className="py-4 px-6 text-left font-semibold text-gray-900">Capacity</th>
                    <th className="py-4 px-6 text-left font-semibold text-gray-900">Hourly Rate</th>
                    <th className="py-4 px-6 text-left font-semibold text-gray-900">Actions</th>
                  </tr>
                </thead>
                <tbody className="bg-white">
                  {parks.map((park) => (
                    <tr key={park.id} className="border-b border-gray-100 hover:bg-gray-50 transition-colors">
                      <td className="py-4 px-6 text-gray-900 font-medium">{park.name}</td>
                      <td className="py-4 px-6 text-gray-700">{park.location}</td>
                      <td className="py-4 px-6 text-gray-700">{park.capacity} spaces</td>
                      <td className="py-4 px-6 text-gray-700">€{park.hourlyRate}/hour</td>
                      <td className="py-4 px-6">
                        <div className="flex gap-2">
                          <button
                            onClick={() => handleOpenMap(park)}
                            className="flex items-center gap-1 bg-blue-600 text-white py-2 px-3 rounded-lg hover:bg-blue-700 transition-all text-sm font-medium"
                            title="View on map"
                          >
                            <Map className="h-4 w-4" />
                            Map
                          </button>
                          <button
                            onClick={() => handleEdit(park.id)}
                            disabled={editingParkId === park.id}
                            className="flex items-center gap-1 bg-gray-800 text-white py-2 px-3 rounded-lg hover:bg-gray-900 transition-all text-sm font-medium disabled:opacity-50 disabled:cursor-not-allowed"
                            title="Edit park"
                          >
                            {editingParkId === park.id ? (
                              <>
                                <div className="h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                                Checking...
                              </>
                            ) : (
                              <>
                                <Edit className="h-4 w-4" />
                                Edit
                              </>
                            )}
                          </button>
                          <button
                            onClick={() => handleDeleteClick(park.id)}
                            disabled={deletingParkId === park.id}
                            className="flex items-center gap-1 bg-red-600 text-white py-2 px-3 rounded-lg hover:bg-red-700 transition-all text-sm font-medium disabled:opacity-50 disabled:cursor-not-allowed"
                            title="Delete park"
                          >
                            {deletingParkId === park.id ? (
                              <>
                                <div className="h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                                Checking...
                              </>
                            ) : (
                              <>
                                <Trash2 className="h-4 w-4" />
                                Delete
                              </>
                            )}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            
            <div className="mt-6 flex justify-between items-center">
              <div className="text-sm text-gray-500">
                Showing <span className="font-semibold">{parks.length}</span> parking zone{parks.length !== 1 ? 's' : ''}
              </div>
              <div className="text-xs text-gray-400">
                Note: Parks with active reservations cannot be edited or deleted
              </div>
            </div>
          </>
        )}

        {showParkingModal && selectedPark && (
          <ParkingModal 
            parking={selectedPark} 
            onClose={handleCloseModal} 
          />
        )}
      </div>
    </div>
  )
}

const Park = ({ setActivePage, setSelectedParkId }) => {
  return (
    <RoleRoute requiredRoles={['admin']}>
      <ParkContent setActivePage={setActivePage} setSelectedParkId={setSelectedParkId} />
    </RoleRoute>
  )
}

export default Park