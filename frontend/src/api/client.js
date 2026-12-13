import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('slotly_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export function extractApiError(error) {
  const data = error?.response?.data
  if (data && typeof data === 'object') {
    return {
      message: data.message || 'Request failed',
      fieldErrors: data.fieldErrors || null,
      affectedBookings: Array.isArray(data.affectedBookings) ? data.affectedBookings : [],
      status: data.status || error?.response?.status || 500,
    }
  }
  return {
    message: error?.message || 'Network error',
    fieldErrors: null,
    affectedBookings: [],
    status: error?.response?.status || 0,
  }
}

export default api
