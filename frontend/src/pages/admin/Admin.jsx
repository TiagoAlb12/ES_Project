import { useState } from "react";
import Header from "../../components/ui/Header";
import Home from "./Home";
import SeeStats from "./SeeStats";
import Park from "./Park";
import CreatePark from "./CreatePark";
import EditPark from "./EditPark"; 
import TemporaryPass from "./TemporaryPass";
import Gate from "./Gate";

export default function Admin() {
  const [activePage, setActivePage] = useState("home");
  const [selectedParkId, setSelectedParkId] = useState(null); 

  const renderContent = () => {
    switch (activePage) {
      case "stats":
        return <SeeStats />;
      case "parks":
        return <Park setActivePage={setActivePage} setSelectedParkId={setSelectedParkId} />;
      case "create":
        return <CreatePark setActivePage={setActivePage} />;
      case "edit":
        return <EditPark setActivePage={setActivePage} parkId={selectedParkId} />;
      case "temporary":
        return <TemporaryPass />;
      case "gate":
        return <Gate />;
      default:
        return <Home />;
    }
  };

  return (
    <div className="flex flex-col h-screen bg-white">
      <Header />

      <div className="flex flex-1 overflow-hidden">
        <div className="w-48 bg-gray-300 p-4 flex flex-col gap-3">
          {[
            { id: "home", label: "Home" },
            { id: "stats", label: "See Stats" },
            { id: "parks", label: "Parks" },
            { id: "create", label: "Create Park" },
            { id: "temporary", label: "Temporary Pass" },
            { id: "gate", label: "Gate" },
          ].map(({ id, label }) => (
            <button
              key={id}
              onClick={() => setActivePage(id)}
              className={`w-full py-3 px-4 rounded font-semibold transition-all ${
                activePage === id
                  ? "bg-gray-600 text-white"
                  : "bg-gray-400 text-white hover:bg-gray-500"
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div
          className={`flex-1 bg-white flex flex-col overflow-y-auto ${
            activePage === "temporary" ? "" : "justify-center items-center px-6 sm:px-8 py-12"
          }`}
        >
          {renderContent()}
        </div>
      </div>
    </div>
  );
}