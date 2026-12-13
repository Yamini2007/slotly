import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import App from './App'
import api from './api/client'

vi.mock('./api/client', () => ({
  default: {
    get: vi.fn(() => Promise.resolve({ data: { status: 'UP', database: 'UP', javaVersion: '21' } })),
  },
}))

describe('App', () => {
  it('renders Slotly heading and backend health status', async () => {
    render(<App />)
    expect(screen.getByText('Slotly — Appointment Booking')).toBeInTheDocument()
    expect(await screen.findAllByText('UP')).toHaveLength(2)
    expect(api.get).toHaveBeenCalledWith('/health')
  })
})
