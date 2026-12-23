import { useCallback, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../services/apiClient';
import { askMatchQuestion } from '../services/askService';
import type { AskMatchResponse } from '../types/ask';

export function useAskMatch(matchId: string) {
  const { token, logout } = useAuth();
  const [question, setQuestion] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [result, setResult] = useState<AskMatchResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [lastSubmittedQuestion, setLastSubmittedQuestion] = useState<string | null>(null);

  const submitQuestion = useCallback(
    async (rawQuestion: string) => {
      const trimmed = rawQuestion.trim();
      if (!trimmed) {
        setError('Please enter a match question.');
        return;
      }
      if (!token) {
        setError('Please sign in to ask match questions.');
        return;
      }

      setIsLoading(true);
      setError(null);
      setLastSubmittedQuestion(trimmed);
      try {
        const res = await askMatchQuestion(matchId, trimmed, token);
        setResult(res);
      } catch (err) {
        if (err instanceof ApiError) {
          if (err.status === 401) {
            logout();
            setError('Session expired. Please sign in again.');
          } else if (err.status === 429) {
            setError(err.message || 'Too many questions. Please wait a moment and try again.');
          } else if (err.status === 503) {
            setError('AI question service is temporarily unavailable. Please retry.');
          } else {
            setError(err.message || 'Unable to answer your question.');
          }
        } else {
          setError('Unable to reach the match Q&A service.');
        }
      } finally {
        setIsLoading(false);
      }
    },
    [matchId, token, logout],
  );

  const retry = useCallback(() => {
    if (lastSubmittedQuestion) {
      void submitQuestion(lastSubmittedQuestion);
    }
  }, [lastSubmittedQuestion, submitQuestion]);

  return {
    question,
    setQuestion,
    isLoading,
    result,
    error,
    submitQuestion,
    retry,
  };
}
