"use client"

import { useState } from "react"
import { ArrowRight } from "lucide-react"

export default function TemporaryPass() {
  const [licensePlate, setLicensePlate] = useState("")

  const handleSubmit = (e) => {
    e.preventDefault()
    console.log("[v0] Submitting license plate:", licensePlate)
  }

  const formatLicensePlate = (value) => {
    const cleaned = value.replace(/[^A-Z0-9]/gi, "").toUpperCase()
    return cleaned
  }

  const handleChange = (e) => {
    const formatted = formatLicensePlate(e.target.value)
    setLicensePlate(formatted)
  }

  return (
    <div className="w-full h-full flex flex-col">
      <div className="flex-1 flex flex-col items-center justify-center px-6 py-12">
        <div className="w-full max-w-2xl">
          <h2 className="text-3xl font-bold text-black mb-2">Insert license plate</h2>
          <p className="text-gray-600 mb-8">Enter the vehicle license plate number</p>

          <form onSubmit={handleSubmit} className="flex gap-3">
            <input
              type="text"
              value={licensePlate}
              onChange={handleChange}
              placeholder="AA-00-BB"
              className="flex-1 px-6 py-4 text-lg border-2 border-gray-300 rounded-lg focus:border-black focus:outline-none transition-colors"
              maxLength={8}
            />
            <button
              type="submit"
              className="bg-black text-white px-8 py-4 rounded-lg hover:bg-gray-800 transition-colors flex items-center gap-2 font-semibold"
            >
              Submit
              <ArrowRight className="h-5 w-5" />
            </button>
          </form>
        </div>
      </div>

      <div className="relative w-full min-h-[400px] flex-1">
        <img src="/parkingMain.jpg" alt="Parking lot interior" className="w-full h-full object-cover" />
        <div className="absolute inset-0 bg-gradient-to-t from-black/50 to-transparent" />
      </div>
    </div>
  )
}
