import React from "react";
import ReactDOM from "react-dom/client";
import { BrowserRouter, Routes, Route } from "react-router-dom";
import { ReactKeycloakProvider } from "@react-keycloak/web";
import keycloak from "./auth/keycloak";
import Dashboard from "./pages/Dashboard";
import CarList from "./pages/CarList";
import CarForm from "./pages/CarForm";
import Reservations from "./pages/Reservations";
import Payments from "./pages/Payments";
import Unregister from "./pages/Unregister";
import SignIn from "./pages/SignIn";
import LandingPage from "./pages/LandingPage";
import PaytoLeave from "./pages/PaytoLeave";
import Unauthorized from "./pages/Unauthorized";
import Wallet from "./pages/Wallet";
import ActiveParking from "./pages/ActiveParking";
import SubscriptionPayment from "./pages/SubscriptionPayment";
import RenewSubscription from "./pages/RenewSubscription";
import Admin from "./pages/admin/Admin";
import AdminHome from "./pages/admin/Home";
import SeeStats from "./pages/admin/SeeStats";
import CreatePark from "./pages/admin/CreatePark";
import TemporaryPass from "./pages/admin/TemporaryPass";
import Gate from "./pages/admin/Gate";
import Park from "./pages/admin//Park";
import EditPark from "./pages/admin//EditPark";
import ActiveParkingReceipt from "./pages/ActiveParkingReceipt";
import ParkingLookup from "./pages/ParkingLookup";
import "./index.css";
import SubscriptionPlans from "./pages/SubscriptionPlans";
import ChatbotWidget from "./components/ChatbotWidget";
import { ToastContainer } from "react-toastify";
import "react-toastify/dist/ReactToastify.css";

import "./observability/telemetry";
import logger from "./observability/logger";

import { meter } from "./observability/telemetry";
import { initWebVitals } from "./observability/webVitals";

console.log('🔧 Initializing Web Vitals with meter:', meter ? 'Available' : 'NOT Available');
initWebVitals(meter);

window.addEventListener("error", (event) => {
  logger.logError(event.error || new Error("Unknown error"), {
    "error.filename": event.filename,
    "error.lineno": event.lineno,
    "error.colno": event.colno,
  });
});

window.addEventListener("unhandledrejection", (event) => {
  logger.logError(new Error(event.reason || "Unhandled rejection"), {
    "error.type": "unhandled_rejection",
  });
});

const LoadingScreen = () => (
  <div className="min-h-screen flex items-center justify-center bg-gray-50">
    <div className="text-center">
      <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-black mx-auto mb-4"></div>
      <p className="text-gray-600">Loading application...</p>
    </div>
  </div>
);

const ErrorScreen = ({ error }) => (
  <div className="min-h-screen flex items-center justify-center bg-gray-50">
    <div className="text-center max-w-md p-6 bg-white rounded-lg shadow-lg">
      <h2 className="text-xl font-bold text-red-600 mb-4">
        Authentication Error
      </h2>
      <p className="text-gray-600 mb-4">
        Unable to initialize authentication service.
      </p>
      <button
        onClick={() => window.location.reload()}
        className="bg-black text-white px-6 py-2 rounded-full font-semibold hover:bg-gray-800"
      >
        Retry
      </button>
      <details className="mt-4 text-left">
        <summary className="cursor-pointer text-sm text-gray-500">
          Technical Details
        </summary>
        <pre className="mt-2 text-xs text-gray-400 overflow-auto max-h-40">
          {error?.message}
        </pre>
      </details>
    </div>
  </div>
);

let tokenRefreshTimeout = null;

const handleTokenRefresh = (keycloak) => {
  if (tokenRefreshTimeout) {
    clearTimeout(tokenRefreshTimeout);
  }

  tokenRefreshTimeout = setTimeout(() => {
    keycloak
      .updateToken(30)
      .then(() => {
        console.log("Token refreshed successfully");
      })
      .catch(() => {
        console.error("Failed to refresh token");
      });
  }, 1000);
};

ReactDOM.createRoot(document.getElementById("root")).render(
  <React.StrictMode>
    <ReactKeycloakProvider
      authClient={keycloak}
      initOptions={{
        onLoad: "check-sso",
        silentCheckSsoRedirectUri:
          window.location.origin + "/silent-check-sso.html",
        checkLoginIframe: true,
        checkLoginIframeInterval: 5,
        pkceMethod: "S256",
      }}
      LoadingComponent={<LoadingScreen />}
      onEvent={(event, error) => {
        console.log("Keycloak event:", event);

        if (event === "onAuthSuccess" || event === "onAuthLogin") {
          logger.logUserAction("auth_success", {
            "auth.event": event,
          });
        }

        if (event === "onAuthError") {
          logger.logError(error || new Error("Auth error"), {
            "auth.event": event,
            "error.context": "keycloak_authentication",
          });
        }

        if (event === "onAuthLogout") {
          logger.logUserAction("auth_logout");
          localStorage.clear();
          sessionStorage.clear();
        }

        if (event === "onTokenExpired") {
          handleTokenRefresh(keycloak);
        }

        if (
          event === "onAuthRefreshSuccess" ||
          event === "onAuthRefreshError"
        ) {
          console.log(
            `Token refresh ${
              event === "onAuthRefreshSuccess" ? "succeeded" : "failed"
            }`
          );
        }
      }}
      onTokens={(tokens) => {
        console.log("Tokens updated");
      }}
    >
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/signin" element={<SignIn />} />
          <Route path="/unregister" element={<Unregister />} />
          <Route path="/unauthorized" element={<Unauthorized />} />
          <Route path="/wallet" element={<Wallet />} />
          <Route path="/client-pay" element={<ActiveParking />} />
          <Route path="/subscription-plans" element={<SubscriptionPlans />} />
          <Route
            path="/subscription-payment"
            element={<SubscriptionPayment />}
          />
          <Route
            path="/renew-subscription"
            element={<RenewSubscription />}
          />

          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/cars" element={<CarList />} />
          <Route path="/reservations" element={<Reservations />} />
          <Route path="/payments" element={<Payments />} />
          <Route path="/car-form" element={<CarForm />} />
          <Route path="/car-form/:id" element={<CarForm />} />
          <Route path="/paytoleave" element={<PaytoLeave />} />
          <Route path="/active-parking" element={<ActiveParkingReceipt />} />
          <Route path="/parking-lookup" element={<ParkingLookup />} />

          <Route path="/ad" element={<Admin />} />
          <Route path="/ad/home" element={<AdminHome />} />
          <Route path="/ad/stats" element={<SeeStats />} />
          <Route path="/ad/create" element={<CreatePark />} />
          <Route path="/ad/temporary" element={<TemporaryPass />} />
          <Route path="/ad/gate" element={<Gate />} />
          <Route path="/ad/parks" element={<Admin />} />
          <Route path="/ad/edit/:id" element={<EditPark />} />
        </Routes>

        <ChatbotWidget />
        
        <ToastContainer
          position="top-right"
          autoClose={3000}
          hideProgressBar={false}
          newestOnTop
          closeOnClick
          rtl={false}
          pauseOnFocusLoss
          draggable
          pauseOnHover
          theme="light"
        />
      </BrowserRouter>
    </ReactKeycloakProvider>
  </React.StrictMode>
);