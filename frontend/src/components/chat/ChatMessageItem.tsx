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
          ? 'border-[#155F43]/25 bg-[#EAF3EE]/70'
          : 'border-[#DCE2D8] bg-[#FAFBFA]'
      }`}
    >
      <div className="flex items-center justify-between gap-2 text-xs">
        <span
          className={`font-semibold ${
            isOwnMessage ? 'text-[#155F43]' : 'text-[#17221C]'
          }`}
        >
          {message.name}
          {isOwnMessage && <span className="ml-1 text-[11px]">(You)</span>}
        </span>
        <span className="tabular-nums text-[#5A6B61]">{timeLabel}</span>
      </div>
      <p className="mt-1 whitespace-pre-wrap break-words text-[#17221C]">
        {message.text}
      </p>
    </li>
  );
}
