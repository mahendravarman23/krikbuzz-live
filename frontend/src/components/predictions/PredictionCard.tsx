import { Target } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import type { MatchDetail } from '../../types/match';
import type {
  CreatePredictionPayload,
  PredictionBucket,
  PredictionRecord,
  UserPredictionsResponse,
} from '../../types/prediction';

interface PredictionCardProps {
  match: MatchDetail;
  predictionState: UserPredictionsResponse | null;
  predictions: PredictionRecord[];
  isSubmitting: boolean;
  submitError: string | null;
  onSubmit: (payload: CreatePredictionPayload) => Promise<boolean>;
}

const BUCKET_OPTIONS: { value: PredictionBucket; label: string }[] = [
  { value: '0-5', label: '0-5 runs' },
  { value: '6-10', label: '6-10 runs' },
  { value: '11+', label: '11+ runs' },
];

export function PredictionCard({
  match,
  predictionState,
  predictions,
  isSubmitting,
  submitError,
  onSubmit,
}: PredictionCardProps) {
  const { isAuthenticated } = useAuth();
  const [selectedBucket, setSelectedBucket] = useState<PredictionBucket>('6-10');

  const inningsNumber =
    predictionState?.currentInnings ?? match.currentInnings?.inningsNumber ?? null;
  const openOver = predictionState?.openOver ?? null;

  const existingForOpenOver =
    inningsNumber !== null && openOver !== null
      ? predictions.find(
          (p) =>
            p.cycle === match.currentCycle &&
            p.innings === inningsNumber &&
            p.over === openOver,
        ) ?? null
      : null;

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (inningsNumber === null || openOver === null || isSubmitting) {
      return;
    }
    await onSubmit({
      innings: inningsNumber,
      over: openOver,
      bucket: selectedBucket,
      expectedCycle: match.currentCycle,
    });
  }

  return (
    <section
      aria-label="Over prediction"
      className="rounded-2xl border border-[#DCE2D8] bg-white p-5 space-y-4 shadow-xs"
    >
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Target className="h-4 w-4 text-[#155F43]" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
            Predict Next Over
          </h2>
        </div>
        {inningsNumber !== null && (
          <span className="text-xs font-medium text-[#5A6B61]">
            Cycle #{match.currentCycle} • Innings {inningsNumber}
          </span>
        )}
      </div>

      {!isAuthenticated ? (
        <div className="rounded-xl border border-[#DCE2D8] bg-[#F6F7F4] p-4 text-sm text-[#35463D] space-y-3">
          <p>
            Sign in to predict total runs in the upcoming over and earn
            leaderboard points (10 pts exact, 3 pts adjacent).
          </p>
          <Link
            to="/login"
            className="inline-flex items-center justify-center rounded-xl bg-[#155F43] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43]"
          >
            Sign in to predict
          </Link>
        </div>
      ) : openOver === null ? (
        <p className="rounded-xl border border-[#DCE2D8] bg-[#F6F7F4] p-4 text-sm text-[#5A6B61]">
          Prediction window is closed for the current innings.
        </p>
      ) : existingForOpenOver ? (
        <div className="rounded-xl border border-[#155F43]/25 bg-[#EAF3EE] p-4 space-y-1.5">
          <div className="flex items-center justify-between text-sm">
            <span className="font-semibold text-[#17221C]">
              Over {openOver} Prediction: {existingForOpenOver.bucket} runs
            </span>
            <span className="rounded bg-white px-2 py-0.5 text-xs font-bold text-[#155F43] border border-[#155F43]/20">
              {existingForOpenOver.status}
            </span>
          </div>
          {existingForOpenOver.awardedPoints !== null && (
            <p className="text-xs font-medium text-[#155F43]">
              Awarded: {existingForOpenOver.awardedPoints} pts
            </p>
          )}
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-3.5">
          <p className="text-sm text-[#35463D]">
            Open for <strong className="text-[#17221C]">Over {openOver}</strong>{' '}
            (locks at first delivery)
          </p>

          <fieldset className="grid grid-cols-3 gap-2">
            <legend className="sr-only">Select run bucket for Over {openOver}</legend>
            {BUCKET_OPTIONS.map((option) => {
              const checked = selectedBucket === option.value;
              return (
                <label
                  key={option.value}
                  className={`flex min-h-[40px] cursor-pointer items-center justify-center rounded-xl border px-2.5 py-2 text-xs font-semibold transition focus-within:ring-2 focus-within:ring-[#155F43] sm:text-sm ${
                    checked
                      ? 'border-[#155F43] bg-[#EAF3EE] text-[#155F43]'
                      : 'border-[#DCE2D8] bg-[#F6F7F4] text-[#35463D] hover:border-[#B6C2B5]'
                  }`}
                >
                  <input
                    type="radio"
                    name="prediction-bucket"
                    value={option.value}
                    checked={checked}
                    onChange={() => setSelectedBucket(option.value)}
                    className="sr-only"
                  />
                  <span>{option.label}</span>
                </label>
              );
            })}
          </fieldset>

          {submitError && (
            <p role="alert" className="text-xs font-medium text-rose-700">
              {submitError}
            </p>
          )}

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full min-h-[42px] rounded-xl bg-[#155F43] px-4 py-2 text-sm font-semibold text-white transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43] focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {isSubmitting
              ? 'Submitting...'
              : `Lock Prediction for Over ${openOver}`}
          </button>
        </form>
      )}

      <p className="text-[11px] text-[#5A6B61]">
        Scoring: 10 pts exact, 3 pts adjacent. Incomplete overs are marked VOID.
      </p>
    </section>
  );
}
