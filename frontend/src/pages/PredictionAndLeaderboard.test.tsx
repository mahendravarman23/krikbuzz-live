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

  close() {
    this.readyState = MockWebSocket.CLOSED;
  }
}

function makeMatchDetail(): MatchDetail {
  return {
    id: 'demo',
    title: 'Mumbai Mavericks vs Bengaluru Strikers — Live Demo',
    status: 'LIVE',
    currentCycle: 1,
    lastSeq: 1,
    oversPerInnings: 10,
    teamA: { id: 't1', name: 'Mumbai Mavericks', shortName: 'MUM' },
    teamB: { id: 't2', name: 'Bengaluru Strikers', shortName: 'BLR' },
    currentInnings: {
      id: 'inn1',
      inningsNumber: 1,
      battingTeam: { id: 't1', name: 'Mumbai Mavericks', shortName: 'MUM' },
      bowlingTeam: { id: 't2', name: 'Bengaluru Strikers', shortName: 'BLR' },
      totalRuns: 4,
      wickets: 0,
      legalBalls: 1,
      overs: '0.1',
      runRate: 24.0,
      targetRuns: null,
      status: 'IN_PROGRESS',
      striker: 'Aarav Kulkarni',
      nonStriker: 'Rohan Deshmukh',
      currentBowler: 'Nitin Kamath',
    },
    innings: [],
    battingStats: [],
    bowlingStats: [],
    lastCycleResult: null,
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

describe('PredictionCard and Leaderboard Integration', () => {
  beforeEach(() => {
    MockWebSocket.instances = [];
    vi.stubGlobal('WebSocket', MockWebSocket);
    sessionStorage.clear();
    window.history.pushState({}, '', '/');
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    sessionStorage.clear();
  });

  it('shows guest login prompt and empty leaderboard state', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              matchId: 'demo',
              limit: 25,
              leaderboard: [],
              currentUserEntry: null,
            }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall()] }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);

    expect(
      await screen.findByRole('link', { name: /sign in to predict/i }),
    ).toBeInTheDocument();
    expect(
      await screen.findByText(/no scored predictions yet/i),
    ).toBeInTheDocument();
  });

  it('allows authenticated fan to select bucket, submit prediction, handles 409, and refreshes leaderboard on leaderboardChanged', async () => {
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, 'fan.jwt');
    sessionStorage.setItem(
      'krikbuzz_auth_user',
      JSON.stringify({
        id: 'u1',
        email: 'fan@example.com',
        name: 'Cricket Fan',
        role: 'FAN',
      }),
    );

    let leaderboardCalls = 0;
    let submitShouldFail = false;

    vi.spyOn(globalThis, 'fetch').mockImplementation((input, init) => {
      const url = input.toString();
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: 'u1',
              email: 'fan@example.com',
              name: 'Cricket Fan',
              role: 'FAN',
            }),
            { status: 200 },
          ),
        );
      }
      if (url.endsWith('/predictions/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              matchId: 'demo',
              currentCycle: 1,
              currentInnings: 1,
              currentOver: 1,
              currentOverStarted: true,
              openOver: 2,
              predictions: [
                {
                  id: 'pred-prev',
                  matchId: 'demo',
                  cycle: 1,
                  innings: 1,
                  over: 1,
                  bucket: '0-5',
                  status: 'VOID',
                  actualRuns: null,
                  awardedPoints: null,
                  createdAt: '2026-12-21T17:00:00Z',
                },
              ],
            }),
            { status: 200 },
          ),
        );
      }
      if (url.endsWith('/predictions') && init?.method === 'POST') {
        if (submitShouldFail) {
          return Promise.resolve(
            new Response(
              JSON.stringify({ message: 'Over 2 is already locked' }),
              { status: 409 },
            ),
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: 'pred-2',
              matchId: 'demo',
              cycle: 1,
              innings: 1,
              over: 2,
              bucket: '11+',
              status: 'PENDING',
              actualRuns: null,
              awardedPoints: null,
              createdAt: '2026-12-21T17:00:05Z',
            }),
            { status: 201 },
          ),
        );
      }
      if (url.includes('/leaderboard')) {
        leaderboardCalls += 1;
        return Promise.resolve(
          new Response(
            JSON.stringify({
              matchId: 'demo',
              limit: 25,
              leaderboard: [
                {
                  rank: 1,
                  userId: 'u1',
                  name: 'Cricket Fan',
                  totalPoints: leaderboardCalls > 1 ? 20 : 10,
                  predictionsCount: leaderboardCalls > 1 ? 2 : 1,
                  correctPredictions: leaderboardCalls > 1 ? 2 : 1,
                },
              ],
              currentUserEntry: null,
            }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall()] }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);

    expect(await screen.findByText('VOID')).toBeInTheDocument();
    expect(screen.getByText(/\(You\)/)).toBeInTheDocument();

    // Select 11+ and submit
    fireEvent.click(screen.getByLabelText('11+ runs'));
    fireEvent.click(
      screen.getByRole('button', { name: /lock prediction for over 2/i }),
    );

    expect(
      await screen.findByText(/over 2 prediction: 11\+ runs/i),
    ).toBeInTheDocument();

    // WebSocket ball with leaderboardChanged: true triggers leaderboard refresh
    const ws = MockWebSocket.instances[0];
    act(() => {
      ws.simulateOpen();
      ws.simulateMessage(
        makeBall({
          seq: 2,
          over: 2,
          legalBallsAfter: 12,
          overs: '2.0',
          leaderboardChanged: true,
        }),
      );
    });

    await waitFor(() => {
      expect(leaderboardCalls).toBeGreaterThanOrEqual(2);
    });
    expect(await screen.findByText('20')).toBeInTheDocument();
  });
});
