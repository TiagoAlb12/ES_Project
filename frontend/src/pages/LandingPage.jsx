import { Button } from "../components/ui/button"
import { ArrowRight, MapPin, Clock, Shield, Search } from "lucide-react"

export default function LandingPage() {
  return (
    <div className="relative min-h-screen w-full overflow-hidden">
      <div className="absolute inset-0">
        <img src="/parkingMain.jpg" alt="Modern parking lot aerial view" className="w-full h-full object-cover" />
        <div className="absolute inset-0 bg-gradient-to-b from-black/80 via-black/60 to-black/80" />
      </div>

      <div className="relative min-h-screen flex flex-col">
        <header className="w-full px-4 sm:px-6 lg:px-8 py-4 sm:py-6 flex items-center justify-between">
          <h1 className="text-3xl sm:text-4xl lg:text-5xl font-bold tracking-tight text-white hover:opacity-90 transition-opacity cursor-pointer">
            ParkingLot
          </h1>
          <nav className="flex items-center gap-2 sm:gap-4">
            <a href="/signin">
              <Button className="bg-white text-black hover:bg-gray-100 px-4 sm:px-6 lg:px-8 py-2 sm:py-3 rounded-full font-semibold transition-all hover:scale-105 active:scale-95 text-sm sm:text-base focus:ring-2 focus:ring-white focus:ring-offset-2 focus:ring-offset-black">
                Sign in
              </Button>
            </a>
          </nav>
        </header>

        <main className="flex-1 flex flex-col items-center justify-center px-4 sm:px-6 lg:px-8 gap-8 sm:gap-12 py-12">
          <div className="text-center space-y-4 sm:space-y-6 max-w-4xl">
            <h2 className="text-4xl sm:text-5xl lg:text-6xl xl:text-7xl font-bold text-white leading-tight tracking-tight text-balance">
              Smart Parking,
              <br />
              Simplified
            </h2>
            <p className="text-lg sm:text-xl lg:text-2xl text-gray-200 font-light max-w-2xl mx-auto text-pretty">
              Reserve your spot in seconds. No hassle, no waiting.
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 sm:gap-6 max-w-3xl w-full">
            <div className="flex flex-col items-center text-center gap-2 bg-white/10 backdrop-blur-sm rounded-xl p-4 sm:p-6 border border-white/20">
              <MapPin className="h-8 w-8 sm:h-10 sm:w-10 text-white" />
              <h3 className="text-base sm:text-lg font-semibold text-white">Find Nearby</h3>
              <p className="text-xs sm:text-sm text-gray-300">Locate parking instantly</p>
            </div>
            <div className="flex flex-col items-center text-center gap-2 bg-white/10 backdrop-blur-sm rounded-xl p-4 sm:p-6 border border-white/20">
              <Clock className="h-8 w-8 sm:h-10 sm:w-10 text-white" />
              <h3 className="text-base sm:text-lg font-semibold text-white">Save Time</h3>
              <p className="text-xs sm:text-sm text-gray-300">Book in under 30 seconds</p>
            </div>
            <div className="flex flex-col items-center text-center gap-2 bg-white/10 backdrop-blur-sm rounded-xl p-4 sm:p-6 border border-white/20">
              <Shield className="h-8 w-8 sm:h-10 sm:w-10 text-white" />
              <h3 className="text-base sm:text-lg font-semibold text-white">Secure</h3>
              <p className="text-xs sm:text-sm text-gray-300">Safe and protected spots</p>
            </div>
          </div>

          <div className="flex flex-col items-center gap-4 mt-4">
            <a href="/unregister">
              <Button
                size="lg"
                className="bg-white text-black px-8 sm:px-12 py-4 sm:py-6 rounded-full font-bold text-base sm:text-lg transition-all hover:scale-110 active:scale-95 shadow-2xl group focus:ring-2 focus:ring-white focus:ring-offset-2 focus:ring-offset-black"
              >
                Quick Entry - No Account Needed
                <ArrowRight className="ml-2 sm:ml-3 h-5 w-5 sm:h-6 sm:w-6 transition-transform group-hover:translate-x-2" />
              </Button>
            </a>

            <a href="/parking-lookup">
              <Button
                variant="outline"
                className="bg-transparent border-2 border-white/40 text-white hover:bg-white/10 hover:border-white px-6 sm:px-8 py-2 sm:py-3 rounded-full font-semibold transition-all hover:scale-105 active:scale-95 backdrop-blur-sm"
              >
                <Search className="mr-2 h-4 w-4" />
                Find My Active Parking
              </Button>
            </a>
          </div>

          <p className="text-xs sm:text-sm text-gray-400 text-center max-w-md">
            Start parking immediately without registration, or create an account for additional features
          </p>
        </main>

        <footer className="pb-6 px-4 text-center">
          <p className="text-xs text-gray-500">
            Lost your parking receipt? <a href="/parking-lookup" className="text-white underline hover:text-gray-300">Recover it here</a>
          </p>
        </footer>
      </div>
    </div>
  )
}