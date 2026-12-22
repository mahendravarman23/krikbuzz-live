import { Send } from 'lucide-react';
import { useState, type FormEvent, type KeyboardEvent } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

const MAX_CODE_POINTS = 500;

interface ChatComposerProps {
  isSending: boolean;
  sendError: string | null;
  onSend: (text: string) => Promise<boolean>;
}

export function ChatComposer({
  isSending,
  sendError,
  onSend,
}: ChatComposerProps) {
  const { isAuthenticated } = useAuth();
  const [text, setText] = useState('');

  const codePointCount = Array.from(text).length;
  const isOverLimit = codePointCount > MAX_CODE_POINTS;

  async function submitCurrent() {
    if (isSending || isOverLimit || !text.trim()) {
      return;
    }
    const ok = await onSend(text);
    if (ok) {
      setText('');
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void submitCurrent();
  }

  function handleKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      void submitCurrent();
    }
  }

  if (!isAuthenticated) {
    return (
      <div className="border-t border-slate-800 bg-slate-900/50 px-4 py-3 text-xs text-slate-300 flex items-center justify-between gap-3">
        <span>Sign in to join the live fan chat.</span>
        <Link
          to="/login"
          className="shrink-0 rounded-lg bg-teal-500 px-3 py-1.5 font-semibold text-slate-950 transition hover:bg-teal-400 focus:outline-none focus:ring-2 focus:ring-teal-300"
        >
          Sign in
        </Link>
      </div>
    );
  }

  return (
    <form
      onSubmit={handleSubmit}
      className="border-t border-slate-800 bg-slate-900/50 p-3.5 space-y-2"
    >
      {sendError && (
        <p role="alert" className="text-xs text-rose-300">
          {sendError}
        </p>
      )}

      <div className="flex items-end gap-2">
        <div className="flex-1">
          <label htmlFor="fan-chat-input" className="sr-only">
            Chat message
          </label>
          <textarea
            id="fan-chat-input"
            rows={2}
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder="Cheer on the match... (Enter to send, Shift+Enter for newline)"
            disabled={isSending}
            className="w-full resize-none rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-teal-500 focus:outline-none focus:ring-1 focus:ring-teal-500 disabled:opacity-60"
          />
        </div>
        <button
          type="submit"
          disabled={isSending || isOverLimit || !text.trim()}
          aria-label="Send chat message"
          className="inline-flex h-10 shrink-0 items-center justify-center gap-1.5 rounded-lg bg-teal-500 px-3.5 text-sm font-semibold text-slate-950 transition hover:bg-teal-400 focus:outline-none focus:ring-2 focus:ring-teal-300 disabled:cursor-not-allowed disabled:opacity-50"
        >
          <Send className="h-4 w-4" aria-hidden="true" />
          <span className="hidden sm:inline">
            {isSending ? 'Sending...' : 'Send'}
          </span>
        </button>
      </div>

      <div className="flex items-center justify-between text-[11px] text-slate-400">
        <span>AI-moderated • 5 msgs / 10s</span>
        <span className={isOverLimit ? 'font-semibold text-rose-300' : ''}>
          {codePointCount} / {MAX_CODE_POINTS}
        </span>
      </div>
    </form>
  );
}
