import { describe, it, expect, beforeEach } from 'vitest'
import { render, screen, act } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AuthProvider, useAuth } from '../AuthContext'
import { TOKEN_KEY } from '@/api/client'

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
    sessionStorage.clear()
  })

  it('initializes as unauthenticated when no token in sessionStorage', () => {
    render(
      <AuthProvider>
        <TestConsumer />
      </AuthProvider>
    )
    expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated')
  })

  it('initializes as authenticated when token exists in sessionStorage', () => {
    sessionStorage.setItem(TOKEN_KEY, 'my-saved-token')
    render(
      <AuthProvider>
        <TestConsumer />
      </AuthProvider>
    )
    expect(screen.getByTestId('status')).toHaveTextContent('authenticated')
  })

  it('login sets isAuthenticated to true', async () => {
    render(
      <AuthProvider>
        <TestConsumer />
      </AuthProvider>
    )
    expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated')

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Login' }))
    })

    expect(screen.getByTestId('status')).toHaveTextContent('authenticated')
  })

  it('logout sets isAuthenticated to false and removes token from sessionStorage', async () => {
    sessionStorage.setItem(TOKEN_KEY, 'some-token')
    render(
      <AuthProvider>
        <TestConsumer />
      </AuthProvider>
    )
    expect(screen.getByTestId('status')).toHaveTextContent('authenticated')

    await act(async () => {
      await userEvent.click(screen.getByRole('button', { name: 'Logout' }))
    })

    expect(screen.getByTestId('status')).toHaveTextContent('unauthenticated')
    expect(sessionStorage.getItem(TOKEN_KEY)).toBeNull()
  })
})
