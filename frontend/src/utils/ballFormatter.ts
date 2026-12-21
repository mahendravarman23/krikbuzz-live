import type { BallEvent } from '../types/ball';

export type DeliveryTone =
  | 'dot'
  | 'runs'
  | 'four'
  | 'six'
  | 'wicket'
  | 'wide'
  | 'noball'
  | 'extra';

export interface DeliveryBadge {
  shortLabel: string;
  accessibleLabel: string;
  tone: DeliveryTone;
}

/**
 * Maps a BallEvent to an accessible badge label and color tone.
 */
export function getDeliveryBadge(ball: BallEvent): DeliveryBadge {
  if (ball.isWicket) {
    return {
      shortLabel: 'W',
      accessibleLabel: `Wicket (${ball.wicketType ?? 'DISMISSED'})`,
      tone: 'wicket',
    };
  }
  if (ball.extraType === 'WIDE') {
    const label = ball.extraRuns > 1 ? `Wd+${ball.extraRuns - 1}` : 'Wd';
    return {
      shortLabel: label,
      accessibleLabel: `Wide, ${ball.extraRuns} extra run${ball.extraRuns === 1 ? '' : 's'}`,
      tone: 'wide',
    };
  }
  if (ball.extraType === 'NO_BALL') {
    const label = ball.batterRuns > 0 ? `Nb+${ball.batterRuns}` : 'Nb';
    return {
      shortLabel: label,
      accessibleLabel: `No-ball, ${ball.totalRuns} total run${ball.totalRuns === 1 ? '' : 's'}`,
      tone: 'noball',
    };
  }
  if (ball.extraType === 'BYE') {
    return {
      shortLabel: `${ball.extraRuns}B`,
      accessibleLabel: `Bye, ${ball.extraRuns} run${ball.extraRuns === 1 ? '' : 's'}`,
      tone: 'extra',
    };
  }
  if (ball.extraType === 'LEG_BYE') {
    return {
      shortLabel: `${ball.extraRuns}Lb`,
      accessibleLabel: `Leg-bye, ${ball.extraRuns} run${ball.extraRuns === 1 ? '' : 's'}`,
      tone: 'extra',
    };
  }
  if (ball.batterRuns === 4) {
    return {
      shortLabel: '4',
      accessibleLabel: 'Four runs',
      tone: 'four',
    };
  }
  if (ball.batterRuns === 6) {
    return {
      shortLabel: '6',
      accessibleLabel: 'Six runs',
      tone: 'six',
    };
  }
  if (ball.totalRuns === 0) {
    return {
      shortLabel: '•',
      accessibleLabel: 'Dot ball',
      tone: 'dot',
    };
  }
  return {
    shortLabel: String(ball.batterRuns),
    accessibleLabel: `${ball.batterRuns} run${ball.batterRuns === 1 ? '' : 's'}`,
    tone: 'runs',
  };
}

/**
 * Generates a deterministic, rule-based event description from ball fields.
 * Clearly distinct from Phase 9 AI commentary.
 */
export function buildRuleBasedDescription(ball: BallEvent): string {
  if (ball.isWicket) {
    const dismissal = ball.wicketType ? ball.wicketType.toLowerCase() : 'dismissed';
    return `Wicket: ${ball.batter} is ${dismissal} by ${ball.bowler}.`;
  }
  if (ball.extraType === 'WIDE') {
    return `Wide delivery by ${ball.bowler}. ${ball.extraRuns} extra run${ball.extraRuns === 1 ? '' : 's'}.`;
  }
  if (ball.extraType === 'NO_BALL') {
    if (ball.batterRuns > 0) {
      return `No-ball by ${ball.bowler}; ${ball.batter} scores ${ball.batterRuns} run${ball.batterRuns === 1 ? '' : 's'} (${ball.totalRuns} total).`;
    }
    return `No-ball by ${ball.bowler}. ${ball.extraRuns} extra run.`;
  }
  if (ball.extraType === 'BYE') {
    return `${ball.extraRuns} bye${ball.extraRuns === 1 ? '' : 's'} taken off ${ball.bowler}.`;
  }
  if (ball.extraType === 'LEG_BYE') {
    return `${ball.extraRuns} leg-bye${ball.extraRuns === 1 ? '' : 's'} off ${ball.bowler}.`;
  }
  if (ball.batterRuns === 0) {
    return `Dot ball from ${ball.bowler} to ${ball.batter}.`;
  }
  return `${ball.batter} scores ${ball.batterRuns} run${ball.batterRuns === 1 ? '' : 's'} off ${ball.bowler}.`;
}
