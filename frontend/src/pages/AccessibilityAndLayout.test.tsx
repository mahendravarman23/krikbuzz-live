import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { LiveScoreboard } from '../components/match/LiveScoreboard';
import { ConnectionStatus } from '../components/match/ConnectionStatus';
import { InningsSummariesPanel } from '../components/match/InningsSummariesPanel';
import { MatchHeader } from '../components/match/MatchHeader';
import { MatchSectionNav } from '../components/match/MatchSectionNav';
import { AuthProvider } from '../context/AuthContext';
import { MainLayout } from '../layouts/MainLayout';
import type { MatchDetail } from '../types/match';

const chaseMatch: MatchDetail = {
  id: 'demo',
  title: 'Mumbai Mavericks vs Bengaluru Strikers',
  status: 'LIVE',
  currentCycle: 2,
  lastSeq: 85,
  oversPerInnings: 10,
  teamA: { id: 'a', name: 'Mumbai Mavericks', shortName: 'MUM' },
  teamB: { id: 'b', name: 'Bengaluru Strikers', shortName: 'BLR' },
  currentInnings: {
    id: 'inn-2',
    inningsNumber: 2,
    battingTeam: { id: 'b', name: 'Bengaluru Strikers', shortName: 'BLR' },
    bowlingTeam: { id: 'a', name: 'Mumbai Mavericks', shortName: 'MUM' },
    totalRuns: 45,
    wickets: 2,
    legalBalls: 30,
    overs: '5.0',
    runRate: 9.0,
    targetRuns: 90,
    status: 'IN_PROGRESS',
    striker: 'Rohan Deshmukh',
    nonStriker: 'Vikram Nair',
    currentBowler: 'Nitin Kamath',
  },
  innings: [
    {
      id: 'inn-1',
      inningsNumber: 1,
      battingTeam: { id: 'a', name: 'Mumbai Mavericks', shortName: 'MUM' },
      bowlingTeam: { id: 'b', name: 'Bengaluru Strikers', shortName: 'BLR' },
      totalRuns: 89,
      wickets: 5,
      legalBalls: 60,
      overs: '10.0',
      runRate: 8.9,
      targetRuns: null,
      status: 'COMPLETED',
      striker: null,
      nonStriker: null,
      currentBowler: null,
    },
  ],
  battingStats: [],
  bowlingStats: [],
  lastCycleResult: null,
};

describe('Phase 10 Accessibility, Navigation and Broadcast UI', () => {
  it('renders skip-to-content link and main landmark in MainLayout', () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <MainLayout>
            <div>Match Content</div>
          </MainLayout>
        </AuthProvider>
      </MemoryRouter>,
    );

    const skip = screen.getByRole('link', { name: /skip to main content/i });
    expect(skip).toHaveAttribute('href', '#main-content');
    expect(screen.getByRole('main')).toHaveAttribute('id', 'main-content');
  });

  it('labels match as Simulated Demo and renders accessible section jump links', () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <MatchHeader
            match={chaseMatch}
            isStale={false}
            onSimulated={async () => {}}
          />
          <MatchSectionNav />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByText('Simulated Demo')).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: /match sections/i });
    expect(nav).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Scorecard' })).toHaveAttribute('href', '#scorecard');
    expect(screen.getByRole('link', { name: 'Commentary' })).toHaveAttribute('href', '#commentary');
    expect(screen.getByRole('link', { name: 'Predictions' })).toHaveAttribute('href', '#predictions');
    expect(screen.getByRole('link', { name: 'Leaderboard' })).toHaveAttribute('href', '#leaderboard');
    expect(screen.getByRole('link', { name: 'Fan Chat' })).toHaveAttribute('href', '#fan-chat');
    expect(screen.getByRole('link', { name: 'Ask the Match' })).toHaveAttribute('href', '#ask-match');
  });

  it('renders chase progress bar with ARIA values during second innings', () => {
    render(<LiveScoreboard match={chaseMatch} />);
    const bar = screen.getByRole('progressbar', { name: /chase progress/i });
    expect(bar).toHaveAttribute('aria-valuemin', '0');
    expect(bar).toHaveAttribute('aria-valuemax', '90');
    expect(bar).toHaveAttribute('aria-valuenow', '45');
  });

  it('renders honest offline cached scorecard banner and innings summaries', () => {
    render(
      <>
        <ConnectionStatus
          connectionState="offline"
          isStale={true}
          lastUpdatedAt={new Date('2026-12-23T05:00:00Z')}
          errorMessage={null}
          onRetry={() => {}}
        />
        <InningsSummariesPanel
          summaries={[
            {
              type: 'innings_summary',
              id: 's1',
              matchId: 'demo',
              cycle: 1,
              innings: 1,
              battingTeamShort: 'MUM',
              totalRuns: 88,
              wickets: 4,
              overs: '10.0',
              highlights: [
                'Mumbai Mavericks posted 88/4 in 10.0 overs.',
                'Kabir Sawant scored 34 runs off 20 balls.',
                'Nitin Kamath took 2 wickets for 16 runs.',
              ],
              source: 'AI',
              createdAt: '2026-12-23T05:00:00Z',
            },
          ]}
        />
      </>,
    );

    expect(
      screen.getByText(/OFFLINE — Cached scorecard \(not live\)/i),
    ).toBeInTheDocument();
    expect(screen.getByText(/Last updated/i)).toBeInTheDocument();
    expect(screen.getByText('AI Summary')).toBeInTheDocument();
    expect(
      screen.getByText(/Kabir Sawant scored 34 runs off 20 balls/i),
    ).toBeInTheDocument();
  });
});
