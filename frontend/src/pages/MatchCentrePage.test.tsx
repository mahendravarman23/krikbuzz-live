import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { AUTH_TOKEN_STORAGE_KEY } from '../services/apiClient';
import type { BallEvent } from '../types/ball';
import type { MatchDetail } from '../types/match';

function makeMatchDetail(overrides: Partial<MatchDetail> = {}): MatchDetail {
  return {
    id: 'demo',
    title: 'Mumbai Mavericks vs Bengaluru Strikers — Live Demo',
    status: 'LIVE',
    currentCycle: 1,
    lastSeq: 2,
    oversPerInnings: 10,
    teamA: { id: 't1', name: 'Mumbai Mavericks', shortName: 'MUM' },
    teamB: { id: 't2', name: 'Bengaluru Strikers', shortName: 'BLR' },
    currentInnings: {
      id: 'inn1',
      inningsNumber: 1,
      battingTeam: { id: 't1', name: 'Mumbai Mavericks', shortName: 'MUM' },
      bowlingTeam: { id: 't2', name: 'Bengaluru Strikers', shortName: 'BLR' },
      totalRuns: 10,
      wickets: 1,
      legalBalls: 5,
      overs: '0.5',
      runRate: 12.0,
      targetRuns: null,
      status: 'IN_PROGRESS',
      striker: 'Aarav Kulkarni',
      nonStriker: 'Rohan Deshmukh',
      currentBowler: 'Nitin Kamath',
    },
    innings: [],
    battingStats: [
      {
        playerId: 'p1',
        name: 'Aarav Kulkarni',
        runs: 6,
        ballsFaced: 3,
        fours: 0,
        sixes: 1,
        strikeRate: 200.0,
        dismissed: false,
        onStrike: true,
      },
      {
        playerId: 'p2',
        name: 'Rohan Deshmukh',
        runs: 4,
        ballsFaced: 2,
        fours: 1,
        sixes: 0,
        strikeRate: 200.0,
        dismissed: false,
        onStrike: false,
      },
    ],
    bowlingStats: [
      {
        playerId: 'b1',
        name: 'Nitin Kamath',
        overs: '0.5',
        legalBalls: 5,
        runsConceded: 10,
        wickets: 1,
        economyRate: 12.0,
        currentBowler: true,
      },
    ],
    lastCycleResult: null,
    ...overrides,
  };
}

function makeBall(overrides: Partial<BallEvent> = {}): BallEvent {
  return {
    type: 'ball',
    matchId: 'demo',
    seq: 1,
    cycle: 1,
    innings: 1,
    over: 1,
    deliveryNumber: 1,
    batter: 'Aarav Kulkarni',
    bowler: 'Nitin Kamath',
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
    createdAt: '2026-12-21T17:00:00Z',
    ...overrides,
  };
}

