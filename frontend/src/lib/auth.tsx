import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { api, type Schemas } from '../api/client'
import { csrfFetch } from './csrf'

type AuthState = {
  me: Schemas['Me'] | null
  loading: boolean
  refresh: () => Promise<void>
  logout: () => Promise<void>
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Schemas['Me'] | null>(null)
  const [loading, setLoading] = useState(true)

  const refresh = useCallback(async () => {
    const { data, response } = await api.GET('/api/v1/me')
    setMe(response.ok && data ? data : null)
    setLoading(false)
  }, [])

  const logout = useCallback(async () => {
    await csrfFetch('/api/v1/auth/logout', { method: 'POST' })
    setMe(null)
  }, [])

  useEffect(() => {
    // Erster Abruf des Anmeldestatus beim Start
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void refresh()
  }, [refresh])

  return <AuthContext.Provider value={{ me, loading, refresh, logout }}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('AuthProvider fehlt')
  return ctx
}
