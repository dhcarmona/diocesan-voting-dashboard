import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, act, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AuthProvider, useAuth } from '../AuthContext'

// Auth state is now managed via HttpOnly cookies verified by the server.
// We mock checkAuth() so tests don't make real HTTP calls.
vi.mock('@/api/auth', () => ({
  checkAuth: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
}))

import { checkAuth } from '@/api/auth'
const mockCheckAuth = vi.mocked(checkAuth)

function TestConsumer() {
  const { isAuthenticated, login, logout } = useAuth()
  return (
    <div>
      <span data-testid="status">{isAuthenticated ? 'authenticated' : 'unauthenticated'}</span>
      <button onClick={login}>Login</button>
      <button onClick={logout}>Logout</button>
    </div>
  )
}

describe('AuthContext', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('initializes as unauthenticated when server returns no valid session', async () => {
    mockCheckAuth.mockResolvedValue(false)
    // Render under /admin path so checkAuth is called
    Object.defineProperty(window, 'location', { value: { pathname: '/admin/dashboard' }, writable: true })
    await act(async () => {
      render(
        <AuthProvider>
          <TestConsumer />
        </AuthProvider>
      )
    })
    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated'))
  })

  it('initializes as authenticated when server confirms valid session cookie', async () => {
    mockCheckAuth.mockResolvedValue(true)
    Object.defineProperty(window, 'location', { value: { pathname: '/admin/dashboard' }, writable: true })
    await act(async () => {
      render(
        <AuthProvider>
          <TestConsumer />
        </AuthProvider>
      )
    })
    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('authenticated'))
  })

  it('login sets isAuthenticated to true', async () => {
    mockCheckAuth.mockResolvedValue(false)
    Object.defineProperty(window, 'location', { value: { pathname: '/admin/dashboard' }, writable: true })
    await act(async () => {
      render(
        <AuthProvider>
          <TestConsumer />
        </AuthProvider>
      )
    })
    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated'))

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Login' }))
    })

    expect(screen.getByTestId('status')).toHaveTextContent('authenticated')
  })

  it('logout sets isAuthenticated to false', async () => {
    mockCheckAuth.mockResolvedValue(true)
    Object.defineProperty(window, 'location', { value: { pathname: '/admin/dashboard' }, writable: true })
    await act(async () => {
      render(
        <AuthProvider>
          <TestConsumer />
        </AuthProvider>
      )
    })
    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('authenticated'))

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Logout' }))
    })

    expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated')
  })
})