describe('MatchCentrePage', () => {
  beforeEach(() => {
    sessionStorage.clear();
    window.history.pushState({}, '', '/');
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    sessionStorage.clear();
  });

  it('renders loading skeleton initially and then displays scoreboard, scorecards, and deliveries', async () => {
    const balls = [
      makeBall({ seq: 1, deliveryNumber: 1, batterRuns: 4, totalRuns: 4 }),
      makeBall({
        seq: 2,
        deliveryNumber: 2,
        batterRuns: 0,
        extraRuns: 1,
        extraType: 'WIDE',
        totalRuns: 1,
        isLegal: false,
        scoreAfter: 5,
      }),
      makeBall({
        seq: 3,
        deliveryNumber: 3,
        batterRuns: 0,
        extraRuns: 1,
        extraType: 'NO_BALL',
        totalRuns: 1,
        isLegal: false,
        scoreAfter: 6,
      }),
      makeBall({
        seq: 4,
        deliveryNumber: 4,
        batterRuns: 0,
        totalRuns: 0,
        isWicket: true,
        wicketType: 'BOWLED',
        wicketsAfter: 1,
      }),
    ];

    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls }), { status: 200 }),
        );
      }
      if (url.includes('/api/matches/demo')) {
        return Promise.resolve(
          new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
        );
      }
      return Promise.resolve(new Response(JSON.stringify({}), { status: 404 }));
    });

    render(<App />);
    expect(screen.getByLabelText(/loading match centre/i)).toBeInTheDocument();

    expect(await screen.findByText('10/1')).toBeInTheDocument();
    expect(screen.getByText(/\(0\.5 \/ 10 ov\)/)).toBeInTheDocument();
    expect(screen.getByText('Batting Scorecard')).toBeInTheDocument();
    expect(screen.getByText('Bowling Scorecard')).toBeInTheDocument();
    expect(screen.getAllByLabelText(/wide, 1 extra run/i)).toHaveLength(2);
    expect(screen.getAllByLabelText(/no-ball, 1 total run/i)).toHaveLength(2);
    expect(screen.getAllByLabelText(/wicket \(bowled\)/i)).toHaveLength(2);
  });

  it('renders empty ball feed state when no deliveries have been bowled', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [] }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail({ lastSeq: 0 })), {
          status: 200,
        }),
      );
    });

    render(<App />);

    expect(
      await screen.findByText(/no deliveries recorded yet/i),
    ).toBeInTheDocument();
  });

  it('polls incrementally, deduplicates balls, ignores stale snapshots, and handles cycle transitions', async () => {
    vi.useFakeTimers();
    let pollCount = 0;

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        if (pollCount === 1) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                balls: [makeBall({ seq: 65, scoreAfter: 10 })],
              }),
              { status: 200 },
            ),
          );
        }
        // Return duplicate seq 65 + new seq 66
        return Promise.resolve(
          new Response(
            JSON.stringify({
              balls: [
                makeBall({ seq: 65, scoreAfter: 10 }),
                makeBall({ seq: 66, cycle: 2, scoreAfter: 4 }),
              ],
            }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/api/matches/demo')) {
        pollCount += 1;
        if (pollCount === 1) {
          return Promise.resolve(
            new Response(JSON.stringify(makeMatchDetail({ lastSeq: 65 })), {
              status: 200,
            }),
          );
        }
        if (pollCount === 2) {
          // Stale snapshot (lastSeq=60 < 65) should be ignored, then cycle 2
          return Promise.resolve(
            new Response(JSON.stringify(makeMatchDetail({ lastSeq: 60 })), {
              status: 200,
            }),
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify(
              makeMatchDetail({
                currentCycle: 2,
                lastSeq: 66,
                lastCycleResult: 'Mumbai Mavericks won by 8 runs',
              }),
            ),
            { status: 200 },
          ),
        );
      }
      return Promise.resolve(new Response(JSON.stringify({}), { status: 404 }));
    });

    const { unmount } = render(<App />);

    await act(async () => {
      await vi.advanceTimersByTimeAsync(10);
    });
    expect(screen.getByText('10/1')).toBeInTheDocument();
    // Initial bounded history request: max(0, 65 - 60) = 5
    expect(
      fetchMock.mock.calls.some(([u]) => u.toString().includes('since=5')),
    ).toBe(true);

    // Poll 2 (stale snapshot ignored, incremental since=65)
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(
      fetchMock.mock.calls.some(([u]) => u.toString().includes('since=65')),
    ).toBe(true);
    expect(screen.getByText('10/1')).toBeInTheDocument();

    // Poll 3 (cycle 2 transition)
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(screen.getByText('Cycle #2')).toBeInTheDocument();
    expect(
      screen.getByText(/mumbai mavericks won by 8 runs/i),
    ).toBeInTheDocument();
    // Deduplicated: 2 deliveries (seq 65 and 66), not 3
    expect(screen.getByText('2 recent deliveries')).toBeInTheDocument();

    const callsBeforeUnmount = fetchMock.mock.calls.length;
    unmount();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(4000);
    });
    expect(fetchMock.mock.calls.length).toBe(callsBeforeUnmount);
  });

  it('retains last valid scoreboard when polling fails and recovers automatically', async () => {
    vi.useFakeTimers();
    let shouldFail = false;

    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      if (shouldFail) {
        return Promise.reject(new Error('Backend unreachable'));
      }
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall({ seq: 2 })] }), {
            status: 200,
          }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);
    await act(async () => {
      await vi.advanceTimersByTimeAsync(10);
    });
    expect(screen.getByText('10/1')).toBeInTheDocument();

    shouldFail = true;
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(screen.getByText('10/1')).toBeInTheDocument();
    expect(screen.getByText(/reconnecting/i)).toBeInTheDocument();

    shouldFail = false;
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(screen.getByText(/rest polling \(2s\)/i)).toBeInTheDocument();
  });

  it('hides simulate button for FAN and allows ADMIN to invoke simulate API', async () => {
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, 'fan.jwt');
    sessionStorage.setItem(
      'krikbuzz_auth_user',
      JSON.stringify({ id: 'u1', email: 'f@e.com', name: 'Fan', role: 'FAN' }),
    );

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ id: 'u1', email: 'f@e.com', name: 'Fan', role: 'FAN' }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [] }), { status: 200 }),
        );
      }
      if (url.includes('/api/matches/demo/simulate')) {
        return Promise.resolve(
          new Response(JSON.stringify(makeBall({ seq: 3 })), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    const { unmount } = render(<App />);
    await screen.findByText('10/1');
    expect(
      screen.queryByRole('button', { name: /simulate next ball/i }),
    ).not.toBeInTheDocument();
    unmount();

    // Now render as ADMIN
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, 'admin.jwt');
    sessionStorage.setItem(
      'krikbuzz_auth_user',
      JSON.stringify({
        id: 'a1',
        email: 'a@e.com',
        name: 'Admin',
        role: 'ADMIN',
      }),
    );
    fetchMock.mockImplementation((input) => {
      const url = input.toString();
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: 'a1',
              email: 'a@e.com',
              name: 'Admin',
              role: 'ADMIN',
            }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [] }), { status: 200 }),
        );
      }
      if (url.includes('/api/matches/demo/simulate')) {
        return Promise.resolve(
          new Response(JSON.stringify(makeBall({ seq: 3 })), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);
    const simButton = await screen.findByRole('button', {
      name: /simulate next ball/i,
    });
    fireEvent.click(simButton);

    await waitFor(() => {
      const simCall = fetchMock.mock.calls.find(([u]) =>
        u.toString().endsWith('/api/matches/demo/simulate'),
      );
      expect(simCall).toBeDefined();
      const headers = simCall![1]?.headers as Record<string, string>;
      expect(headers.Authorization).toBe('Bearer admin.jwt');
    });
  });
});
