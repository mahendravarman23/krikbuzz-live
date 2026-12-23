import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AskMatchPanel } from '../components/match/AskMatchPanel';
import { BallByBallFeed } from '../components/match/BallByBallFeed';
import { AuthProvider } from '../context/AuthContext';
import { AUTH_TOKEN_STORAGE_KEY } from '../services/apiClient';
import type { BallEvent } from '../types/ball';

describe('Phase 9 AI Commentary and Ask the Match UI', () => {
  beforeEach(() => {
    sessionStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('distinguishes pending fallback from AI-generated commentary in BallByBallFeed', () => {
    const pendingBall: BallEvent = {
      type: 'ball',
      matchId: 'demo',
      seq: 1,
      cycle: 1,
      innings: 1,
      over: 1,
      deliveryNumber: 1,
      batter: 'Kabir Sawant',
      bowler: 'Raghav Menon',
      batterRuns: 4,
      extraRuns: 0,
      extraType: 'NONE',
      totalRuns: 4,
      isLegal: true,
      isWicket: false,
      wicketType: null,
      scoreAfter: 4,
      wicketsAfter: 0,
      legalBallsAfter: 1,
      overs: '0.1',
      runRate: 24.0,
      commentary: null,
      commentaryStatus: 'PENDING',
      createdAt: '2026-12-22T00:00:00Z',
    };

    const { rerender } = render(<BallByBallFeed balls={[pendingBall]} />);
    expect(screen.getByText(/AI commentary pending/i)).toBeInTheDocument();

    const enrichedBall: BallEvent = {
      ...pendingBall,
      commentary: 'Kabir Sawant scores 4 runs off Raghav Menon.',
      commentaryStatus: 'READY',
    };
    rerender(<BallByBallFeed balls={[enrichedBall]} />);
    expect(screen.getByText('AI')).toBeInTheDocument();
    expect(
      screen.getByText('Kabir Sawant scores 4 runs off Raghav Menon.'),
    ).toBeInTheDocument();
  });

  it('prompts guests to sign in for AskMatchPanel', () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <AskMatchPanel matchId="demo" />
        </AuthProvider>
      </MemoryRouter>,
    );
    expect(
      screen.getByText(/Sign in to ask grounded questions about this match/i),
    ).toBeInTheDocument();
  });

  it('submits suggested and custom questions and renders grounded and refusal states', async () => {
    const userObj = {
      id: 'u1',
      email: 'fan@example.com',
      name: 'Cricket Fan',
      role: 'FAN',
    };
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, 'test-jwt');
    sessionStorage.setItem('krikbuzz_auth_user', JSON.stringify(userObj));

    let askCount = 0;
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = String(input);
      if (url.includes('/api/auth/me')) {
        return new Response(JSON.stringify(userObj), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      askCount += 1;
      if (askCount === 1) {
        return new Response(
          JSON.stringify({
            answer: 'Top scorer in Cycle 1: Kabir Sawant (24 runs off 12 balls).',
            grounded: true,
            cycle: 1,
            asOfSeq: 15,
            source: 'batting_stats',
            intent: 'TOP_SCORER',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        );
      }
      return new Response(
        JSON.stringify({
          answer: "I don't have enough stored match data to answer that question.",
          grounded: false,
          cycle: 1,
          asOfSeq: 15,
          source: 'unsupported',
          intent: 'UNSUPPORTED',
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } },
      );
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <AskMatchPanel matchId="demo" />
        </AuthProvider>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Who is the top scorer?' }));

    await waitFor(() => {
      expect(
        screen.getByText(/Top scorer in Cycle 1: Kabir Sawant/i),
      ).toBeInTheDocument();
    });
    expect(screen.getByText('Verified Data')).toBeInTheDocument();
    expect(screen.getByText('As of seq 15')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Ask a question about the match/i), {
      target: { value: 'What is the weather?' },
    });
    fireEvent.click(screen.getByRole('button', { name: /^Ask$/i }));

    await waitFor(() => {
      expect(screen.getByText('Unsupported')).toBeInTheDocument();
    });
  });
});
