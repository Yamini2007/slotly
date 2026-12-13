import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../api/client'

export default function ExplorePage() {
  const [health, setHealth] = useState(null)
  const [query, setQuery] = useState('')
  const [city, setCity] = useState('')
  const [page, setPage] = useState(0)
  const [businesses, setBusinesses] = useState([])
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    api
      .get('/health')
      .then((res) => {
        if (active && res?.data) setHealth(res.data)
      })
      .catch(() => {})
    return () => {
      active = false
    }
  }, [])

  const fetchBusinesses = async (searchQ, searchCity, targetPage) => {
    setLoading(true)
    setError('')
    try {
      const res = await api.get('/businesses', {
        params: {
          q: searchQ || undefined,
          city: searchCity || undefined,
          page: targetPage,
          size: 9,
        },
      })
      const data = res?.data
      setBusinesses(Array.isArray(data?.content) ? data.content : [])
      setTotalPages(typeof data?.totalPages === 'number' ? data.totalPages : 0)
    } catch {
      setError('Could not load businesses.')
      setBusinesses([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchBusinesses(query, city, page)
  }, [page])

  const handleSearch = (e) => {
    e.preventDefault()
    if (page !== 0) {
      setPage(0)
    } else {
      fetchBusinesses(query, city, 0)
    }
  }

  return (
    <main className="mx-auto max-w-6xl px-4 py-8 space-y-8">
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-3xl font-bold tracking-tight text-slate-900">
              Slotly — Appointment Booking
            </h1>
            <p className="mt-1 text-slate-600">
              Discover local salons, clinics, and studios and book open time slots instantly.
            </p>
          </div>

          {health && (
            <div className="flex items-center gap-3 rounded-xl bg-slate-50 px-4 py-2 text-xs text-slate-700">
              <span>
                API: <strong className="text-emerald-700">{health.status}</strong>
              </span>
              <span>
                DB: <strong className="text-emerald-700">{health.database}</strong>
              </span>
            </div>
          )}
        </div>

        <form onSubmit={handleSearch} className="mt-6 grid gap-3 sm:grid-cols-5">
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search name, category, or service..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />
          <input
            type="text"
            value={city}
            onChange={(e) => setCity(e.target.value)}
            placeholder="Filter by city..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            Search
          </button>
        </form>
      </section>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading ? (
        <p className="text-sm text-slate-500">Loading businesses...</p>
      ) : businesses.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-600">
          No businesses matched your search.
        </div>
      ) : (
        <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {businesses.map((biz) => (
            <Link
              key={biz.id}
              to={`/businesses/${biz.id}`}
              className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-indigo-300 hover:shadow-md"
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-semibold text-indigo-700">
                    {biz.category}
                  </span>
                  <span className="text-xs text-slate-500">{biz.city}</span>
                </div>
                <h2 className="mt-3 text-lg font-bold text-slate-900">{biz.name}</h2>
                {biz.description && (
                  <p className="mt-1 line-clamp-2 text-sm text-slate-600">{biz.description}</p>
                )}
              </div>
              <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs text-slate-500">
                <span>{biz.timeZone}</span>
                <span className="font-semibold text-indigo-600">View slots →</span>
              </div>
            </Link>
          ))}
        </section>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-3">
          <button
            type="button"
            disabled={page === 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 disabled:opacity-50"
          >
            Previous
          </button>
          <span className="text-sm text-slate-600">
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 disabled:opacity-50"
          >
            Next
          </button>
        </div>
      )}
    </main>
  )
}
