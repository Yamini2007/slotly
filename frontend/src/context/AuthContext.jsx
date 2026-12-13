import { createContext, useContext, useEffect, useState } from 'react'
import api from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('slotly_token'))
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('slotly_user')
    if (!raw) return null
    try {
      return JSON.parse(raw)
    } catch {
      return null
    }
  })
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem('slotly_token')))

  useEffect(() => {
    if (!token) {
      setLoading(false)
      return
    }
    let active = true
    api
      .get('/auth/me')
      .then((res) => {
        if (!active) return
        setUser(res.data)
        localStorage.setItem('slotly_user', JSON.stringify(res.data))
      })
      .catch(() => {
        if (!active) return
        localStorage.removeItem('slotly_token')
        localStorage.removeItem('slotly_user')
        setToken(null)
        setUser(null)
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [token])

  const persistAuth = (authData) => {
    localStorage.setItem('slotly_token', authData.token)
    localStorage.setItem('slotly_user', JSON.stringify(authData.user))
    setToken(authData.token)
    setUser(authData.user)
  }

  const login = async (email, password) => {
    const res = await api.post('/auth/login', { email, password })
    persistAuth(res.data)
    return res.data.user
  }

  const register = async (payload) => {
    const res = await api.post('/auth/register', payload)
    persistAuth(res.data)
    return res.data.user
  }

  const logout = () => {
    localStorage.removeItem('slotly_token')
    localStorage.removeItem('slotly_user')
    setToken(null)
    setUser(null)
  }

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        loading,
        login,
        register,
        logout,
        isAuthenticated: Boolean(user && token),
        isOwner: user?.role === 'OWNER',
        isCustomer: user?.role === 'CUSTOMER',
      }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider')
  }
  return ctx
}
