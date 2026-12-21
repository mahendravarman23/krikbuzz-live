import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { AUTH_TOKEN_STORAGE_KEY } from '../services/apiClient';

describe('Frontend Authentication Flow', () => {
  beforeEach(() => {
    sessionStorage.clear();
    window.history.pushState({}, '', '/');
  });

  afterEach(() => {
    vi.restoreAllMocks();
    sessionStorage.clear();
  });

  it('validates signup form inputs before submitting', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ status: 'ok' }), { status: 200 }),
    );

    window.history.pushState({}, '', '/signup');
    render(<App />);

    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/name is required/i);

    fireEvent.change(screen.getByLabelText(/full name/i), {
      target: { value: 'Cricket Fan' },
    });
    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'invalid-email' },
    });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/valid email/i);

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'fan@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^password$/i), {
      target: { value: 'short' },
    });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/at least 8 characters/i);
  });

  it('shows loading and error states on login failure', async () => {
    let rejectOrResolveLogin: ((res: Response) => void) | null = null;
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/login')) {
        return new Promise<Response>((resolve) => {
          rejectOrResolveLogin = resolve;
        });
      }
      return Promise.resolve(new Response(JSON.stringify({ status: 'ok' }), { status: 200 }));
    });

    window.history.pushState({}, '', '/login');
    render(<App />);

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'fan@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^password$/i), {
      target: { value: 'wrong-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

    expect(screen.getByRole('button', { name: /signing in/i })).toBeDisabled();

    rejectOrResolveLogin!(
      new Response(JSON.stringify({ message: 'Invalid email or password' }), {
        status: 401,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Invalid email or password',
    );
  });

  it('authenticates, attaches bearer token on /api/auth/me, and supports logout', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/login')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              token: 'signed.jwt.token',
              user: {
                id: '11111111-1111-1111-1111-111111111111',
                email: 'fan@example.com',
                name: 'Cricket Fan',
                role: 'FAN',
              },
            }),
            { status: 200, headers: { 'Content-Type': 'application/json' } },
          ),
        );
      }
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: '11111111-1111-1111-1111-111111111111',
              email: 'fan@example.com',
              name: 'Cricket Fan',
              role: 'FAN',
            }),
            { status: 200, headers: { 'Content-Type': 'application/json' } },
          ),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify({ status: 'ok' }), { status: 200 }),
      );
    });

    window.history.pushState({}, '', '/login');
    render(<App />);

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'fan@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^password$/i), {
      target: { value: 'example-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByText('Cricket Fan')).toBeInTheDocument();
    expect(screen.getByText('FAN')).toBeInTheDocument();
    expect(sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)).toBe('signed.jwt.token');

    await waitFor(() => {
      const meCall = fetchMock.mock.calls.find(([req]) =>
        req.toString().endsWith('/api/auth/me'),
      );
      expect(meCall).toBeDefined();
      const headers = meCall![1]?.headers as Record<string, string>;
      expect(headers.Authorization).toBe('Bearer signed.jwt.token');
    });

    fireEvent.click(screen.getByRole('button', { name: /logout/i }));
    expect(sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)).toBeNull();
    expect(screen.getByRole('link', { name: /login/i })).toBeInTheDocument();
  });

  it('clears expired session and displays notice when /api/auth/me returns 401', async () => {
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, 'expired.jwt.token');
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/me')) {
        return Promise.resolve(
          new Response(JSON.stringify({ message: 'Authentication is required' }), {
            status: 401,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify({ status: 'ok' }), { status: 200 }),
      );
    });

    render(<App />);

    expect(
      await screen.findByText(/your session has expired/i),
    ).toBeInTheDocument();
    expect(sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)).toBeNull();
  });
});
