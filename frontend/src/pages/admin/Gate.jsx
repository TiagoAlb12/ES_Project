"use client"

import { useState, useEffect } from "react"
import { AlertTriangle, ChevronDown, ChevronUp, Filter, RefreshCw } from "lucide-react"
import { useAuth } from "../../hooks/useAuth"

export default function Gate() {
  const { token } = useAuth()
  const [logs, setLogs] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [expandedLog, setExpandedLog] = useState(null)

  const [isManualModalOpen, setIsManualModalOpen] = useState(false)
  const [manualForm, setManualForm] = useState({ parkingZoneId: "", reason: "" })

  const [filters, setFilters] = useState({
    parkingZoneId: "",
    actionType: "",
    licensePlate: "",
    page: 0,
    size: 20
  })

  useEffect(() => {
    fetchGateLogs()
  }, [filters])

  const fetchGateLogs = async () => {
    setLoading(true)
    setError(null)

    try {
      const params = new URLSearchParams()
      if (filters.parkingZoneId) params.append("parkingZoneId", filters.parkingZoneId)
      if (filters.actionType) params.append("actionType", filters.actionType)
      if (filters.licensePlate) params.append("licensePlate", filters.licensePlate)
      params.append("page", filters.page)
      params.append("size", filters.size)

      if (!token) {
        throw new Error("No authentication token found. Please log in again.")
      }

      const response = await fetch(`/api/gate/logs?${params}`, {
        headers: {
          "Authorization": `Bearer ${token}`,
          "Content-Type": "application/json"
        }
      })

      if (response.status === 401) {
        throw new Error("Authentication failed. Please log in again.")
      }

      if (!response.ok) {
        const text = await response.text()
        throw new Error(`Failed to fetch gate logs: ${response.status} ${response.statusText}`)
      }

      const contentType = response.headers.get("content-type")
      if (!contentType || !contentType.includes("application/json")) {
        const text = await response.text()
        throw new Error("Server returned non-JSON response. Please check authentication.")
      }

      const data = await response.json()
      setLogs(data.content || [])
    } catch (err) {
      setError(err.message)
      console.error("Error fetching gate logs:", err)
    } finally {
      setLoading(false)
    }
  }

  const handleManualOpen = async () => {
    try {
      const response = await fetch(`/api/gate/manual-open`, {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${token}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify(manualForm)
      })

      if (!response.ok) {
        const errorData = await response.json().catch(() => ({ error: "Unknown error" }))
        throw new Error(errorData.error || `Failed to open gate: ${response.status}`)
      }

      alert("✅ Gate opened successfully!")
      setIsManualModalOpen(false)
      setManualForm({ parkingZoneId: "", reason: "" })
      fetchGateLogs()
    } catch (err) {
      alert("❌ Error: " + err.message)
      console.error("Error opening gate:", err)
    }
  }

  const formatTimestamp = (timestamp) =>
    new Date(timestamp).toLocaleString("en-GB", {
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit"
    })

  const formatLicensePlate = (plate) => {
    if (!plate) return "-"
    const clean = plate.replace(/-/g, "").toUpperCase()
    if (clean.length === 6) return `${clean.slice(0, 2)}-${clean.slice(2, 4)}-${clean.slice(4, 6)}`
    return plate
  }

  const getActionTypeLabel = (type) => {
    const labels = { ENTRY_AUTO: "Entry Auto", EXIT_AUTO: "Exit Auto", MANUAL: "Manual" }
    return labels[type] || type
  }

  const getGateActionLabel = (gateAction) => (gateAction === "OPEN" ? "Open" : "Close")

  const toggleExpand = (logId) => setExpandedLog(expandedLog === logId ? null : logId)

  return (
    <div className="w-full max-w-7xl space-y-8">
      <div className="bg-white rounded-lg border border-gray-200 p-6">
        <div className="flex items-center justify-between mb-4">
          <div>
            <h2 className="text-2xl font-bold text-black">Gate Control</h2>
            <p className="text-sm text-gray-600 mt-1">
              Manual override for emergency or maintenance situations
            </p>
          </div>
          <button
            onClick={() => setIsManualModalOpen(true)}
            className="px-6 py-3 bg-white border-2 border-black text-black rounded-lg font-semibold hover:bg-black hover:text-white transition-colors flex items-center gap-2"
          >
            <AlertTriangle className="h-5 w-5" />
            Open Gate Manually
          </button>
        </div>
      </div>

      <div className="bg-white rounded-lg border border-gray-200 p-6">
        <div className="flex items-center gap-2 mb-4">
          <Filter className="h-5 w-5 text-gray-600" />
          <h3 className="text-lg font-semibold">Filters</h3>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <input
            type="number"
            placeholder="Zone ID"
            value={filters.parkingZoneId}
            onChange={(e) => setFilters({ ...filters, parkingZoneId: e.target.value })}
            className="px-4 py-2 border border-gray-300 rounded focus:ring-2 focus:ring-black outline-none"
          />

          <select
            value={filters.actionType}
            onChange={(e) => setFilters({ ...filters, actionType: e.target.value })}
            className="px-4 py-2 border border-gray-300 rounded focus:ring-2 focus:ring-black outline-none"
          >
            <option value="">All Types</option>
            <option value="ENTRY_AUTO">Entry Auto</option>
            <option value="EXIT_AUTO">Exit Auto</option>
            <option value="MANUAL">Manual</option>
          </select>

          <input
            type="text"
            placeholder="License Plate"
            value={filters.licensePlate}
            onChange={(e) => setFilters({ ...filters, licensePlate: e.target.value })}
            className="px-4 py-2 border border-gray-300 rounded focus:ring-2 focus:ring-black outline-none"
          />

          <button
            onClick={fetchGateLogs}
            className="px-4 py-2 bg-black text-white rounded font-semibold hover:bg-gray-800 transition-colors flex items-center justify-center gap-2"
          >
            <RefreshCw className="h-4 w-4" />
            Refresh
          </button>
        </div>
      </div>

      <div className="bg-white rounded-lg border border-gray-200 p-6 h-[450px] flex flex-col">
        <h2 className="text-2xl font-bold text-black mb-4">Gate History</h2>

        {loading && <p className="text-center py-8 text-gray-600">Loading...</p>}
        {error && <p className="text-center py-8 text-red-600">Error: {error}</p>}

        {!loading && !error && logs.length === 0 && (
          <p className="text-center py-8 text-gray-600">No records found</p>
        )}

        {!loading && !error && logs.length > 0 && (
          <div className="overflow-x-auto overflow-y-auto flex-1">
            <table className="w-full">
              <thead className="bg-gray-200 sticky top-0 z-10">
                <tr>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">Timestamp</th>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">Action</th>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">Type</th>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">Zone</th>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">License Plate</th>
                  <th className="px-4 py-3 text-left text-sm font-semibold text-gray-700">User</th>
                  <th className="px-4 py-3 text-center text-sm font-semibold text-gray-700">Details</th>
                </tr>
              </thead>
              <tbody>
                {logs.map((log) => (
                  <>
                    <tr key={log.id} className="border-b border-gray-200 hover:bg-gray-50">
                      <td className="px-4 py-3 text-sm">{formatTimestamp(log.timestamp)}</td>
                      <td className="px-4 py-3 text-sm">
                        <span className="px-2 py-1 rounded text-xs font-semibold bg-gray-100 text-gray-800">
                          {getGateActionLabel(log.gateAction)}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-sm">{getActionTypeLabel(log.actionType)}</td>
                      <td className="px-4 py-3 text-sm">Zone {log.parkingZoneId}</td>
                      <td className="px-4 py-3 text-sm font-mono">{formatLicensePlate(log.licensePlate)}</td>
                      <td className="px-4 py-3 text-sm">{log.userId || log.triggeredBy || "-"}</td>
                      <td className="px-4 py-3 text-center">
                        <button
                          onClick={() => toggleExpand(log.id)}
                          className="text-gray-600 hover:text-black"
                        >
                          {expandedLog === log.id ? <ChevronUp className="h-5 w-5" /> : <ChevronDown className="h-5 w-5" />}
                        </button>
                      </td>
                    </tr>

                    {expandedLog === log.id && (
                      <tr className="bg-gray-50">
                        <td colSpan="7" className="px-4 py-4">
                          <div className="grid grid-cols-2 gap-4 text-sm">
                            <div>
                              <span className="font-semibold">ID:</span> {log.id}
                            </div>
                            <div>
                              <span className="font-semibold">Full Timestamp:</span> {log.timestamp}
                            </div>
                            {log.reason && (
                              <div className="col-span-2">
                                <span className="font-semibold">Reason:</span> {log.reason}
                              </div>
                            )}
                            {log.triggeredBy && (
                              <div>
                                <span className="font-semibold">Triggered by:</span> {log.triggeredBy}
                              </div>
                            )}
                          </div>
                        </td>
                      </tr>
                    )}
                  </>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {isManualModalOpen && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white rounded-lg p-8 max-w-md w-full mx-4">
            <h3 className="text-2xl font-bold text-black mb-6">Manual Gate Opening</h3>

            <div className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  Parking Zone ID *
                </label>
                <input
                  type="number"
                  value={manualForm.parkingZoneId}
                  onChange={(e) => setManualForm({ ...manualForm, parkingZoneId: e.target.value })}
                  className="w-full px-4 py-2 border border-gray-300 rounded focus:ring-2 focus:ring-black outline-none"
                  placeholder="e.g. 1"
                  required
                />
              </div>

              <div>
                <label className="block text-sm font-semibold text-gray-700 mb-2">
                  Reason *
                </label>
                <textarea
                  value={manualForm.reason}
                  onChange={(e) => setManualForm({ ...manualForm, reason: e.target.value })}
                  className="w-full px-4 py-2 border border-gray-300 rounded focus:ring-2 focus:ring-black outline-none"
                  placeholder="e.g. Medical emergency, Maintenance, Support vehicle entry..."
                  rows="3"
                  required
                />
              </div>
            </div>

            <div className="flex gap-3 mt-6">
              <button
                onClick={() => setIsManualModalOpen(false)}
                className="flex-1 px-4 py-2 border-2 border-gray-300 rounded font-semibold hover:bg-gray-50 transition-colors"
              >
                Cancel
              </button>
              <button
                onClick={handleManualOpen}
                disabled={!manualForm.parkingZoneId || !manualForm.reason}
                className="flex-1 px-4 py-2 bg-black text-white rounded font-semibold hover:bg-gray-800 transition-colors disabled:bg-gray-300 disabled:cursor-not-allowed"
              >
                Open Gate
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}