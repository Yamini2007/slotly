import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import api, { extractApiError } from '../api/client'
import { useAuth } from '../context/AuthContext'
import {
  formatDateTimeInZone,
  formatTimeInZone,
  getBrowserTimeZone,
  todayInTimeZone,
} from '../utils/time'

const STATUS_STYLES = {
  CONFIRMED: 'bg-emerald-50 text-emerald-700',
  COMPLETED: 'bg-indigo-50 text-indigo-700',
  CANCELLED: 'bg-slate-100 text-slate-600',
}

export default function MyBookingsPage() {
  const { user } = useAuth()
  const userTimeZone = user?.timeZone || getBrowserTimeZone()

  const [bookings, setBookings] = useState([])
  const [statusFilter, setStatusFilter] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')

  const [rescheduleTarget, setRescheduleTarget] = useState(null)
  const [rescheduleDate, setRescheduleDate] = useState('')
  const [rescheduleSlots, setRescheduleSlots] = useState([])
  const [selectedNewSlot, setSelectedNewSlot] = useState(null)
  const [slotsLoading, setSlotsLoading] = useState(false)
  const [actionLoading, setActionLoading] = useState(false)

  const loadBookings = async (filter) => {
    setLoading(true)
    setError('')
    try {
      const res = await api.get('/bookings/my', {
        params: { status: filter || undefined, size: 50 },
      })
      setBookings(Array.isArray(res.data?.content) ? res.data.content : [])
    } catch (err) {
      setError(extractApiError(err).message)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadBookings(statusFilter)
  }, [statusFilter])

  const loadRescheduleSlots = async (booking, dateStr) => {
    setSlotsLoading(true)
    setSelectedNewSlot(null)
    try {
      const res = await api.get(`/businesses/${booking.businessId}/slots`, {
        params: { serviceId: booking.serviceId, date: dateStr },
      })
      setRescheduleSlots(Array.isArray(res.data) ? res.data : [])
    } catch (err) {
      setError(extractApiError(err).message)
      setRescheduleSlots([])
    } finally {
      setSlotsLoading(false)
    }
  }

  const openReschedule = (booking) => {
    const initialDate = todayInTimeZone(booking.businessTimeZone)
    setRescheduleTarget(booking)
    setRescheduleDate(initialDate)
    loadRescheduleSlots(booking, initialDate)
  }

  const handleRescheduleDateChange = (dateStr) => {
    setRescheduleDate(dateStr)
    if (rescheduleTarget && dateStr) {
      loadRescheduleSlots(rescheduleTarget, dateStr)
    }
  }

  const submitReschedule = async () => {
    if (!rescheduleTarget || !selectedNewSlot) return
    setActionLoading(true)
    setError('')
    setFeedback('')
    try {
      await api.patch(`/bookings/${rescheduleTarget.id}/reschedule`, {
        newStartTime: selectedNewSlot.startTime,
      })
      setFeedback('Appointment rescheduled.')
      setRescheduleTarget(null)
      await loadBookings(statusFilter)
    } catch (err) {
      setError(extractApiError(err).message)
    } finally {
      setActionLoading(false)
    }
  }

  const handleCancel = async (bookingId) => {
    setActionLoading(true)
    setError('')
    setFeedback('')
    try {
      await api.patch(`/bookings/${bookingId}/cancel`)
      setFeedback('Appointment cancelled.')
      await loadBookings(statusFilter)
    } catch (err) {
      setError(extractApiError(err).message)
    } finally {
      setActionLoading(false)
    }
  }

  return (
    <main className="mx-auto max-w-5xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">My Bookings</h1>
          <p className="text-sm text-slate-600">
            Times shown in your time zone ({userTimeZone}) and business local time.
          </p>
        </div>

        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
        >
          <option value="">All Statuses</option>
          <option value="CONFIRMED">Confirmed</option>
          <option value="COMPLETED">Completed</option>
          <option value="CANCELLED">Cancelled</option>
        </select>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {feedback && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {feedback}
        </div>
      )}

      {rescheduleTarget && (
        <section className="rounded-2xl border border-indigo-200 bg-white p-6 shadow-sm space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-bold text-slate-900">
                Reschedule: {rescheduleTarget.serviceName} at {rescheduleTarget.businessName}
              </h2>
              <p className="text-xs text-slate-500">
                Current: {formatDateTimeInZone(rescheduleTarget.startTime, userTimeZone)}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setRescheduleTarget(null)}
              className="text-sm font-medium text-slate-500 hover:text-slate-800"
            >
              Close
            </button>
          </div>

          <div className="flex items-center gap-3">
            <label htmlFor="reschedule-date" className="text-sm font-medium text-slate-700">
              New Date ({rescheduleTarget.businessTimeZone}):
            </label>
            <input
              id="reschedule-date"
              type="date"
              value={rescheduleDate}
              onChange={(e) => handleRescheduleDateChange(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            />
          </div>

          {slotsLoading ? (
            <p className="text-sm text-slate-500">Loading available slots...</p>
          ) : rescheduleSlots.length === 0 ? (
            <p className="text-sm text-slate-600">No open slots available on {rescheduleDate}.</p>
          ) : (
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              {rescheduleSlots.map((slot) => {
                const active = selectedNewSlot?.startTime === slot.startTime
                return (
                  <button
                    key={slot.startTime}
                    type="button"
                    onClick={() => setSelectedNewSlot(slot)}
                    className={`rounded-lg border px-3 py-2 text-sm ${
                      active
                        ? 'border-indigo-600 bg-indigo-600 font-semibold text-white'
                        : 'border-slate-200 hover:border-indigo-300'
                    }`}
                  >
                    <div>{formatTimeInZone(slot.startTime, rescheduleTarget.businessTimeZone)}</div>
                    {userTimeZone !== rescheduleTarget.businessTimeZone && (
                      <div className={`text-[11px] ${active ? 'text-indigo-100' : 'text-slate-500'}`}>
                        You: {formatTimeInZone(slot.startTime, userTimeZone)}
                      </div>
                    )}
                  </button>
                )
              })}
            </div>
          )}

          <div className="flex justify-end gap-2">
            <button
              type="button"
              disabled={!selectedNewSlot || actionLoading}
              onClick={submitReschedule}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {actionLoading ? 'Updating...' : 'Save New Time'}
            </button>
          </div>
        </section>
      )}

      {loading ? (
        <p className="text-sm text-slate-500">Loading your bookings...</p>
      ) : bookings.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-600">
          No bookings found.{' '}
          <Link to="/" className="font-semibold text-indigo-600 hover:underline">
            Explore businesses
          </Link>
        </div>
      ) : (
        <div className="space-y-4">
          {bookings.map((b) => (
            <div
              key={b.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
            >
              <div className="space-y-1">
                <div className="flex items-center gap-2">
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      STATUS_STYLES[b.status] || 'bg-slate-100 text-slate-700'
                    }`}
                  >
                    {b.status}
                  </span>
                  <Link
                    to={`/businesses/${b.businessId}`}
                    className="font-bold text-slate-900 hover:text-indigo-600"
                  >
                    {b.businessName}
                  </Link>
                </div>
                <p className="text-sm font-medium text-slate-700">
                  {b.serviceName} · {b.durationMinutes} min · ₹{b.price}
                </p>
                <p className="text-xs text-slate-600">
                  <strong>Your time:</strong> {formatDateTimeInZone(b.startTime, userTimeZone)}
                </p>
                {userTimeZone !== b.businessTimeZone && (
                  <p className="text-xs text-slate-500">
                    <strong>Business time:</strong>{' '}
                    {formatDateTimeInZone(b.startTime, b.businessTimeZone)}
                  </p>
                )}
                {b.notes && <p className="text-xs text-slate-500">Notes: {b.notes}</p>}
              </div>

              {b.status === 'CONFIRMED' && (
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={actionLoading}
                    onClick={() => openReschedule(b)}
                    className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Reschedule
                  </button>
                  <button
                    type="button"
                    disabled={actionLoading}
                    onClick={() => handleCancel(b.id)}
                    className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                  >
                    Cancel
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </main>
  )
}
