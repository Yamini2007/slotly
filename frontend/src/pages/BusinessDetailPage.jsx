import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import api, { extractApiError } from '../api/client'
import { useAuth } from '../context/AuthContext'
import {
  dayName,
  formatDateTimeInZone,
  formatShortTime,
  formatTimeInZone,
  getBrowserTimeZone,
  todayInTimeZone,
} from '../utils/time'

export default function BusinessDetailPage() {
  const { businessId } = useParams()
  const navigate = useNavigate()
  const { user, isAuthenticated, isCustomer } = useAuth()

  const [detail, setDetail] = useState(null)
  const [selectedServiceId, setSelectedServiceId] = useState(null)
  const [selectedDate, setSelectedDate] = useState('')
  const [slots, setSlots] = useState([])
  const [selectedSlot, setSelectedSlot] = useState(null)
  const [notes, setNotes] = useState('')
  const [loading, setLoading] = useState(true)
  const [slotsLoading, setSlotsLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [bookingSuccess, setBookingSuccess] = useState(null)

  const userTimeZone = user?.timeZone || getBrowserTimeZone()

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    api
      .get(`/businesses/${businessId}`)
      .then((res) => {
        if (!active) return
        setDetail(res.data)
        const firstService = res.data.services?.[0]
        if (firstService) {
          setSelectedServiceId(firstService.id)
        }
        setSelectedDate(todayInTimeZone(res.data.business?.timeZone))
      })
      .catch((err) => {
        if (active) setError(extractApiError(err).message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [businessId])

  const loadSlots = async (svcId, dateStr) => {
    if (!svcId || !dateStr) return
    setSlotsLoading(true)
    setSelectedSlot(null)
    try {
      const res = await api.get(`/businesses/${businessId}/slots`, {
        params: { serviceId: svcId, date: dateStr },
      })
      setSlots(Array.isArray(res.data) ? res.data : [])
    } catch (err) {
      setError(extractApiError(err).message)
      setSlots([])
    } finally {
      setSlotsLoading(false)
    }
  }

  useEffect(() => {
    if (selectedServiceId && selectedDate) {
      loadSlots(selectedServiceId, selectedDate)
    }
  }, [businessId, selectedServiceId, selectedDate])

  const handleBook = async () => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: `/businesses/${businessId}` } })
      return
    }
    if (!selectedServiceId || !selectedSlot) return

    setError('')
    setBookingSuccess(null)
    setSubmitting(true)
    try {
      const res = await api.post('/bookings', {
        businessId: Number(businessId),
        serviceId: selectedServiceId,
        startTime: selectedSlot.startTime,
        notes: notes.trim() || null,
      })
      setBookingSuccess(res.data)
      setNotes('')
      await loadSlots(selectedServiceId, selectedDate)
    } catch (err) {
      setError(extractApiError(err).message)
      await loadSlots(selectedServiceId, selectedDate)
    } finally {
      setSubmitting(false)
    }
  }

  if (loading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-10 text-sm text-slate-500">
        Loading business details...
      </main>
    )
  }

  if (!detail) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-10">
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          {error || 'Business not found.'}
        </div>
      </main>
    )
  }

  const { business, services, workingHours, holidays } = detail
  const showDualZones = userTimeZone && userTimeZone !== business.timeZone

  return (
    <main className="mx-auto max-w-6xl px-4 py-8 space-y-6">
      <Link to="/" className="inline-block text-sm font-medium text-indigo-600 hover:underline">
        ← Back to all businesses
      </Link>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
              {business.category}
            </span>
            <h1 className="mt-2 text-2xl font-bold text-slate-900">{business.name}</h1>
            {business.description && (
              <p className="mt-2 max-w-2xl text-sm text-slate-600">{business.description}</p>
            )}
            <p className="mt-3 text-xs text-slate-500">
              {business.address ? `${business.address}, ` : ''}
              {business.city} · Business Time Zone: <strong>{business.timeZone}</strong>
            </p>
          </div>
        </div>
      </section>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {bookingSuccess && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          Booking confirmed for <strong>{bookingSuccess.serviceName}</strong> on{' '}
          {formatDateTimeInZone(bookingSuccess.startTime, userTimeZone)}.{' '}
          <Link to="/my-bookings" className="font-semibold underline">
            View My Bookings
          </Link>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2 space-y-6">
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-slate-900">1. Choose a Service</h2>
            {services.length === 0 ? (
              <p className="mt-3 text-sm text-slate-500">No active services available yet.</p>
            ) : (
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {services.map((svc) => {
                  const selected = svc.id === selectedServiceId
                  return (
                    <button
                      key={svc.id}
                      type="button"
                      onClick={() => setSelectedServiceId(svc.id)}
                      className={`rounded-xl border p-4 text-left transition ${
                        selected
                          ? 'border-indigo-600 bg-indigo-50/50 ring-1 ring-indigo-600'
                          : 'border-slate-200 hover:border-slate-300'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-slate-900">{svc.name}</span>
                        <span className="text-sm font-bold text-indigo-700">${svc.price}</span>
                      </div>
                      {svc.description && (
                        <p className="mt-1 text-xs text-slate-600">{svc.description}</p>
                      )}
                      <p className="mt-2 text-xs font-medium text-slate-500">
                        {svc.durationMinutes} minutes
                      </p>
                    </button>
                  )
                })}
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-lg font-bold text-slate-900">2. Pick Date & Time Slot</h2>
              <div>
                <label htmlFor="slot-date" className="mr-2 text-xs font-medium text-slate-600">
                  Date ({business.timeZone})
                </label>
                <input
                  id="slot-date"
                  type="date"
                  value={selectedDate}
                  onChange={(e) => setSelectedDate(e.target.value)}
                  className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>
            </div>

            {slotsLoading ? (
              <p className="text-sm text-slate-500">Loading available slots...</p>
            ) : slots.length === 0 ? (
              <p className="rounded-xl bg-slate-50 p-4 text-sm text-slate-600">
                No available slots on {selectedDate}. Try another date.
              </p>
            ) : (
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 md:grid-cols-4">
                {slots.map((slot) => {
                  const active = selectedSlot?.startTime === slot.startTime
                  return (
                    <button
                      key={slot.startTime}
                      type="button"
                      onClick={() => setSelectedSlot(slot)}
                      className={`rounded-lg border px-3 py-2 text-center text-sm transition ${
                        active
                          ? 'border-indigo-600 bg-indigo-600 font-semibold text-white'
                          : 'border-slate-200 bg-white text-slate-800 hover:border-indigo-300'
                      }`}
                    >
                      <div>{formatTimeInZone(slot.startTime, business.timeZone)}</div>
                      {showDualZones && (
                        <div className={`text-[11px] ${active ? 'text-indigo-100' : 'text-slate-500'}`}>
                          You: {formatTimeInZone(slot.startTime, userTimeZone)}
                        </div>
                      )}
                    </button>
                  )
                })}
              </div>
            )}

            {selectedSlot && (
              <div className="mt-4 space-y-3 border-t border-slate-100 pt-4">
                <div className="rounded-xl bg-slate-50 p-3 text-xs text-slate-700 space-y-1">
                  <p>
                    <strong>Business time:</strong>{' '}
                    {formatDateTimeInZone(selectedSlot.startTime, business.timeZone)}
                  </p>
                  {showDualZones && (
                    <p>
                      <strong>Your time ({userTimeZone}):</strong>{' '}
                      {formatDateTimeInZone(selectedSlot.startTime, userTimeZone)}
                    </p>
                  )}
                </div>

                <div>
                  <label htmlFor="booking-notes" className="block text-xs font-medium text-slate-700">
                    Notes for the business (optional)
                  </label>
                  <input
                    id="booking-notes"
                    type="text"
                    maxLength={500}
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    placeholder="Any preferences or special requests..."
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>

                {isAuthenticated && !isCustomer ? (
                  <p className="text-xs font-medium text-amber-700">
                    Logged in as an OWNER account. Sign in with a CUSTOMER account to book appointments.
                  </p>
                ) : (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={handleBook}
                    className="w-full rounded-lg bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                  >
                    {!isAuthenticated
                      ? 'Log in to Book Appointment'
                      : submitting
                        ? 'Confirming booking...'
                        : 'Confirm Booking'}
                  </button>
                )}
              </div>
            )}
          </section>
        </div>

        <aside className="space-y-6">
          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h3 className="font-bold text-slate-900">Weekly Hours</h3>
            <ul className="mt-3 space-y-2 text-sm">
              {workingHours.map((wh) => (
                <li key={wh.dayOfWeek} className="flex justify-between text-slate-700">
                  <span>{dayName(wh.dayOfWeek)}</span>
                  <span className={wh.closed ? 'text-slate-400' : 'font-medium'}>
                    {wh.closed
                      ? 'Closed'
                      : `${formatShortTime(wh.startTime)} – ${formatShortTime(wh.endTime)}`}
                  </span>
                </li>
              ))}
            </ul>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h3 className="font-bold text-slate-900">Upcoming Holidays</h3>
            {holidays.length === 0 ? (
              <p className="mt-2 text-sm text-slate-500">No upcoming holidays listed.</p>
            ) : (
              <ul className="mt-3 space-y-2 text-sm">
                {holidays.map((h) => (
                  <li key={h.id} className="flex justify-between gap-2 text-slate-700">
                    <span className="font-medium">{h.holidayDate}</span>
                    <span className="text-slate-500">{h.reason || 'Closed'}</span>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </aside>
      </div>
    </main>
  )
}
