import { useEffect, useState } from 'react'
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom'
import api from './api/client'

function HomePage() {
  const [health, setHealth] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let active = true
    api
      .get('/health')
      .then((res) => {
        if (active) setHealth(res.data)
      })
      .catch(() => {
        if (active) setError('Backend not reachable yet (start Spring Boot on port 8080).')
      })
    return () => {
      active = false
    }
  }, [])

  return (
    <main className="mx-auto max-w-4xl px-4 py-12">
      <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
        <span className="inline-block rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
          Phase 1 • Setup Complete
        </span>
        <h1 className="mt-4 text-3xl font-bold tracking-tight text-slate-900">
          Slotly — Appointment Booking
        </h1>
        <p className="mt-2 text-slate-600">
          Simple, reliable appointment scheduling for local businesses and customers.
        </p>

        <div className="mt-6 rounded-xl bg-slate-50 p-4 text-sm">
          <h2 className="font-semibold text-slate-800">Backend Connection Check</h2>
          {health ? (
            <dl className="mt-2 grid grid-cols-2 gap-2 text-slate-700 sm:grid-cols-4">
              <div>
                <dt className="text-xs text-slate-500">API Status</dt>
                <dd className="font-medium text-emerald-700">{health.status}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Database</dt>
                <dd className="font-medium text-emerald-700">{health.database}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Java Runtime</dt>
                <dd className="font-medium">{health.javaVersion}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Your Time Zone</dt>
                <dd className="font-medium">
                  {Intl.DateTimeFormat().resolvedOptions().timeZone}
                </dd>
              </div>
            </dl>
          ) : (
            <p className="mt-2 text-slate-600">{error || 'Checking backend health...'}</p>
          )}
        </div>
      </div>
    </main>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-slate-50">
        <header className="border-b border-slate-200 bg-white">
          <div className="mx-auto flex max-w-4xl items-center justify-between px-4 py-4">
            <Link to="/" className="text-xl font-bold text-indigo-600">
              Slotly
            </Link>
            <nav className="flex gap-4 text-sm font-medium text-slate-600">
              <Link to="/" className="hover:text-slate-900">
                Home
              </Link>
            </nav>
          </div>
        </header>

        <Routes>
          <Route path="/" element={<HomePage />} />
        </Routes>
      </div>
    </BrowserRouter>
  )
}
