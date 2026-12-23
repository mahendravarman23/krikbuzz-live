import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { AUTH_TOKEN_STORAGE_KEY } from '../services/apiClient';
import type { BallEvent } from '../types/ball';
import type { MatchDetail } from '../types/match';

class MockWebSocket {
  static instances: MockWebSocket[] = [];
  static readonly CONNECTING = 0;
  static readonly OPEN = 1;
  static readonly CLOSING = 2;
  static readonly CLOSED = 3;

  readonly url: string;
  readyState = MockWebSocket.CONNECTING;
  onopen: ((ev: Event) => void) | null = null;
  onmessage: ((ev: MessageEvent) => void) | null = null;
  onerror: ((ev: Event) => void) | null = null;
  onclose: ((ev: CloseEvent) => void) | null = null;

  constructor(url: string) {
    this.url = url;
    MockWebSocket.instances.push(this);
  }

  simulateOpen() {
    this.readyState = MockWebSocket.OPEN;
    this.onopen?.(new Event('open'));
  }

  simulateMessage(data: unknown) {
    this.onmessage?.(
      new MessageEvent('message', { data: JSON.stringify(data) }),
    );
  }

  simulateClose() {
    this.readyState = MockWebSocket.CLOSED;
    this.onclose?.(new CloseEvent('close'));
  }

  close() {
    this.readyState = MockWebSocket.CLOSED;
  }
}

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

