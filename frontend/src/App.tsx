import type { ReactNode } from 'react'
import { BrowserRouter, Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import { AuthProvider, useAuth } from './lib/auth'
import { BookPage } from './pages/BookPage'
import { BooksPage } from './pages/BooksPage'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { SecurityPage } from './pages/SecurityPage'

function Shell({ children }: { children: ReactNode }) {
  const { me, logout } = useAuth()
  const navigate = useNavigate()
  return (
    <div className="min-h-screen">
      <header className="border-b border-stone-200 bg-white">
        <nav className="mx-auto flex max-w-4xl items-center justify-between px-4 py-3">
          <Link to="/" className="font-semibold text-brand-700">Fürsorgebuch</Link>
          <div className="flex items-center gap-4 text-sm">
            <Link to="/" className="hover:underline">Bücher</Link>
            <Link to="/sicherheit" className="hover:underline">Sicherheit</Link>
            <span className="text-stone-500">{me?.displayName}</span>
            <button
              className="text-stone-600 hover:underline"
              onClick={async () => {
                await logout()
                navigate('/anmelden')
              }}
            >
              Abmelden
            </button>
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-4xl px-4 py-8">{children}</main>
    </div>
  )
}

function Protected({ children }: { children: ReactNode }) {
  const { me, loading } = useAuth()
  if (loading) return null
  if (!me) return <Navigate to="/anmelden" replace />
  return <Shell>{children}</Shell>
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/anmelden" element={<LoginPage />} />
          <Route path="/registrieren" element={<RegisterPage />} />
          <Route path="/" element={<Protected><BooksPage /></Protected>} />
          <Route path="/buecher/:bookId" element={<Protected><BookPage /></Protected>} />
          <Route path="/sicherheit" element={<Protected><SecurityPage /></Protected>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}
