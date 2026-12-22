import type { ChatMessageEvent } from '../../types/chat';

interface ChatMessageItemProps {
  message: ChatMessageEvent;
  isOwnMessage: boolean;
}

export function ChatMessageItem({ message, isOwnMessage }: ChatMessageItemProps) {
  const timeLabel = new Date(message.createdAt).toLocaleTimeString([], {
    hour: '2-digit',
    minute: '2-digit',
  });

  return (
    <li
      className={`rounded-xl border px-3.5 py-2.5 text-sm ${
        isOwnMessage
          ? 'border-teal-500/30 bg-teal-500/10'
          : 'border-slate-800/80 bg-slate-900/60'
      }`}
    >
      <div className="flex items-center justify-between gap-2 text-xs">
        <span
          className={`font-semibold ${
            isOwnMessage ? 'text-teal-300' : 'text-slate-200'
          }`}
        >
          {message.name}
          {isOwnMessage && <span className="ml-1 text-[11px]">(You)</span>}
        </span>
        <span className="tabular-nums text-slate-400">{timeLabel}</span>
      </div>
      <p className="mt-1 whitespace-pre-wrap break-words text-slate-100">
        {message.text}
      </p>
    </li>
  );
}
