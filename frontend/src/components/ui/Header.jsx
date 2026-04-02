import { User } from 'lucide-react';

export default function Header() {
  return (
    <header className="bg-white border-b border-gray-200 px-4 sm:px-6 lg:px-8 py-4 sticky top-0 z-10 shadow-sm">
      <div className="flex items-center justify-between max-w-7xl mx-auto">
        <a href="/dashboard">
          <h1 className="text-2xl sm:text-3xl lg:text-4xl font-black tracking-tighter text-black cursor-pointer hover:opacity-80 transition-opacity">
            ParkingLot
          </h1>
        </a>
        <div className="flex items-center gap-3 sm:gap-6">
          <button className="border-2 border-black hover:bg-black hover:text-white transition-all bg-transparent focus:ring-2 focus:ring-black focus:ring-offset-2 px-4 py-2 flex items-center gap-2 rounded">
            <User className="h-4 w-4 sm:mr-2" />
            <span className="hidden sm:inline font-medium">Admin</span>
          </button>
        </div>
      </div>
    </header>
  );
}