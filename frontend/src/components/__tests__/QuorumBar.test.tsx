import { describe, it, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import { QuorumBar } from '../QuorumBar'
import type { QuorumStatus } from '@/types'

describe('QuorumBar', () => {
  it('renders present and registered counts', () => {
    const quorum: QuorumStatus = {
      present: 65,
      registered: 100,
      quorumPct: 60,
      quorumReached: true,
    }
    render(<QuorumBar quorum={quorum} />)

    expect(screen.getByText(/65 \/ 100/)).toBeInTheDocument()
  })

  it('shows quorum reached message when quorum is met', () => {
    const quorum: QuorumStatus = {
      present: 70,
      registered: 100,
      quorumPct: 60,
      quorumReached: true,
    }
    render(<QuorumBar quorum={quorum} />)

    expect(screen.getByText(/Quórum alcanzado/)).toBeInTheDocument()
  })

  it('shows minimum percentage when quorum is not met', () => {
    const quorum: QuorumStatus = {
      present: 30,
      registered: 100,
      quorumPct: 60,
      quorumReached: false,
    }
    render(<QuorumBar quorum={quorum} />)

    expect(screen.getByText(/mínimo 60%/)).toBeInTheDocument()
  })

  it('shows 0% when registered is zero', () => {
    const quorum: QuorumStatus = {
      present: 0,
      registered: 0,
      quorumPct: 60,
      quorumReached: false,
    }
    render(<QuorumBar quorum={quorum} />)

    expect(screen.getByText(/0 \/ 0/)).toBeInTheDocument()
  })

  it('applies green color class when quorum is reached', () => {
    const quorum: QuorumStatus = {
      present: 70,
      registered: 100,
      quorumPct: 60,
      quorumReached: true,
    }
    const { container } = render(<QuorumBar quorum={quorum} />)

    expect(container.querySelector('[class*="green"]')).toBeInTheDocument()
  })

  it('applies red color class when quorum is not reached', () => {
    const quorum: QuorumStatus = {
      present: 30,
      registered: 100,
      quorumPct: 60,
      quorumReached: false,
    }
    const { container } = render(<QuorumBar quorum={quorum} />)

    expect(container.querySelector('[class*="red"]')).toBeInTheDocument()
  })

  it('calculates and displays the correct percentage', () => {
    const quorum: QuorumStatus = {
      present: 75,
      registered: 100,
      quorumPct: 60,
      quorumReached: true,
    }
    render(<QuorumBar quorum={quorum} />)

    expect(screen.getByText(/75%/)).toBeInTheDocument()
  })
})
