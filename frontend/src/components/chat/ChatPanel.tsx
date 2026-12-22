import { MessageSquare, RefreshCw } from 'lucide-react';
import { useEffect, useRef } from 'react';
import { useAuth } from '../../context/AuthContext';
import type { MatchConnectionState } from '../../hooks/useLiveMatch';
import type { ChatMessageEvent } from '../../types/chat';
import { ChatComposer } from './ChatComposer';
import { ChatMessageItem } from './ChatMessageItem';

interface ChatPanelProps {
  messages: ChatMessageEvent[];
  isLoading: boolean;
  isSending: boolean;
  loadError: string | null;
  sendError: string | null;
  connectionState: MatchConnectionState;
  onSend: (text: string) => Promise<boolean>;
  onRetry: () => void;
}

export function ChatPanel({
  messages,
  isLoading,
  isSending,
  loadError,
  sendError,
  connectionState,
  onSend,
  onRetry,
}: ChatPanelProps) {
  const { user } = useAuth();
  const listRef = useRef<HTMLUListElement | null>(null);
  const stickToBottomRef = useRef<boolean>(true);

  function handleScroll() {
    const el = listRef.current;
    if (!el) return;
    const distanceFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight;
    stickToBottomRef.current = distanceFromBottom < 48;
  }

  useEffect(() => {
    const el = listRef.current;
    if (el && stickToBottomRef.current) {
      el.scrollTop = el.scrollHeight;
    }
  }, [messages.length]);

  return (
    <section
      aria-label="Live fan chat"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden flex flex-col"
    >
      <div className="flex items-center justify-between border-b border-slate-800 px-5 py-3.5">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-teal-300" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
            Fan Chat
          </h2>
        </div>
        <span
          className={`text-xs font-medium ${
            connectionState === 'live' ? 'text-teal-300' : 'text-amber-200'
          }`}
        >
          {connectionState === 'live' ? 'Live' : 'Syncing'}
        </span>
      </div>

      {isLoading ? (
        <p className="px-5 py-8 text-center text-sm text-slate-400">
          Loading fan chat...
        </p>
      ) : loadError ? (
        <div className="px-5 py-6 space-y-3 text-sm">
          <p role="alert" className="text-rose-300">
            {loadError}
          </p>
          <button
            type="button"
            onClick={onRetry}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-100 hover:bg-slate-700"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Retry</span>
          </button>
        </div>
      ) : messages.length === 0 ? (
        <p className="px-5 py-8 text-center text-sm text-slate-400">
          No chat messages yet. Start the conversation!
        </p>
      ) : (
        <ul
          ref={listRef}
          onScroll={handleScroll}
          className="space-y-2.5 p-4 max-h-80 overflow-y-auto"
        >
          {messages.map((msg) => (
            <ChatMessageItem
              key={msg.id}
              message={msg}
              isOwnMessage={user?.id === msg.userId}
            />
          ))}
        </ul>
      )}

      <ChatComposer
        isSending={isSending}
        sendError={sendError}
        onSend={onSend}
      />
    </section>
  );
}
