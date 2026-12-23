export interface AskMatchRequest {
  question: string;
}

export interface AskMatchResponse {
  answer: string;
  grounded: boolean;
  cycle: number;
  asOfSeq: number;
  source: string;
  intent: string;
}
