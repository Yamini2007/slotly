import { useEffect, useState } from 'react'
import api, { extractApiError } from '../api/client'
import {
  dayName,
  formatDateTimeInZone,
  formatShortTime,
  getBrowserTimeZone,
} from '../utils/time'

const TABS = [
  { id: 'profile', label: 'Business Profile' },
  { id: 'services', label: 'Services' },
  { id: 'schedule', label: 'Hours & Holidays' },
  { id: 'bookings', label: 'Bookings' },
]

const DEFAULT_HOURS = Array.from({ length: 7 }, (_, i) => ({
  dayOfWeek: i + 1,
  startTime: i < 5 ? '09:00' : '',
  endTime: i < 5 ? '17:00' : '',
  closed: i >= 5,
}))

export default function OwnerDashboardPage() {
  const [activeTab, setActiveTab] = useState('profile')
  const [business, setBusiness] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')
  const [affectedBookings, setAffectedBookings] = useState([])

  const [profileForm, setProfileForm] = useState({
    name: '',
    category: '',
    description: '',
    city: '',
    address: '',
    timeZone: getBrowserTimeZone(),
  })

  const [services, setServices] = useState([])
  const [editingServiceId, setEditingServiceId] = useState(null)
  const [serviceForm, setServiceForm] = useState({
    name: '',
    description: '',
    durationMinutes: 30,
    price: '25.00',
    active: true,
  })

  const [hours, setHours] = useState(DEFAULT_HOURS)
  const [holidays, setHolidays] = useState([])
  const [holidayForm, setHolidayForm] = useState({ holidayDate: '', reason: '' })

  const [bookings, setBookings] = useState([])
  const [bookingStatusFilter, setBookingStatusFilter] = useState('')

  const clearMessages = () => {
    setError('')
    setFeedback('')
    setAffectedBookings([])
  }

  const handleApiError = (err) => {
    const parsed = extractApiError(err)
    setError(parsed.message)
    setAffectedBookings(parsed.affectedBookings)
  }

  const loadOwnerWorkspace = async () => {
    setLoading(true)
    clearMessages()
    try {
      const bizRes = await api.get('/owner/business')
      setBusiness(bizRes.data)
      setProfileForm({
        name: bizRes.data.name || '',
        category: bizRes.data.category || '',
        description: bizRes.data.description || '',
        city: bizRes.data.city || '',
        address: bizRes.data.address || '',
        timeZone: bizRes.data.timeZone || getBrowserTimeZone(),
      })

      const [svcRes, hoursRes, holRes, bookRes] = await Promise.all([
        api.get('/owner/business/services'),
        api.get('/owner/business/working-hours'),
        api.get('/owner/business/holidays'),
        api.get('/owner/bookings', { params: { size: 50 } }),
      ])

      setServices(Array.isArray(svcRes.data) ? svcRes.data : [])
      if (Array.isArray(hoursRes.data) && hoursRes.data.length > 0) {
        setHours(
          hoursRes.data.map((wh) => ({
            dayOfWeek: wh.dayOfWeek,
            startTime: formatShortTime(wh.startTime),
            endTime: formatShortTime(wh.endTime),
            closed: Boolean(wh.closed),
          })),
        )
      }
      setHolidays(Array.isArray(holRes.data) ? holRes.data : [])
      setBookings(Array.isArray(bookRes.data?.content) ? bookRes.data.content : [])
    } catch (err) {
      if (err?.response?.status === 404) {
        setBusiness(null)
      } else {
        handleApiError(err)
      }
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadOwnerWorkspace()
  }, [])

  const loadBookings = async (status) => {
    try {
      const res = await api.get('/owner/bookings', {
        params: { status: status || undefined, size: 50 },
      })
      setBookings(Array.isArray(res.data?.content) ? res.data.content : [])
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleSaveProfile = async (e) => {
    e.preventDefault()
    clearMessages()
    try {
      if (business) {
        const res = await api.put('/owner/business', profileForm)
        setBusiness(res.data)
        setFeedback('Business profile updated.')
      } else {
        await api.post('/owner/business', profileForm)
        await loadOwnerWorkspace()
        setFeedback('Business profile created.')
      }
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleSaveService = async (e) => {
    e.preventDefault()
    clearMessages()
    const payload = {
      name: serviceForm.name,
      description: serviceForm.description,
      durationMinutes: Number(serviceForm.durationMinutes),
      price: Number(serviceForm.price),
      active: serviceForm.active,
    }
    try {
      if (editingServiceId) {
        await api.put(`/owner/business/services/${editingServiceId}`, payload)
        setFeedback('Service updated.')
      } else {
        await api.post('/owner/business/services', payload)
        setFeedback('Service added.')
      }
      setEditingServiceId(null)
      setServiceForm({ name: '', description: '', durationMinutes: 30, price: '25.00', active: true })
      const svcRes = await api.get('/owner/business/services')
      setServices(Array.isArray(svcRes.data) ? svcRes.data : [])
    } catch (err) {
      handleApiError(err)
    }
  }

  const startEditService = (svc) => {
    setEditingServiceId(svc.id)
    setServiceForm({
      name: svc.name,
      description: svc.description || '',
      durationMinutes: svc.durationMinutes,
      price: String(svc.price),
      active: svc.active,
    })
  }

  const handleDeleteService = async (serviceId) => {
    clearMessages()
    try {
      const res = await api.delete(`/owner/business/services/${serviceId}`)
      setFeedback(
        res.data?.action === 'DEACTIVATED'
          ? 'Service has existing bookings so it was deactivated.'
          : 'Service deleted.',
      )
      const svcRes = await api.get('/owner/business/services')
      setServices(Array.isArray(svcRes.data) ? svcRes.data : [])
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleHourChange = (dayOfWeek, field, value) => {
    setHours((prev) =>
      prev.map((item) => (item.dayOfWeek === dayOfWeek ? { ...item, [field]: value } : item)),
    )
  }

  const handleSaveHours = async (e) => {
    e.preventDefault()
    clearMessages()
    try {
      const days = hours.map((h) => ({
        dayOfWeek: h.dayOfWeek,
        startTime: h.closed ? null : h.startTime,
        endTime: h.closed ? null : h.endTime,
        closed: h.closed,
      }))
      const res = await api.put('/owner/business/working-hours', { days })
      if (Array.isArray(res.data)) {
        setHours(
          res.data.map((wh) => ({
            dayOfWeek: wh.dayOfWeek,
            startTime: formatShortTime(wh.startTime),
            endTime: formatShortTime(wh.endTime),
            closed: Boolean(wh.closed),
          })),
        )
      }
      setFeedback('Working hours updated.')
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleAddHoliday = async (e) => {
    e.preventDefault()
    clearMessages()
    try {
      await api.post('/owner/business/holidays', holidayForm)
      setHolidayForm({ holidayDate: '', reason: '' })
      const holRes = await api.get('/owner/business/holidays')
      setHolidays(Array.isArray(holRes.data) ? holRes.data : [])
      setFeedback('Holiday added.')
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleDeleteHoliday = async (holidayId) => {
    clearMessages()
    try {
      await api.delete(`/owner/business/holidays/${holidayId}`)
      const holRes = await api.get('/owner/business/holidays')
      setHolidays(Array.isArray(holRes.data) ? holRes.data : [])
      setFeedback('Holiday removed.')
    } catch (err) {
      handleApiError(err)
    }
  }

  const handleBookingAction = async (bookingId, action) => {
    clearMessages()
    try {
      await api.patch(`/bookings/${bookingId}/${action}`)
      setFeedback(action === 'complete' ? 'Booking marked completed.' : 'Booking cancelled.')
      await loadBookings(bookingStatusFilter)
    } catch (err) {
      handleApiError(err)
    }
  }

  if (loading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-10 text-sm text-slate-500">
        Loading owner studio...
      </main>
    )
  }

  return (
    <main className="mx-auto max-w-6xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Owner Studio</h1>
          <p className="text-sm text-slate-600">
            {business ? `${business.name} · ${business.timeZone}` : 'Create your business profile to begin'}
          </p>
        </div>

        {business && (
          <div className="flex flex-wrap gap-2">
            {TABS.map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className={`rounded-lg px-3 py-1.5 text-sm font-medium ${
                  activeTab === tab.id
                    ? 'bg-indigo-600 text-white'
                    : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        )}
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 space-y-2">
          <p className="font-medium">{error}</p>
          {affectedBookings.length > 0 && (
            <ul className="list-disc pl-5 text-xs space-y-1">
              {affectedBookings.map((ab) => (
                <li key={ab.bookingId}>
                  Booking #{ab.bookingId} · {ab.serviceName} ({ab.customerName}) at{' '}
                  {formatDateTimeInZone(ab.startTime, business?.timeZone)}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {feedback && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {feedback}
        </div>
      )}

      {(!business || activeTab === 'profile') && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="text-lg font-bold text-slate-900">
            {business ? 'Business Profile' : 'Create Your Business'}
          </h2>
          <form onSubmit={handleSaveProfile} className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-slate-700">Business Name</label>
              <input
                type="text"
                required
                value={profileForm.name}
                onChange={(e) => setProfileForm({ ...profileForm, name: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Category</label>
              <input
                type="text"
                required
                value={profileForm.category}
                onChange={(e) => setProfileForm({ ...profileForm, category: e.target.value })}
                placeholder="Salon, Healthcare, Fitness..."
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">City</label>
              <input
                type="text"
                required
                value={profileForm.city}
                onChange={(e) => setProfileForm({ ...profileForm, city: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Time Zone (IANA)</label>
              <input
                type="text"
                required
                value={profileForm.timeZone}
                onChange={(e) => setProfileForm({ ...profileForm, timeZone: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div className="sm:col-span-2">
              <label className="block text-sm font-medium text-slate-700">Address</label>
              <input
                type="text"
                value={profileForm.address}
                onChange={(e) => setProfileForm({ ...profileForm, address: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div className="sm:col-span-2">
              <label className="block text-sm font-medium text-slate-700">Description</label>
              <textarea
                rows={3}
                value={profileForm.description}
                onChange={(e) => setProfileForm({ ...profileForm, description: e.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div className="sm:col-span-2 flex justify-end">
              <button
                type="submit"
                className="rounded-lg bg-indigo-600 px-5 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                {business ? 'Save Changes' : 'Create Business'}
              </button>
            </div>
          </form>
        </section>
      )}

      {business && activeTab === 'services' && (
        <div className="grid gap-6 lg:grid-cols-3">
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-slate-900">
              {editingServiceId ? 'Edit Service' : 'Add Service'}
            </h2>
            <form onSubmit={handleSaveService} className="mt-4 space-y-3">
              <div>
                <label className="block text-xs font-medium text-slate-700">Name</label>
                <input
                  type="text"
                  required
                  value={serviceForm.name}
                  onChange={(e) => setServiceForm({ ...serviceForm, name: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-700">Duration (min)</label>
                  <input
                    type="number"
                    min={5}
                    max={480}
                    required
                    value={serviceForm.durationMinutes}
                    onChange={(e) =>
                      setServiceForm({ ...serviceForm, durationMinutes: e.target.value })
                    }
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    required
                    value={serviceForm.price}
                    onChange={(e) => setServiceForm({ ...serviceForm, price: e.target.value })}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-700">Description</label>
                <textarea
                  rows={2}
                  value={serviceForm.description}
                  onChange={(e) => setServiceForm({ ...serviceForm, description: e.target.value })}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              {editingServiceId && (
                <label className="flex items-center gap-2 text-sm text-slate-700">
                  <input
                    type="checkbox"
                    checked={serviceForm.active}
                    onChange={(e) => setServiceForm({ ...serviceForm, active: e.target.checked })}
                  />
                  Active
                </label>
              )}
              <div className="flex gap-2 pt-2">
                <button
                  type="submit"
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
                >
                  {editingServiceId ? 'Update' : 'Add Service'}
                </button>
                {editingServiceId && (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingServiceId(null)
                      setServiceForm({
                        name: '',
                        description: '',
                        durationMinutes: 30,
                        price: '25.00',
                        active: true,
                      })
                    }}
                    className="rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-700"
                  >
                    Cancel
                  </button>
                )}
              </div>
            </form>
          </section>

          <section className="lg:col-span-2 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-3">
            <h2 className="text-lg font-bold text-slate-900">Your Services</h2>
            {services.length === 0 ? (
              <p className="text-sm text-slate-500">No services added yet.</p>
            ) : (
              <div className="space-y-3">
                {services.map((svc) => (
                  <div
                    key={svc.id}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-4"
                  >
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-slate-900">{svc.name}</span>
                        {!svc.active && (
                          <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600">
                            Inactive
                          </span>
                        )}
                      </div>
                      <p className="text-xs text-slate-600">
                        {svc.durationMinutes} min · ₹{svc.price}
                        {svc.description ? ` — ${svc.description}` : ''}
                      </p>
                    </div>
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => startEditService(svc)}
                        className="rounded-lg border border-slate-300 px-3 py-1 text-xs font-semibold text-slate-700"
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDeleteService(svc.id)}
                        className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-1 text-xs font-semibold text-rose-700"
                      >
                        Delete
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      )}

      {business && activeTab === 'schedule' && (
        <div className="grid gap-6 lg:grid-cols-2">
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-slate-900">Weekly Working Hours</h2>
            <form onSubmit={handleSaveHours} className="mt-4 space-y-3">
              {hours.map((h) => (
                <div key={h.dayOfWeek} className="grid grid-cols-12 items-center gap-2 text-sm">
                  <span className="col-span-3 font-medium text-slate-700">
                    {dayName(h.dayOfWeek)}
                  </span>
                  <label className="col-span-2 flex items-center gap-1 text-xs text-slate-600">
                    <input
                      type="checkbox"
                      checked={h.closed}
                      onChange={(e) => handleHourChange(h.dayOfWeek, 'closed', e.target.checked)}
                    />
                    Closed
                  </label>
                  <input
                    type="time"
                    disabled={h.closed}
                    value={h.startTime}
                    onChange={(e) => handleHourChange(h.dayOfWeek, 'startTime', e.target.value)}
                    className="col-span-3 rounded border border-slate-300 px-2 py-1 text-xs disabled:bg-slate-100"
                  />
                  <input
                    type="time"
                    disabled={h.closed}
                    value={h.endTime}
                    onChange={(e) => handleHourChange(h.dayOfWeek, 'endTime', e.target.value)}
                    className="col-span-3 rounded border border-slate-300 px-2 py-1 text-xs disabled:bg-slate-100"
                  />
                </div>
              ))}
              <button
                type="submit"
                className="mt-3 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                Save Working Hours
              </button>
            </form>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <h2 className="text-lg font-bold text-slate-900">Holidays</h2>
            <form onSubmit={handleAddHoliday} className="flex flex-wrap gap-2">
              <input
                type="date"
                required
                aria-label="Holiday Date"
                value={holidayForm.holidayDate}
                onChange={(e) => setHolidayForm({ ...holidayForm, holidayDate: e.target.value })}
                className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
              <input
                type="text"
                placeholder="Reason (optional)"
                value={holidayForm.reason}
                onChange={(e) => setHolidayForm({ ...holidayForm, reason: e.target.value })}
                className="flex-1 rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
              <button
                type="submit"
                className="rounded-lg bg-indigo-600 px-4 py-1.5 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                Add Holiday
              </button>
            </form>

            {holidays.length === 0 ? (
              <p className="text-sm text-slate-500">No holidays scheduled.</p>
            ) : (
              <ul className="space-y-2">
                {holidays.map((h) => (
                  <li
                    key={h.id}
                    className="flex items-center justify-between rounded-xl border border-slate-200 px-4 py-2.5 text-sm"
                  >
                    <div>
                      <span className="font-semibold text-slate-900">{h.holidayDate}</span>
                      {h.reason && <span className="ml-2 text-slate-500">— {h.reason}</span>}
                    </div>
                    <button
                      type="button"
                      onClick={() => handleDeleteHoliday(h.id)}
                      className="text-xs font-semibold text-rose-600 hover:underline"
                    >
                      Remove
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      {business && activeTab === 'bookings' && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-bold text-slate-900">Business Appointments</h2>
            <select
              value={bookingStatusFilter}
              onChange={(e) => {
                setBookingStatusFilter(e.target.value)
                loadBookings(e.target.value)
              }}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="">All Statuses</option>
              <option value="CONFIRMED">Confirmed</option>
              <option value="COMPLETED">Completed</option>
              <option value="CANCELLED">Cancelled</option>
            </select>
          </div>

          {bookings.length === 0 ? (
            <p className="text-sm text-slate-500">No appointments yet.</p>
          ) : (
            <div className="space-y-3">
              {bookings.map((b) => (
                <div
                  key={b.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-4"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-slate-900">{b.customerName}</span>
                      <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                        {b.status}
                      </span>
                    </div>
                    <p className="text-xs text-slate-600">
                      {b.serviceName} · {formatDateTimeInZone(b.startTime, business.timeZone)}
                    </p>
                  </div>

                  {b.status === 'CONFIRMED' && (
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => handleBookingAction(b.id, 'complete')}
                        className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                      >
                        Mark Completed
                      </button>
                      <button
                        type="button"
                        onClick={() => handleBookingAction(b.id, 'cancel')}
                        className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700"
                      >
                        Cancel
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </section>
      )}
    </main>
  )
}
