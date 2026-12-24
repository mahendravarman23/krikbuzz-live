import { HelpCircle, Mic, MicOff, RefreshCw, Send } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useAskMatch } from '../../hooks/useAskMatch';

interface SpeechRecognitionAlternativeLike {
  transcript: string;
}

interface SpeechRecognitionResultLike {
  0: SpeechRecognitionAlternativeLike;
}

interface SpeechRecognitionEventLike {
  results: ArrayLike<SpeechRecognitionResultLike>;
}

interface SpeechRecognitionLike {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

function getSpeechRecognitionConstructor():
  | (new () => SpeechRecognitionLike)
  | null {
  if (typeof window === 'undefined') return null;
  const w = window as unknown as {
    SpeechRecognition?: new () => SpeechRecognitionLike;
    webkitSpeechRecognition?: new () => SpeechRecognitionLike;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

interface AskMatchPanelProps {
  matchId: string;
}

const SUGGESTED_QUESTIONS = [
  'Who is the top scorer?',
  'Who has taken the most wickets?',
  'What is the current run rate?',
  'How many runs are required?',
  'Who won the previous match?',
];

export function AskMatchPanel({ matchId }: AskMatchPanelProps) {
  const { user } = useAuth();
  const {
    question,
    setQuestion,
    isLoading,
    result,
    error,
    submitQuestion,
    retry,
  } = useAskMatch(matchId);

  const [isListening, setIsListening] = useState(false);
  const [voiceError, setVoiceError] = useState<string | null>(null);
  const speechSupported = getSpeechRecognitionConstructor() !== null;

  const handleVoiceInput = () => {
    const SpeechRec = getSpeechRecognitionConstructor();
    if (!SpeechRec || isListening) {
      return;
    }
    setVoiceError(null);
    setIsListening(true);
    try {
      const recognition = new SpeechRec();
      recognition.lang = 'en-US';
      recognition.interimResults = false;
      recognition.maxAlternatives = 1;
      recognition.onresult = (event) => {
        const transcript = event.results?.[0]?.[0]?.transcript?.trim() ?? '';
        if (transcript) {
          setQuestion(transcript);
        }
        setIsListening(false);
      };
      recognition.onerror = () => {
        setVoiceError('Microphone unavailable or permission denied. You can type your question.');
        setIsListening(false);
      };
      recognition.onend = () => {
        setIsListening(false);
      };
      recognition.start();
    } catch {
      setVoiceError('Voice input could not be started. You can type your question.');
      setIsListening(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    void submitQuestion(question);
  };

  return (
    <section
      aria-label="Ask the Match AI Q&A"
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="flex items-center justify-between border-b border-[#DCE2D8] px-5 py-3.5">
        <div className="flex items-center gap-2">
          <HelpCircle className="h-4 w-4 text-[#155F43]" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
            Ask the Match
          </h2>
        </div>
        <span className="text-[11px] font-medium text-[#5A6B61]">
          Grounded in stored stats
        </span>
      </div>

      <div className="p-5 space-y-4">
        {!user ? (
          <div className="rounded-xl border border-[#DCE2D8] bg-[#F6F7F4] p-4 text-sm text-[#35463D] flex flex-wrap items-center justify-between gap-3">
            <span>Sign in to ask grounded questions about this match.</span>
            <Link
              to="/login"
              className="rounded-xl bg-[#155F43] px-3.5 py-1.5 text-xs font-semibold text-white transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43]"
            >
              Sign in
            </Link>
          </div>
        ) : (
          <>
            <div className="flex flex-wrap gap-1.5" aria-label="Suggested questions">
              {SUGGESTED_QUESTIONS.map((q) => (
                <button
                  key={q}
                  type="button"
                  disabled={isLoading}
                  onClick={() => {
                    setQuestion(q);
                    void submitQuestion(q);
                  }}
                  className="rounded-full border border-[#DCE2D8] bg-[#F6F7F4] px-3 py-1 text-xs font-medium text-[#35463D] transition hover:border-[#155F43] hover:bg-[#EAF3EE] hover:text-[#155F43] disabled:opacity-50 focus:outline-none focus:ring-2 focus:ring-[#155F43]"
                >
                  {q}
                </button>
              ))}
            </div>

            <form onSubmit={handleSubmit} className="flex gap-2">
              <label htmlFor="ask-match-input" className="sr-only">
                Ask a question about the match
              </label>
              <input
                id="ask-match-input"
                type="text"
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                maxLength={300}
                placeholder="Ask about score, top scorer, bowler, run rate..."
                disabled={isLoading}
                className="min-w-0 flex-1 rounded-xl border border-[#DCE2D8] bg-[#FAFBFA] px-3.5 py-2 text-sm text-[#17221C] placeholder-[#6B7B72] focus:border-[#155F43] focus:bg-white focus:outline-none focus:ring-1 focus:ring-[#155F43] disabled:opacity-60"
              />
              {speechSupported && (
                <button
                  type="button"
                  onClick={handleVoiceInput}
                  disabled={isLoading || isListening}
                  aria-label={isListening ? 'Listening for question' : 'Speak your question'}
                  title={isListening ? 'Listening...' : 'Speak your question'}
                  className={`inline-flex items-center justify-center rounded-xl border px-3 py-2 text-sm transition focus:outline-none focus:ring-2 focus:ring-[#155F43] disabled:opacity-50 ${
                    isListening
                      ? 'border-[#155F43] bg-[#EAF3EE] text-[#155F43]'
                      : 'border-[#DCE2D8] bg-[#F6F7F4] text-[#35463D] hover:border-[#155F43] hover:text-[#155F43]'
                  }`}
                >
                  {isListening ? (
                    <MicOff className="h-4 w-4" aria-hidden="true" />
                  ) : (
                    <Mic className="h-4 w-4" aria-hidden="true" />
                  )}
                </button>
              )}
              <button
                type="submit"
                disabled={isLoading || !question.trim()}
                className="inline-flex items-center gap-1.5 rounded-xl bg-[#155F43] px-4 py-2 text-sm font-semibold text-white transition hover:bg-[#114D36] disabled:cursor-not-allowed disabled:opacity-50 focus:outline-none focus:ring-2 focus:ring-[#155F43]"
              >
                <Send className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{isLoading ? 'Asking...' : 'Ask'}</span>
              </button>
            </form>

            {voiceError && (
              <p role="status" className="text-xs font-medium text-amber-800">
                {voiceError}
              </p>
            )}

            {error && (
              <div
                role="alert"
                className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-800"
              >
                <span>{error}</span>
                <button
                  type="button"
                  onClick={retry}
                  className="inline-flex items-center gap-1 rounded-md border border-rose-300 bg-white px-2 py-1 text-[11px] font-semibold text-rose-800 hover:bg-rose-100"
                >
                  <RefreshCw className="h-3 w-3" aria-hidden="true" />
                  <span>Retry</span>
                </button>
              </div>
            )}

            {result && !error && (
              <div
                aria-live="polite"
                className={`rounded-xl border p-3.5 space-y-2 ${
                  result.grounded
                    ? 'border-[#155F43]/25 bg-[#EAF3EE]/60'
                    : 'border-amber-200 bg-amber-50'
                }`}
              >
                <p className="text-sm font-medium text-[#17221C]">{result.answer}</p>
                <div className="flex flex-wrap items-center gap-2 text-[11px] text-[#5A6B61] tabular-nums">
                  <span
                    className={`rounded px-1.5 py-0.5 font-semibold uppercase ${
                      result.grounded
                        ? 'bg-[#EAF3EE] text-[#155F43] border border-[#155F43]/20'
                        : 'bg-amber-100 text-amber-900 border border-amber-300'
                    }`}
                  >
                    {result.grounded ? 'Verified Data' : 'Unsupported'}
                  </span>
                  <span>Cycle {result.cycle}</span>
                  <span>•</span>
                  <span>As of seq {result.asOfSeq}</span>
                  <span>•</span>
                  <span>Source: {result.source}</span>
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </section>
  );
}
