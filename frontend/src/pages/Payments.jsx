import { useState, useEffect } from "react";
import { Button } from "../components/ui/button";
import { Card } from "../components/ui/card";
import Navbar from "../components/ui/Navbar";
import { useAuth } from "../hooks/useAuth";
import {
  MapPin,
  Car,
  Calendar,
  Clock,
  Euro,
  Download,
  FileText,
  Filter,
  ChevronDown,
  Receipt,
  ArrowLeft,
  Trash2,
  Loader2,
  AlertCircle,
} from "lucide-react";
import CustomAlert from "../components/ui/alert";
import { trace, SpanStatusCode } from '@opentelemetry/api'; 
import logger from '../observability/logger'; 

const tracer = trace.getTracer('parking-app-tracer');

export default function PaymentHistory() {
  const { token } = useAuth();
  const [payments, setPayments] = useState([]);
  const [filteredPayments, setFilteredPayments] = useState([]);
  const [filterMonth, setFilterMonth] = useState("all");
  const [selectedZone, setSelectedZone] = useState("all");
  const [sortOrder, setSortOrder] = useState("desc");
  const [expandedId, setExpandedId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [showAlert, setShowAlert] = useState(false);
  const [alertMessage, setAlertMessage] = useState("");

  useEffect(() => {
    logger.logPageView('payment_history_viewed');
    const fetchPayments = async () => {
      if (!token) {
        setLoading(false);
        return;
      }

      const span = tracer.startSpan('fetch_payment_history'); 

      try {
        const response = await fetch("/api/payments", {
          headers: {
            Authorization: `Bearer ${token}`,
            "Content-Type": "application/json",
          },
        });

        if (response.ok) {
          const data = await response.json();
          console.log("📋 Payments loaded:", data.length);
          setPayments(data);
          setFilteredPayments(data);
          span.setAttribute('payments.count', data.length);
          span.setStatus({ code: SpanStatusCode.OK }); 
          logger.logEvent('payments_fetch_success', { 'count': data.length }); 
        } else {
          span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to fetch payments' }); 
          throw new Error("Failed to fetch payments");
        }
      } catch (err) {
        console.error("Error fetching payments:", err);
        setError("Failed to load payment history");
        span.recordException(err); 
        span.setStatus({ code: SpanStatusCode.ERROR, message: err.message }); 
        logger.logError(err, { 'error.context': 'fetch_payment_history_api' }); 
      } finally {
        setLoading(false);
        span.end(); 
      }
    };

    fetchPayments();
  }, [token]);

  const getAvailableMonths = () => {
    const months = new Set();
    payments.forEach((p) => {
      const date = new Date(p.timestamp);
      const monthKey = `${date.getFullYear()}-${String(
        date.getMonth() + 1
      ).padStart(2, "0")}`;
      months.add(monthKey);
    });
    return Array.from(months).sort().reverse();
  };

  const getAvailableZones = () => {
    const zones = new Set(payments.map((p) => p.zoneName));
    return Array.from(zones).sort();
  };

  useEffect(() => {
    let filtered = [...payments];

    if (filterMonth !== "all") {
      const [year, month] = filterMonth.split("-");
      filtered = filtered.filter((p) => {
        const date = new Date(p.timestamp);
        return (
          date.getFullYear() === parseInt(year) &&
          date.getMonth() + 1 === parseInt(month)
        );
      });
    }

    if (selectedZone !== "all") {
      filtered = filtered.filter((p) => p.zoneName === selectedZone);
    }

    filtered.sort((a, b) => {
      const dateA = new Date(a.timestamp);
      const dateB = new Date(b.timestamp);
      return sortOrder === "desc" ? dateB - dateA : dateA - dateB;
    });

    setFilteredPayments(filtered);
  }, [payments, filterMonth, sortOrder, selectedZone]);

  const downloadReceipt = (payment) => {
    logger.logFeatureUsage('download_individual_receipt', { 'payment.id': payment.id });
    const receiptText = `
═══════════════════════════════════════
       PARKING PAYMENT RECEIPT
═══════════════════════════════════════

Transaction ID: ${payment.transactionId}
Date: ${new Date(payment.timestamp).toLocaleDateString()}
Time: ${new Date(payment.timestamp).toLocaleTimeString()}

───────────────────────────────────────
PARKING DETAILS
───────────────────────────────────────
Zone:           ${payment.zoneName}
Location:       ${payment.zoneLocation}
License Plate:  ${payment.licensePlate}

───────────────────────────────────────
TIME & DURATION
───────────────────────────────────────
Entry Time:     ${new Date(payment.entryTime).toLocaleString()}
Exit Time:      ${new Date(payment.exitTime).toLocaleString()}
Duration:       ${payment.duration}

───────────────────────────────────────
PAYMENT DETAILS
───────────────────────────────────────
Hourly Rate:    €${payment.hourlyRate.toFixed(2)}/hour
Total Amount:   €${payment.amount.toFixed(2)}
Payment Method: ${payment.paymentMethod}
Auth Code:      ${payment.authorizationCode}

═══════════════════════════════════════
    Thank you for parking with us!
═══════════════════════════════════════
    `;

    const blob = new Blob([receiptText], { type: "text/plain" });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `receipt-${payment.licensePlate}-${payment.transactionId}.txt`;
    link.click();
    window.URL.revokeObjectURL(url);
  };

  const downloadAllAsCSV = () => {
    logger.logFeatureUsage('download_all_receipts_csv', { 'filtered.count': filteredPayments.length }); 
    const headers = [
      "Date",
      "Transaction ID",
      "Zone",
      "Location",
      "License Plate",
      "Entry Time",
      "Exit Time",
      "Duration",
      "Rate (€/h)",
      "Amount (€)",
      "Payment Method",
    ];

    const rows = filteredPayments.map((p) => [
      new Date(p.timestamp).toLocaleDateString(),
      p.transactionId,
      p.zoneName,
      p.zoneLocation,
      p.licensePlate,
      new Date(p.entryTime).toLocaleString(),
      new Date(p.exitTime).toLocaleString(),
      p.duration,
      p.hourlyRate.toFixed(2),
      p.amount.toFixed(2),
      p.paymentMethod,
    ]);

    const csvContent = [
      headers.join(","),
      ...rows.map((row) => row.map((cell) => `"${cell}"`).join(",")),
    ].join("\n");

    const blob = new Blob([csvContent], { type: "text/csv" });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `payment-history-${Date.now()}.csv`;
    link.click();
    window.URL.revokeObjectURL(url);
  };

  const deletePayment = async (paymentId) => {
    logger.logClick('delete_payment_button', 'payment_action', { 'payment.id': paymentId }); 

    if (!window.confirm("Are you sure you want to delete this receipt?")) return;

    const span = tracer.startSpan('delete_payment_transaction', { 
        attributes: { 'payment.id': paymentId }
    });
    logger.logTransactionStart('payment_delete_attempt', { 'payment.id': paymentId }); 

    try {
      const response = await fetch(`/api/payments/${paymentId}`, {
        method: "DELETE",
        headers: { Authorization: `Bearer ${token}` },
      });

      if (response.ok || response.status === 204) {
        const updated = payments.filter((p) => p.id !== paymentId);
        setPayments(updated);
        setAlertMessage("Receipt deleted successfully.");
        setShowAlert(true);
        span.setStatus({ code: SpanStatusCode.OK }); 
        logger.logTransactionSuccess('payment_delete_success', { 'payment.id': paymentId }); 
      } else {
        span.setStatus({ code: SpanStatusCode.ERROR, message: 'Failed to delete payment' }); 
        throw new Error("Failed to delete payment");
      }
    } catch (err) {
      console.error("Error deleting payment:", err);
      setAlertMessage(err.message || "Failed to delete payment. Please try again.");
      setShowAlert(true);
      span.recordException(err); 
      span.setStatus({ code: SpanStatusCode.ERROR, message: err.message }); 
      logger.logTransactionFailure('payment_delete_failed', { 'payment.id': paymentId, 'error.message': err.message }); 
    } finally {
      span.end(); 
    }
  };

  const totalSpent = filteredPayments.reduce((sum, p) => sum + p.amount, 0);

  const averageDuration =
    filteredPayments.length > 0
      ? (() => {
          const totalMinutes = filteredPayments.reduce((sum, p) => {
            const start = new Date(p.entryTime);
            const end = new Date(p.exitTime);
            return sum + (end - start) / 60000;
          }, 0);
          const avgMins = totalMinutes / filteredPayments.length;
          const hours = Math.floor(avgMins / 60);
          const mins = Math.round(avgMins % 60);
          return `${hours > 0 ? hours + "h " : ""}${mins}m`;
        })()
      : "0m";

  if (loading) {
    return (
      <div className="min-h-screen bg-gradient-to-br from-slate-50 via-blue-50 to-slate-100">
        <Navbar />
        <div className="flex items-center justify-center py-20">
          <div className="text-center">
            <Loader2 className="h-12 w-12 animate-spin text-gray-400 mx-auto mb-4" />
            <p className="text-gray-600">Loading payment history...</p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-blue-50 to-slate-100">
      <CustomAlert
        icon={alertMessage.includes("Failed") ? "❌" : "✅"}
        title={alertMessage.includes("Failed") ? "Error" : "Success"}
        message={alertMessage}
        onClose={() => setShowAlert(false)}
        isVisible={showAlert}
      />

      <Navbar />

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <button
            onClick={() => {
              logger.logClick('back_to_reservations_button', 'navigation');
              window.location.href = "/reservations";
            }}
            className="mb-4 text-gray-600 hover:text-black flex items-center gap-2 font-medium transition-colors"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to Reservations
          </button>

          <div className="text-center">
            <div className="inline-flex items-center justify-center w-16 h-16 bg-blue-500 rounded-full mb-4">
              <Receipt className="h-8 w-8 text-white" />
            </div>
            <h1 className="text-4xl font-bold text-gray-900 mb-2">
              Payment History
            </h1>
            <p className="text-gray-600">
              View and download your parking payment receipts
            </p>
          </div>
        </div>

        {error && (
          <div className="mb-6 p-4 bg-red-50 border-2 border-red-200 rounded-lg flex items-start gap-3 max-w-4xl mx-auto">
            <AlertCircle className="h-5 w-5 text-red-600 flex-shrink-0 mt-0.5" />
            <div>
              <p className="font-semibold text-red-900">Error</p>
              <p className="text-sm text-red-700">{error}</p>
            </div>
          </div>
        )}

        {payments.length > 0 && (
          <Card className="p-6 mb-6 max-w-4xl mx-auto border-2 border-blue-200">
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-4 text-center">
              <div>
                <p className="text-sm text-gray-600 mb-1">Total Payments</p>
                <p className="text-3xl font-bold text-gray-900">
                  {filteredPayments.length}
                </p>
              </div>
              <div>
                <p className="text-sm text-gray-600 mb-1">Total Spent</p>
                <p className="text-3xl font-bold text-green-600">
                  €{totalSpent.toFixed(2)}
                </p>
              </div>
              <div>
                <p className="text-sm text-gray-600 mb-1">Avg Per Session</p>
                <p className="text-3xl font-bold text-blue-600">
                  €
                  {filteredPayments.length > 0
                    ? (totalSpent / filteredPayments.length).toFixed(2)
                    : "0.00"}
                </p>
              </div>
              <div>
                <p className="text-sm text-gray-600 mb-1">Avg Duration</p>
                <p className="text-3xl font-bold text-indigo-600">
                  {averageDuration}
                </p>
              </div>
            </div>
          </Card>
        )}

        {payments.length > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-4 mb-6 max-w-4xl mx-auto">
            <div className="flex flex-wrap items-center gap-3">
              <div className="flex items-center gap-2">
                <Filter className="h-4 w-4 text-gray-600" />
                <select
                  value={filterMonth}
                  onChange={(e) => setFilterMonth(e.target.value)}
                  className="border border-gray-300 rounded-lg px-3 py-2 text-sm bg-white shadow-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="all">All Months</option>
                  {getAvailableMonths().map((month) => {
                    const [year, monthNum] = month.split("-");
                    const date = new Date(year, monthNum - 1);
                    return (
                      <option key={month} value={month}>
                        {date.toLocaleDateString("en-US", {
                          month: "long",
                          year: "numeric",
                        })}
                      </option>
                    );
                  })}
                </select>
              </div>

              <div className="flex items-center gap-2">
                <MapPin className="h-4 w-4 text-gray-600" />
                <select
                  value={selectedZone}
                  onChange={(e) => setSelectedZone(e.target.value)}
                  className="border border-gray-300 rounded-lg px-3 py-2 text-sm bg-white shadow-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="all">All Zones</option>
                  {getAvailableZones().map((zone) => (
                    <option key={zone} value={zone}>
                      {zone}
                    </option>
                  ))}
                </select>
              </div>

              <div className="flex items-center gap-2">
                <ChevronDown className="h-4 w-4 text-gray-600" />
                <select
                  value={sortOrder}
                  onChange={(e) => setSortOrder(e.target.value)}
                  className="border border-gray-300 rounded-lg px-3 py-2 text-sm bg-white shadow-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="desc">Newest First</option>
                  <option value="asc">Oldest First</option>
                </select>
              </div>
            </div>

            <Button
              onClick={downloadAllAsCSV}
              variant="outline"
              className="flex items-center gap-2"
            >
              <Download className="h-4 w-4" />
              Export All (CSV)
            </Button>
          </div>
        )}

        {filteredPayments.length === 0 ? (
          <Card className="p-12 text-center max-w-2xl mx-auto">
            <FileText className="h-16 w-16 text-gray-400 mx-auto mb-4" />
            <h3 className="text-2xl font-bold text-gray-900 mb-2">
              No Payment History
            </h3>
            <p className="text-gray-600 mb-6">
              {payments.length === 0
                ? "You haven't made any parking payments yet."
                : "No payments found for the selected period or zone."}
            </p>
            {payments.length === 0 && (
              <Button
                onClick={() => (window.location.href = "/dashboard")}
                className="bg-blue-600 hover:bg-blue-700"
              >
                Make Your First Reservation
              </Button>
            )}
          </Card>
        ) : (
          <div className="space-y-4 max-w-4xl mx-auto">
            {filteredPayments.map((payment) => (
              <Card
                key={payment.id}
                className="p-6 hover:shadow-lg transition-all border-2 border-gray-200"
              >
                <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
                  <div className="flex-1">
                    <div className="flex items-start gap-4">
                      <div className="flex items-center justify-center w-12 h-12 bg-green-100 rounded-lg">
                        <Receipt className="h-6 w-6 text-green-600" />
                      </div>

                      <div className="flex-1">
                        <div className="flex items-center gap-2 mb-2">
                          <h3 className="text-lg font-bold text-gray-900">
                            {payment.zoneName}
                          </h3>
                          <span className="text-xs bg-green-100 text-green-800 px-2 py-1 rounded font-semibold">
                            PAID
                          </span>
                        </div>

                        <div className="space-y-1 text-sm text-gray-600">
                          <div className="flex items-center gap-2">
                            <MapPin className="h-4 w-4 text-gray-400" />
                            <span>{payment.zoneLocation}</span>
                          </div>

                          <div className="flex items-center gap-2">
                            <Car className="h-4 w-4 text-gray-400" />
                            <span className="font-mono font-semibold">
                              {payment.licensePlate}
                            </span>
                          </div>

                          <div className="flex items-center gap-2">
                            <Calendar className="h-4 w-4 text-gray-400" />
                            <span>
                              {new Date(payment.timestamp).toLocaleDateString()}
                            </span>
                            <span className="text-gray-400">•</span>
                            <Clock className="h-4 w-4 text-gray-400" />
                            <span>
                              {new Date(payment.timestamp).toLocaleTimeString()}
                            </span>
                          </div>
                        </div>
                      </div>
                    </div>

                    {expandedId === payment.id && (
                      <div className="mt-4 pt-4 border-t border-gray-200 space-y-2 text-sm">
                        <div className="grid grid-cols-2 gap-2">
                          <div>
                            <p className="text-gray-500">Transaction ID</p>
                            <p className="font-mono text-xs">
                              {payment.transactionId}
                            </p>
                          </div>
                          <div>
                            <p className="text-gray-500">Duration</p>
                            <p className="font-semibold">{payment.duration}</p>
                          </div>
                          <div>
                            <p className="text-gray-500">Entry Time</p>
                            <p>
                              {new Date(
                                payment.entryTime
                              ).toLocaleString()}
                            </p>
                          </div>
                          <div>
                            <p className="text-gray-500">Exit Time</p>
                            <p>{new Date(payment.exitTime).toLocaleString()}</p>
                          </div>
                          <div>
                            <p className="text-gray-500">Payment Method</p>
                            <p>{payment.paymentMethod}</p>
                          </div>
                        </div>
                      </div>
                    )}
                  </div>

                  <div className="flex flex-col items-end gap-2 min-w-[100px]">
                    <div className="flex items-center gap-1">
                      <Euro className="h-4 w-4 text-green-600" />
                      <span className="text-xl font-bold text-green-600">
                        €{payment.amount.toFixed(2)}
                      </span>
                    </div>

                    <Button
                      variant="outline"
                      size="sm"
                      className="flex items-center gap-2 w-full"
                      onClick={() =>
                        setExpandedId(
                          expandedId === payment.id ? null : payment.id
                        )
                      }
                    >
                      <FileText className="h-4 w-4" />
                      {expandedId === payment.id ? "Hide Details" : "Details"}
                    </Button>

                    <Button
                      variant="outline"
                      size="sm"
                      className="flex items-center gap-2 w-full"
                      onClick={() => downloadReceipt(payment)}
                    >
                      <Download className="h-4 w-4" />
                      Receipt
                    </Button>

                    <Button
                      variant="outline"
                      size="sm"
                      className="flex items-center gap-2 text-red-600 hover:text-red-700 hover:bg-red-50 w-full"
                      onClick={() => deletePayment(payment.id)}
                    >
                      <Trash2 className="h-4 w-4" />
                      Delete
                    </Button>
                  </div>
                </div>
              </Card>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}