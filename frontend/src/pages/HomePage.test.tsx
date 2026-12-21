import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { HomePage } from './HomePage';

describe('HomePage health connectivity', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('displays loading state while health check is pending', () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(
      () => new Promise(() => {}),
    );

    render(<HomePage />);

    expect(screen.getByText(/checking backend health/i)).toBeInTheDocument();
  });

  it('displays connected state when backend returns status ok', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ status: 'ok' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    render(<HomePage />);

    expect(
      await screen.findByText(/connected \(status: ok\)/i),
    ).toBeInTheDocument();
  });

  it('displays error state when backend request fails and retries on click', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockRejectedValueOnce(new Error('Network down'))
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ status: 'ok' }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      );

    render(<HomePage />);

    expect(await screen.findByText(/disconnected/i)).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Network down');

    fireEvent.click(screen.getByRole('button', { name: /retry/i }));

    await waitFor(() => {
      expect(
        screen.getByText(/connected \(status: ok\)/i),
      ).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});
