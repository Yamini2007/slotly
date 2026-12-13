import axios from 'axios'

/**
 * Shared Axios instance configured from Vite environment variables.
 * Phase 2 will attach JWT Authorization headers in a request interceptor.
 */
const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
})

export default api
