import { describe, it, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import { StatusBadge } from '../StatusBadge'

describe('StatusBadge', () => {
  it('renders SETUP status with correct label', () => {
    render(<StatusBadge status="SETUP" />)
    expect(screen.getByText('Configuración')).toBeInTheDocument()
  })

  it('renders CHECK_IN status with correct label', () => {
    render(<StatusBadge status="CHECK_IN" />)
    expect(screen.getByText('Check-in')).toBeInTheDocument()
  })

  it('renders IN_SESSION status with correct label', () => {
    render(<StatusBadge status="IN_SESSION" />)
    expect(screen.getByText('En sesión')).toBeInTheDocument()
  })

  it('renders OPEN status with correct label', () => {
    render(<StatusBadge status="OPEN" />)
    expect(screen.getByText('Abierto')).toBeInTheDocument()
  })

  it('renders CLOSED status with correct label', () => {
    render(<StatusBadge status="CLOSED" />)
    expect(screen.getByText('Cerrado')).toBeInTheDocument()
  })

  it('renders PENDING status with correct label', () => {
    render(<StatusBadge status="PENDING" />)
    expect(screen.getByText('Pendiente')).toBeInTheDocument()
  })
})