describe('MatchCentrePage with Native WebSocket', () => {
  beforeEach(() => {
    MockWebSocket.instances = [];
    vi.stubGlobal('WebSocket', MockWebSocket);
    sessionStorage.clear();
    window.history.pushState({}, '', '/');
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    sessionStorage.clear();
  });

  it('renders loading skeleton initially and displays scorecards and delivery badges (wide, no-ball, wicket)', async () => {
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
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail({ lastSeq: 4 })), {
          status: 200,
        }),
      );
    });

    render(<App />);
    expect(screen.getByLabelText(/loading match centre/i)).toBeInTheDocument();

    expect(await screen.findByText('10/1')).toBeInTheDocument();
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

  it('updates scoreboard via WebSocket without triggering REST polling on ordinary balls and ignores duplicates', async () => {
    const balls = [makeBall({ seq: 1 }), makeBall({ seq: 2, scoreAfter: 10 })];

    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail({ lastSeq: 2 })), {
          status: 200,
        }),
      );
    });

    render(<App />);
    expect(await screen.findByText('10/1')).toBeInTheDocument();

    expect(MockWebSocket.instances).toHaveLength(1);
    const ws = MockWebSocket.instances[0];
    expect(ws.url).toContain('/ws?matchId=demo&since=2');

    act(() => {
      ws.simulateOpen();
    });
    expect(screen.getAllByText(/^Live$/).length).toBeGreaterThanOrEqual(1);

    const restCallsAfterConnect = fetchMock.mock.calls.length;

    // Duplicate seq 2 ignored
    act(() => {
      ws.simulateMessage(makeBall({ seq: 2, scoreAfter: 99 }));
    });
    expect(screen.getByText('10/1')).toBeInTheDocument();

    // Ordinary balls (seq 3, 4) update scoreboard immediately with zero extra REST calls
    act(() => {
      ws.simulateMessage(
        makeBall({
          seq: 3,
          batterRuns: 4,
          totalRuns: 4,
          scoreAfter: 14,
          wicketsAfter: 1,
          legalBallsAfter: 4,
          overs: '0.4',
          runRate: 21.0,
        }),
      );
      ws.simulateMessage(
        makeBall({
          seq: 4,
          batterRuns: 2,
          totalRuns: 2,
          scoreAfter: 16,
          wicketsAfter: 1,
          legalBallsAfter: 5,
          overs: '0.5',
          runRate: 19.2,
        }),
      );
    });

    expect(screen.getAllByText('16/1').length).toBeGreaterThanOrEqual(1);
    expect(fetchMock.mock.calls.length).toBe(restCallsAfterConnect);
  });

  it('detects unexpected sequence gap and recovers missing balls via replay', async () => {
    let replayCalls = 0;
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        replayCalls += 1;
        if (replayCalls === 1) {
          return Promise.resolve(
            new Response(JSON.stringify({ balls: [makeBall({ seq: 2 })] }), {
              status: 200,
            }),
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              balls: [
                makeBall({ seq: 3, scoreAfter: 11 }),
                makeBall({ seq: 4, scoreAfter: 15 }),
              ],
            }),
            { status: 200 },
          ),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail({ lastSeq: 2 })), {
          status: 200,
        }),
      );
    });

    render(<App />);
    await screen.findByText('10/1');

    const ws = MockWebSocket.instances[0];
    act(() => {
      ws.simulateOpen();
      // Jump from seq 2 -> 4 (missing seq 3)
      ws.simulateMessage(makeBall({ seq: 4, scoreAfter: 15 }));
    });

    await waitFor(() => {
      expect(replayCalls).toBe(2);
    });
    expect(screen.getByText('3 recent deliveries')).toBeInTheDocument();
  });

  it('handles match cycle transition and updates lastCycleResult', async () => {
    let detailCall = 0;
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/chat')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', messages: [] }), { status: 200 }),
        );
      }
      if (url.includes('/summaries')) {
        return Promise.resolve(
          new Response(JSON.stringify({ summaries: [] }), { status: 200 }),
        );
      }
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', limit: 25, leaderboard: [], currentUserEntry: null }), { status: 200 }),
        );
      }
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall({ seq: 60 })] }), {
            status: 200,
          }),
        );
      }
      detailCall += 1;
      if (detailCall === 1) {
        return Promise.resolve(
          new Response(JSON.stringify(makeMatchDetail({ lastSeq: 60, currentCycle: 1 })), {
            status: 200,
          }),
        );
      }
      return Promise.resolve(
        new Response(
          JSON.stringify(
            makeMatchDetail({
              lastSeq: 61,
              currentCycle: 2,
              lastCycleResult: 'Mumbai Mavericks won by 8 runs',
            }),
          ),
          { status: 200 },
        ),
      );
    });

    render(<App />);
    await screen.findByText('Cycle #1');

    const ws = MockWebSocket.instances[0];
    act(() => {
      ws.simulateOpen();
      ws.simulateMessage(makeBall({ seq: 61, cycle: 2, scoreAfter: 4 }));
    });

    expect(await screen.findByText('Cycle #2')).toBeInTheDocument();
    expect(
      screen.getByText(/mumbai mavericks won by 8 runs/i),
    ).toBeInTheDocument();
  });

  it('shows error state on initial failure, retains scoreboard on disconnect, and cleans up on unmount', async () => {
    vi.useFakeTimers();
    let failInitial = true;

    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      if (failInitial) {
        return Promise.reject(new Error('Backend down'));
      }
      const url = input.toString();
      if (url.includes('/api/matches/demo/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall({ seq: 10 })] }), {
            status: 200,
          }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail({ lastSeq: 10 })), {
          status: 200,
        }),
      );
    });

    const { unmount } = render(<App />);

    await act(async () => {
      await vi.advanceTimersByTimeAsync(10);
    });
    expect(screen.getByText(/match data unavailable/i)).toBeInTheDocument();

    failInitial = false;
    fireEvent.click(screen.getByRole('button', { name: /retry connection/i }));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(10);
    });
    expect(screen.getByText('10/1')).toBeInTheDocument();
    expect(MockWebSocket.instances).toHaveLength(1);

    const ws1 = MockWebSocket.instances[0];
    act(() => {
      ws1.simulateOpen();
      ws1.simulateMessage(makeBall({ seq: 11, scoreAfter: 14 }));
    });

    act(() => {
      ws1.simulateClose();
    });
    expect(screen.getAllByText(/reconnecting/i).length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('14/0').length).toBeGreaterThanOrEqual(1);

    await act(async () => {
      await vi.advanceTimersByTimeAsync(1600);
    });

    expect(MockWebSocket.instances).toHaveLength(2);
    expect(MockWebSocket.instances[1].url).toContain('since=11');

    unmount();
    expect(MockWebSocket.instances[1].readyState).toBe(MockWebSocket.CLOSED);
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
      if (url.includes('/summaries')) {
        return Promise.resolve(
          new Response(JSON.stringify({ summaries: [] }), { status: 200 }),
        );
      }
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', limit: 25, leaderboard: [], currentUserEntry: null }), { status: 200 }),
        );
      }
      if (url.endsWith('/predictions/me')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', currentCycle: 1, currentInnings: 1, currentOver: 1, currentOverStarted: false, openOver: 1, predictions: [] }), { status: 200 }),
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
      if (url.includes('/summaries')) {
        return Promise.resolve(
          new Response(JSON.stringify({ summaries: [] }), { status: 200 }),
        );
      }
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', limit: 25, leaderboard: [], currentUserEntry: null }), { status: 200 }),
        );
      }
      if (url.endsWith('/predictions/me')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', currentCycle: 1, currentInnings: 1, currentOver: 1, currentOverStarted: false, openOver: 1, predictions: [] }), { status: 200 }),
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
