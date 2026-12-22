import { act, fireEvent, render, screen } from '@testing-library/react';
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

function makeBall(seq: number): BallEvent {
  return {
    type: 'ball',
    matchId: 'demo',
    seq,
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
    scoreAfter: 4 * seq,
    wicketsAfter: 0,
    legalBallsAfter: seq,
    overs: `0.${seq}`,
    runRate: 24.0,
    commentary: null,
    createdAt: '2026-12-22T00:00:00Z',
  };
}

describe('Fan Chat Panel Integration', () => {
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

  it('shows guest login prompt and loads safe chat history', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = input.toString();
      if (url.includes('/chat')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              matchId: 'demo',
              messages: [
                {
                  type: 'chat',
                  id: 'm1',
                  matchId: 'demo',
                  userId: 'u2',
                  name: 'Other Fan',
                  text: '<script>alert(1)</script> Great match!',
                  createdAt: '2026-12-22T00:00:00Z',
                },
              ],
            }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', limit: 25, leaderboard: [], currentUserEntry: null }), { status: 200 }),
        );
      }
      if (url.includes('/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall(1)] }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);

    expect(
      await screen.findByText(/sign in to join the live fan chat/i),
    ).toBeInTheDocument();
    expect(
      await screen.findByText('<script>alert(1)</script> Great match!'),
    ).toBeInTheDocument();
  });

  it('submits chat, deduplicates own WS message, handles 422/429/503, and keeps ball seq intact', async () => {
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

    let postAttempt = 0;
    vi.spyOn(globalThis, 'fetch').mockImplementation((input, init) => {
      const url = input.toString();
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ id: 'u1', email: 'fan@example.com', name: 'Cricket Fan', role: 'FAN' }),
            { status: 200 },
          ),
        );
      }
      if (url.includes('/chat') && init?.method === 'POST') {
        postAttempt += 1;
        if (postAttempt === 1) {
          return Promise.resolve(
            new Response(
              JSON.stringify({
                type: 'chat',
                id: 'msg-1',
                matchId: 'demo',
                userId: 'u1',
                name: 'Cricket Fan',
                text: 'What a six!',
                createdAt: '2026-12-22T00:00:05Z',
              }),
              { status: 201 },
            ),
          );
        }
        if (postAttempt === 2) {
          return Promise.resolve(
            new Response(JSON.stringify({ message: 'Rejected' }), { status: 422 }),
          );
        }
        if (postAttempt === 3) {
          return Promise.resolve(
            new Response(JSON.stringify({ message: 'Rate limited' }), { status: 429 }),
          );
        }
        return Promise.resolve(
          new Response(JSON.stringify({ message: 'Unavailable' }), { status: 503 }),
        );
      }
      if (url.includes('/chat')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', messages: [] }), { status: 200 }),
        );
      }
      if (url.endsWith('/predictions/me')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', currentCycle: 1, currentInnings: 1, currentOver: 1, currentOverStarted: true, openOver: 2, predictions: [] }), { status: 200 }),
        );
      }
      if (url.includes('/leaderboard')) {
        return Promise.resolve(
          new Response(JSON.stringify({ matchId: 'demo', limit: 25, leaderboard: [], currentUserEntry: null }), { status: 200 }),
        );
      }
      if (url.includes('/balls')) {
        return Promise.resolve(
          new Response(JSON.stringify({ balls: [makeBall(1)] }), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify(makeMatchDetail()), { status: 200 }),
      );
    });

    render(<App />);

    const input = await screen.findByLabelText(/^chat message$/i);
    const sendBtn = screen.getByRole('button', { name: /send chat message/i });

    // 1. Successful post
    fireEvent.change(input, { target: { value: 'What a six!' } });
    fireEvent.click(sendBtn);
    expect(await screen.findByText('What a six!')).toBeInTheDocument();

    // Duplicate WS broadcast of msg-1 + ball seq 2
    const ws = MockWebSocket.instances[0];
    act(() => {
      ws.simulateOpen();
      ws.simulateMessage({
        type: 'chat',
        id: 'msg-1',
        matchId: 'demo',
        userId: 'u1',
        name: 'Cricket Fan',
        text: 'What a six!',
        createdAt: '2026-12-22T00:00:05Z',
      });
      ws.simulateMessage(makeBall(2));
    });

    expect(screen.getAllByText('What a six!')).toHaveLength(1);
    expect(screen.getAllByText('8/0').length).toBeGreaterThanOrEqual(1);

    // 2. 422 moderation error
    fireEvent.change(input, { target: { value: 'bad text' } });
    fireEvent.click(sendBtn);
    expect(
      await screen.findByText(/message blocked by community moderation/i),
    ).toBeInTheDocument();

    // 3. 429 rate limit error
    fireEvent.change(input, { target: { value: 'too fast' } });
    fireEvent.click(sendBtn);
    expect(
      await screen.findByText(/rate limit reached/i),
    ).toBeInTheDocument();

    // 4. 503 unavailable error
    fireEvent.change(input, { target: { value: 'retry me' } });
    fireEvent.click(sendBtn);
    expect(
      await screen.findByText(/moderation service is temporarily unavailable/i),
    ).toBeInTheDocument();
  });
});
