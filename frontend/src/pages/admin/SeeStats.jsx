import { useState, useEffect } from "react"
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer, Cell
} from "recharts"
import { useAuth } from "../../hooks/useAuth"
import RoleRoute from "../../auth/RoleRoute"
import { Download, FileText, Filter, Calendar, RefreshCw } from "lucide-react"

function SeeStatsContent() {
  const { token } = useAuth()
  const [zones, setZones] = useState([])
  const [selectedZoneId, setSelectedZoneId] = useState("")
  const [zoneDetails, setZoneDetails] = useState(null)
  const [realRevenue, setRealRevenue] = useState(null)
  const [allPayments, setAllPayments] = useState([])
  const [loading, setLoading] = useState(false)
  const [revenueLoading, setRevenueLoading] = useState(false)
  const [paymentsLoading, setPaymentsLoading] = useState(false)
  const [period, setPeriod] = useState("monthly")
  const [exportLoading, setExportLoading] = useState(false)

  useEffect(() => {
    const fetchZones = async () => {
      try {
        const res = await fetch("/api/parkingzone", {
          headers: { Authorization: `Bearer ${token}` },
        })
        if (!res.ok) {
          return
        }
        const data = await res.json()
        setZones(data)
      } catch (err) {
        console.log("Error fetching zones:", err)
      }
    }
    fetchZones()
  }, [token])

  const fetchAllPayments = async (zoneName = null, periodFilter = null) => {
    setPaymentsLoading(true)
    try {
      const params = new URLSearchParams()
      if (zoneName) params.append('zoneName', zoneName)
      if (periodFilter) params.append('period', periodFilter)
      
      const url = `/api/payments/all?${params.toString()}`
      
      console.log(`📡 Fetching payments from: ${url}`)
      
      const res = await fetch(url, {
        headers: { Authorization: `Bearer ${token}` },
      })
      
      if (!res.ok) {
        setAllPayments([])
        return
      }
      
      const data = await res.json()
      console.log(`✅ Fetched ${data.length} payments`)
      setAllPayments(data)
    } catch (err) {
      console.log("Error fetching payments:", err)
      setAllPayments([])
    } finally {
      setPaymentsLoading(false)
    }
  }

  const fetchRealRevenue = async (zoneName) => {
    setRevenueLoading(true)
    try {
      const params = new URLSearchParams()
      if (zoneName) params.append('zoneName', zoneName)
      if (period) params.append('period', period)
      
      const url = `/api/payments/revenue/by-zone?${params.toString()}`
      
      const res = await fetch(url, {
        headers: { Authorization: `Bearer ${token}` },
      })
      
      if (!res.ok) {
        setRealRevenue(null)
        return
      }
      
      const data = await res.json()
      
      const processedData = {
        ...data,
        totalRevenue: data.totalRevenue ? parseFloat(data.totalRevenue) : 0,
        averageTransactionValue: data.averageTransactionValue ? parseFloat(data.averageTransactionValue) : 0,
        totalTransactions: data.totalTransactions || 0,
        period: data.period || 'monthly'
      }
      
      setRealRevenue(processedData)
    } catch (err) {
      console.log("Error fetching revenue:", err)
      setRealRevenue(null)
    } finally {
      setRevenueLoading(false)
    }
  }

  useEffect(() => {
    if (!selectedZoneId) {
      setZoneDetails(null)
      setRealRevenue(null)
      setAllPayments([])
      return
    }

    const fetchZoneDetails = async () => {
      setLoading(true)
      try {
        const zone = zones.find(z => String(z.id) === String(selectedZoneId))
        if (zone) {
          setZoneDetails(zone)
          await fetchRealRevenue(zone.name)
          await fetchAllPayments(zone.name, period)
        } else {
          setZoneDetails(null)
        }
      } catch (err) {
        console.log("Error fetching zone details:", err)
      } finally {
        setLoading(false)
      }
    }

    fetchZoneDetails()
  }, [selectedZoneId, zones, period])

  const refreshData = async () => {
    if (!selectedZoneId || !zoneDetails) return
    
    try {
      await fetchRealRevenue(zoneDetails.name)
      await fetchAllPayments(zoneDetails.name, period)
    } catch (err) {
      console.log("Error refreshing data:", err)
    }
  }

  const exportToCSV = (paymentsData, filename) => {
    setExportLoading(true)
    try {
      if (!paymentsData || paymentsData.length === 0) {
        return
      }

      const headers = [
        "Transaction ID",
        "Date",
        "Time",
        "Zone Name",
        "Zone Location",
        "License Plate",
        "Entry Time",
        "Exit Time",
        "Duration",
        "Hourly Rate (€)",
        "Amount (€)",
        "Payment Method",
        "Authorization Code",
        "User Email"
      ]

      const csvRows = paymentsData.map(payment => [
        payment.transactionId || '',
        new Date(payment.timestamp).toLocaleDateString(),
        new Date(payment.timestamp).toLocaleTimeString(),
        payment.zoneName || '',
        payment.zoneLocation || '',
        payment.licensePlate || '',
        new Date(payment.entryTime).toLocaleString(),
        new Date(payment.exitTime).toLocaleString(),
        payment.duration || '',
        payment.hourlyRate ? parseFloat(payment.hourlyRate).toFixed(2) : '0.00',
        payment.amount ? parseFloat(payment.amount).toFixed(2) : '0.00',
        payment.paymentMethod || '',
        payment.authorizationCode || '',
        payment.user?.email || ''
      ])

      const csvContent = [
        headers.join(','),
        ...csvRows.map(row => row.map(cell => `"${cell}"`).join(','))
      ].join('\n')

      const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' })
      const link = document.createElement('a')
      const url = URL.createObjectURL(blob)
      
      link.setAttribute('href', url)
      link.setAttribute('download', filename)
      link.style.visibility = 'hidden'
      
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      URL.revokeObjectURL(url)
      
    } catch (err) {
      console.log("Error exporting CSV:", err)
    } finally {
      setExportLoading(false)
    }
  }

  const exportZonePayments = () => {
    if (!zoneDetails) return
    const periodLabel = period === "all" ? "all-time" : period
    const filename = `payments-${zoneDetails.name.replace(/\s+/g, '-')}-${periodLabel}-${new Date().toISOString().split('T')[0]}.csv`
    exportToCSV(allPayments, filename)
  }

  const exportAllPayments = async () => {
    setExportLoading(true)
    try {
      const params = new URLSearchParams()
      if (period) params.append('period', period)
      
      const url = `/api/payments/all?${params.toString()}`
      
      const res = await fetch(url, {
        headers: { Authorization: `Bearer ${token}` },
      })
      
      if (!res.ok) {
        return
      }
      
      const allPaymentsData = await res.json()
      
      const periodLabel = period === "all" ? "all-time" : period
      const filename = `all-payments-${periodLabel}-${new Date().toISOString().split('T')[0]}.csv`
      exportToCSV(allPaymentsData, filename)
      
    } catch (err) {
      console.log("Error fetching all payments:", err)
    } finally {
      setExportLoading(false)
    }
  }

  const getPeriodDisplayLabel = () => {
    switch (period) {
      case "daily": return "Last 24 Hours"
      case "weekly": return "Last 7 Days"
      case "monthly": return "Last 30 Days"
      case "all": return "All Time"
      default: return period
    }
  }

  const calculateStats = () => {
    if (!zoneDetails) return null

    const spaces = zoneDetails.spaces || []
    const totalSpaces = zoneDetails.totalSpaces || spaces.length
    const freeSpaces = spaces.filter(s => s.status === "FREE").length
    const occupiedSpaces = spaces.filter(s => s.status === "OCCUPIED").length
    const reservedSpaces = spaces.filter(s => s.status === "RESERVED").length

    const hourlyRate = zoneDetails.hourlyRate || 0
    const dailyRate = zoneDetails.dailyRate || 0

    const statusCount = spaces.reduce((acc, space) => {
      acc[space.status] = (acc[space.status] || 0) + 1
      return acc
    }, {})

    const revenueGenerating = occupiedSpaces + reservedSpaces
    const potentialHourlyRevenue = revenueGenerating * hourlyRate
    const potentialDailyRevenue = revenueGenerating * dailyRate

    return {
      totalSpaces,
      availableSpaces: freeSpaces,
      occupiedSpaces,
      reservedSpaces,
      utilizationRate: totalSpaces > 0 ? (((occupiedSpaces + reservedSpaces) / totalSpaces) * 100).toFixed(1) : "0",
      statusDistribution: Object.entries(statusCount).map(([status, count]) => ({
        status,
        count,
        percentage: totalSpaces > 0 ? ((count / totalSpaces) * 100).toFixed(1) : "0",
      })),
      potentialRevenue: {
        hourly: potentialHourlyRevenue,
        daily: potentialDailyRevenue,
        monthly: potentialDailyRevenue * 30,
      },
      spaceStatusData: [
        { name: "Free", value: freeSpaces, color: "#00C49F" },
        { name: "Occupied", value: occupiedSpaces, color: "#FF8042" },
        { name: "Reserved", value: reservedSpaces, color: "#FFBB28" },
      ],
    }
  }

  const stats = calculateStats()

  return (
    <div className="h-screen w-full overflow-y-auto bg-white">
      <div className="max-w-7xl mx-auto px-6 py-8 space-y-6">

        <div className="flex justify-between items-center">
          <div>
            <h1 className="text-3xl font-bold text-gray-900">Parking Statistics</h1>
            <p className="text-gray-600 mt-1 text-base">
              View real-time statistics, revenue data, and export transaction reports
            </p>
          </div>
          {selectedZoneId && (
            <button
              onClick={refreshData}
              disabled={loading || revenueLoading || paymentsLoading}
              className="flex items-center gap-2 px-4 py-2 bg-gray-600 text-white rounded-lg hover:bg-gray-700 disabled:bg-gray-400 disabled:cursor-not-allowed transition-colors"
            >
              <RefreshCw className={`h-4 w-4 ${(loading || revenueLoading || paymentsLoading) ? 'animate-spin' : ''}`} />
              Refresh Data
            </button>
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
            <label className="block text-gray-800 font-semibold mb-3 flex items-center gap-2">
              <Filter className="h-4 w-4" />
              Select Parking Zone
            </label>
            <select
              value={selectedZoneId}
              onChange={(e) => setSelectedZoneId(e.target.value)}
              className="w-full px-4 py-2 rounded-lg border border-gray-300 focus:ring-2 focus:ring-blue-500 focus:border-blue-500 outline-none transition-colors"
            >
              <option value="">-- Select a Parking Zone --</option>
              {zones.map(zone => (
                <option key={zone.id} value={String(zone.id)}>
                  {zone.name} - {zone.location}
                </option>
              ))}
            </select>
          </div>

          <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
            <label className="block text-gray-800 font-semibold mb-3 flex items-center gap-2">
              <Calendar className="h-4 w-4" />
              Data Period
            </label>
            <select
              value={period}
              onChange={(e) => setPeriod(e.target.value)}
              className="w-full px-4 py-2 rounded-lg border border-gray-300 focus:ring-2 focus:ring-blue-500 focus:border-blue-500 outline-none transition-colors"
            >
              <option value="daily">Last 24 Hours</option>
              <option value="weekly">Last 7 Days</option>
              <option value="monthly">Last 30 Days</option>
              <option value="all">All Time</option>
            </select>
            <p className="text-sm text-gray-600 mt-2">
              Affects both revenue stats and CSV exports
            </p>
          </div>
        </div>

        <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
          <div className="flex justify-between items-center mb-4">
            <h2 className="text-xl font-bold text-black flex items-center gap-2">
              <FileText className="h-5 w-5" />
              Data Management
              <span className="text-sm font-normal text-gray-600 ml-2">
                (Period: {getPeriodDisplayLabel()})
              </span>
            </h2>
          </div>
          
          <div className="flex flex-wrap gap-4">
            <button
              onClick={exportZonePayments}
              disabled={!selectedZoneId || exportLoading || allPayments.length === 0}
              className="flex items-center gap-2 px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700 disabled:bg-gray-400 disabled:cursor-not-allowed transition-colors"
            >
              <Download className="h-4 w-4" />
              {exportLoading ? "Exporting..." : `Export ${zoneDetails?.name || "Zone"} Payments`}
              <span className="text-sm opacity-75">({allPayments.length} transactions)</span>
            </button>
            
            <button
              onClick={exportAllPayments}
              disabled={exportLoading}
              className="flex items-center gap-2 px-4 py-2 bg-green-600 text-white rounded-lg hover:bg-green-700 disabled:bg-gray-400 disabled:cursor-not-allowed transition-colors"
            >
              <Download className="h-4 w-4" />
              {exportLoading ? "Exporting..." : "Export All Park Payments"}
            </button>
          </div>
          <p className="text-sm text-gray-600 mt-3">
            CSV files include transaction details, timing information, payment amounts, and user data.
            Data is filtered by the selected period: <strong>{getPeriodDisplayLabel()}</strong>
          </p>
        </div>

        {loading && (
          <div className="text-center py-12">
            <div className="inline-block animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600"></div>
            <p className="text-gray-500 mt-3 text-lg">Loading zone details...</p>
          </div>
        )}

        {selectedZoneId && !loading && zoneDetails && stats && (
          <div className="space-y-6">

            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-4">
              <MetricCard title="Total Spaces" value={stats.totalSpaces} />
              <MetricCard title="Available" value={stats.availableSpaces} className="text-green-600" />
              <MetricCard title="Occupied" value={stats.occupiedSpaces} className="text-orange-600" />
              <MetricCard title="Reserved" value={stats.reservedSpaces} className="text-yellow-600" />
              <MetricCard title="Utilization" value={`${stats.utilizationRate}%`} className="text-blue-600" />
            </div>

            {realRevenue && (
              <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
                <h2 className="text-xl font-bold text-black mb-4">
                  Actual Revenue Data
                  <span className="text-sm font-normal text-gray-600 ml-2">
                    (Period: {getPeriodDisplayLabel()})
                  </span>
                  {revenueLoading && <span className="ml-2 text-sm text-gray-500">(Loading...)</span>}
                </h2>
                
                <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
                  <RevenueCard 
                    title="Total Revenue" 
                    value={realRevenue.totalRevenue} 
                    description={`${realRevenue.totalTransactions} transactions`}
                    className="bg-green-50 border-green-200 text-green-600" 
                  />
                  <RevenueCard 
                    title="Avg. Transaction" 
                    value={realRevenue.averageTransactionValue} 
                    description="Per payment"
                    className="bg-blue-50 border-blue-200 text-blue-600" 
                  />
                  <RevenueCard 
                    title="Transactions" 
                    value={realRevenue.totalTransactions} 
                    description="Total payments"
                    className="bg-purple-50 border-purple-200 text-purple-600" 
                  />
                  <div className="text-center p-6 rounded-lg border border-gray-200 bg-gray-50">
                    <div className="text-sm font-medium text-gray-600">Period</div>
                    <div className="text-lg font-bold text-gray-900 capitalize mt-1">{realRevenue.period}</div>
                    <div className="text-xs text-gray-500 mt-2">Data period</div>
                  </div>
                </div>
              </div>
            )}

            {allPayments.length > 0 && (
              <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
                <h2 className="text-xl font-bold text-black mb-4">
                  Recent Transactions ({allPayments.length} total)
                  <span className="text-sm font-normal text-gray-600 ml-2">
                    (Period: {getPeriodDisplayLabel()})
                  </span>
                  {paymentsLoading && <span className="ml-2 text-sm text-gray-500">(Loading...)</span>}
                </h2>
                <div className="overflow-x-auto">
                  <table className="w-full text-sm">
                    <thead>
                      <tr className="border-b border-gray-200">
                        <th className="text-left py-2 px-3">Date</th>
                        <th className="text-left py-2 px-3">Transaction ID</th>
                        <th className="text-left py-2 px-3">License Plate</th>
                        <th className="text-left py-2 px-3">Duration</th>
                        <th className="text-right py-2 px-3">Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {allPayments.slice(0, 5).map((payment) => (
                        <tr key={payment.id} className="border-b border-gray-100 hover:bg-gray-50">
                          <td className="py-2 px-3">
                            {new Date(payment.timestamp).toLocaleDateString()}
                          </td>
                          <td className="py-2 px-3 font-mono text-xs">
                            {payment.transactionId}
                          </td>
                          <td className="py-2 px-3 font-medium">
                            {payment.licensePlate}
                          </td>
                          <td className="py-2 px-3">
                            {payment.duration}
                          </td>
                          <td className="py-2 px-3 text-right font-bold text-green-600">
                            €{parseFloat(payment.amount).toFixed(2)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                {allPayments.length > 5 && (
                  <p className="text-sm text-gray-600 mt-3">
                    Showing 5 of {allPayments.length} transactions. Export CSV to see all records.
                  </p>
                )}
              </div>
            )}

            <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
              <h2 className="text-xl font-bold text-black mb-4">Potential Revenue (Based on Current Occupancy)</h2>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <RevenueCard 
                  title="Hourly Potential" 
                  value={stats.potentialRevenue.hourly} 
                  description={`${stats.occupiedSpaces + stats.reservedSpaces} × €${zoneDetails.hourlyRate}/hr`} 
                  className="bg-blue-50 border-blue-200 text-blue-600" 
                />
                <RevenueCard 
                  title="Daily Potential" 
                  value={stats.potentialRevenue.daily} 
                  description={`${stats.occupiedSpaces + stats.reservedSpaces} × €${zoneDetails.dailyRate}/day`} 
                  className="bg-green-50 border-green-200 text-green-600" 
                />
                <RevenueCard 
                  title="Monthly Potential" 
                  value={stats.potentialRevenue.monthly} 
                  description="Based on daily rate" 
                  className="bg-purple-50 border-purple-200 text-purple-600" 
                />
              </div>
            </div>

            <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
              <h2 className="text-xl font-bold text-black mb-4">Space Status Distribution</h2>
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                <ResponsiveContainer width="100%" height={300}>
                  <BarChart data={stats.spaceStatusData}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="name" />
                    <YAxis />
                    <Tooltip formatter={(v) => [`${v} spaces`, "Count"]} />
                    <Legend />
                    <Bar dataKey="value" name="Spaces">
                      {stats.spaceStatusData.map((entry, i) => (
                        <Cell key={i} fill={entry.color} />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>

                <div className="space-y-4">
                  <h3 className="text-lg font-semibold text-gray-800">Detailed Status</h3>
                  {stats.statusDistribution.map((item) => (
                    <div key={item.status} className="flex justify-between p-4 bg-gray-50 rounded-lg border">
                      <span className="capitalize text-gray-700 font-medium">{item.status.toLowerCase()}</span>
                      <div className="text-right">
                        <div className="text-lg font-bold text-gray-900">{item.count}</div>
                        <div className="text-sm text-gray-500">{item.percentage}%</div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-lg">
              <h2 className="text-xl font-bold text-black mb-4">Zone Information</h2>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <div>
                  <h3 className="text-lg font-semibold text-gray-800 mb-3">Basic Info</h3>
                  <div className="space-y-3">
                    <InfoRow label="Zone Name" value={zoneDetails.name} />
                    <InfoRow label="Location" value={zoneDetails.location} />
                    <InfoRow label="Operating Hours" value={`${zoneDetails.openTime} - ${zoneDetails.closeTime}`} />
                  </div>
                </div>
                <div>
                  <h3 className="text-lg font-semibold text-gray-800 mb-3">Rates</h3>
                  <div className="space-y-3">
                    <InfoRow label="Hourly Rate" value={`€${zoneDetails.hourlyRate}`} />
                    <InfoRow label="Daily Rate" value={`€${zoneDetails.dailyRate}`} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}

        {!selectedZoneId && !loading && (
          <div className="text-center py-16 bg-white rounded-lg border-2 border-dashed border-gray-300">
            <p className="text-gray-500 text-xl font-medium mb-2">No Zone Selected</p>
            <p className="text-gray-400">Choose a parking zone from the dropdown above to view statistics</p>
          </div>
        )}
      </div>
    </div>
  )
}

function MetricCard({ title, value, className }) {
  return (
    <div className="bg-white rounded-lg border border-gray-200 p-4 shadow-lg text-center">
      <div className="text-sm text-gray-600">{title}</div>
      <div className={`text-xl font-bold mt-1 ${className}`}>{value}</div>
    </div>
  )
}

function RevenueCard({ title, value, description, className }) {
  const formattedValue = typeof value === 'number' ? `€${value.toFixed(2)}` : value
  
  return (
    <div className={`text-center p-6 rounded-lg border ${className}`}>
      <div className="text-2xl font-bold">{formattedValue}</div>
      <div className="text-sm font-medium mt-1">{title}</div>
      <div className="text-xs opacity-75 mt-2">{description}</div>
    </div>
  )
}

function InfoRow({ label, value }) {
  return (
    <div className="flex justify-between items-center py-2 border-b border-gray-100">
      <span className="text-gray-600">{label}:</span>
      <span className="font-medium text-gray-900">{value}</span>
    </div>
  )
}

export default function SeeStats() {
  return (
    <RoleRoute requiredRoles={["admin"]}>
      <SeeStatsContent />
    </RoleRoute>
  )
}