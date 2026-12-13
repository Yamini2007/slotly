import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import api from '../api/client'
import { AuthProvider } from '../context/AuthContext'
import BusinessDetailPage from './BusinessDetailPage'

vi.mock('../api/client', async () => {
  const actual = await vi.importActual('../api/client')
  return {
    ...actual,
    default: {
      get: vi.fn(),
      post: vi.fn(),
    },
  }
})

describe('BusinessDetailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.setItem('slotly_token', 'jwt-token')
    localStorage.setItem(
      'slotly_user',
      JSON.stringify({ id: 5, name: 'Alice', email: 'alice@example.com', role: 'CUSTOMER', timeZone: 'UTC' }),
    )

    api.get.mockImplementation((url) => {
      if (url === '/auth/me') {
        return Promise.resolve({
          data: { id: 5, name: 'Alice', email: 'alice@example.com', role: 'CUSTOMER', timeZone: 'UTC' },
        })
      }
      if (url === '/businesses/10') {
        return Promise.resolve({
          data: {
            business: {
              id: 10,
              name: 'Zen Studio',
              category: 'Wellness',
              description: 'Massage studio',
              city: 'Austin',
              address: '100 Main St',
              timeZone: 'UTC',
            },
            services: [
              { id: 100, name: 'Deep Massage', description: '60m', durationMinutes: 60, price: 80 },
            ],
            workingHours: [{ dayOfWeek: 1, startTime: '09:00:00', endTime: '17:00:00', closed: false }],
            holidays: [],
          },
        })
      }
      if (url === '/businesses/10/slots') {
        return Promise.resolve({
          data: [{ startTime: '2027-01-11T10:00:00Z', endTime: '2027-01-11T11:00:00Z' }],
        })
      }
      return Promise.resolve({ data: {} })
    })

    api.post.mockResolvedValue({
      data: {
        id: 700,
        serviceName: 'Deep Massage',
        startTime: '2027-01-11T10:00:00Z',
        status: 'CONFIRMED',
      },
    })
  })

  it('loads services and slots and lets a customer confirm a booking', async () => {
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/businesses/10']}>
          <Routes>
            <Route path="/businesses/:businessId" element={<BusinessDetailPage />} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>,
    )

    expect(await screen.findByText('Zen Studio')).toBeInTheDocument()
    expect(await screen.findByText('Deep Massage')).toBeInTheDocument()

    const slotButton = await screen.findByRole('button', { name: /10:00/i })
    fireEvent.click(slotButton)

    const confirmButton = await screen.findByRole('button', { name: /Confirm Booking/i })
    fireEvent.click(confirmButton)

    await waitFor(() => {
      expect(api.post).toHaveBeenCalledWith('/bookings', {
        businessId: 10,
        serviceId: 100,
        startTime: '2027-01-11T10:00:00Z',
        notes: null,
      })
    })

    expect(await screen.findByText(/Booking confirmed for/i)).toBeInTheDocument()
  })
})
