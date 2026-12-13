import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import api from '../api/client'
import OwnerDashboardPage from './OwnerDashboardPage'

vi.mock('../api/client', async () => {
  const actual = await vi.importActual('../api/client')
  return {
    ...actual,
    default: {
      get: vi.fn(),
      post: vi.fn(),
      put: vi.fn(),
      patch: vi.fn(),
      delete: vi.fn(),
    },
  }
})

describe('OwnerDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.get.mockImplementation((url) => {
      if (url === '/owner/business') {
        return Promise.resolve({
          data: {
            id: 10,
            name: 'Sharp Cuts',
            category: 'Salon',
            description: 'Cuts',
            city: 'Austin',
            address: '1 Main St',
            timeZone: 'UTC',
          },
        })
      }
      if (url === '/owner/business/services') {
        return Promise.resolve({
          data: [{ id: 100, name: 'Haircut', durationMinutes: 30, price: 35, active: true }],
        })
      }
      if (url === '/owner/business/working-hours') {
        return Promise.resolve({
          data: [{ dayOfWeek: 1, startTime: '09:00:00', endTime: '17:00:00', closed: false }],
        })
      }
      if (url === '/owner/business/holidays') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/owner/bookings') {
        return Promise.resolve({
          data: {
            content: [
              {
                id: 501,
                customerName: 'Alice',
                serviceName: 'Haircut',
                startTime: '2027-01-11T10:00:00Z',
                status: 'CONFIRMED',
              },
            ],
          },
        })
      }
      return Promise.resolve({ data: {} })
    })
  })

  it('displays affected bookings when adding a conflicting holiday and lets owner complete bookings', async () => {
    api.post.mockRejectedValueOnce({
      response: {
        status: 409,
        data: {
          status: 409,
          message: 'Cannot add holiday because 1 existing booking(s) are scheduled on that date',
          affectedBookings: [
            {
              bookingId: 501,
              serviceName: 'Haircut',
              customerName: 'Alice',
              startTime: '2027-01-11T10:00:00Z',
              endTime: '2027-01-11T10:30:00Z',
            },
          ],
        },
      },
    })
    api.patch.mockResolvedValueOnce({ data: { id: 501, status: 'COMPLETED' } })

    render(
      <MemoryRouter>
        <OwnerDashboardPage />
      </MemoryRouter>,
    )

    expect(await screen.findByText('Owner Studio')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Hours & Holidays' }))
    fireEvent.change(screen.getByLabelText('Holiday Date'), { target: { value: '2027-01-11' } })
    fireEvent.click(screen.getByRole('button', { name: 'Add Holiday' }))

    expect(await screen.findByText(/Booking #501/i)).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Bookings' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Mark Completed' }))

    await waitFor(() => {
      expect(api.patch).toHaveBeenCalledWith('/bookings/501/complete')
    })
  })
})
