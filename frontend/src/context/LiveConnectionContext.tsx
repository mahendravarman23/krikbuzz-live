import React, { createContext, useCallback, useContext, useState } from 'react';
import type { MatchConnectionState } from '../hooks/useLiveMatch';

export interface LiveConnectionInfo {
  connectionState: MatchConnectionState;
  isStale: boolean;
  lastUpdatedAt: Date | null;
  errorMessage: string | null;
  onRetry: () => void;
}

interface LiveConnectionContextValue {
  statusInfo: LiveConnectionInfo | null;
  setStatusInfo: (info: LiveConnectionInfo | null) => void;
}

const LiveConnectionContext = createContext<LiveConnectionContextValue>({
  statusInfo: null,
  setStatusInfo: () => {},
});

export const LiveConnectionProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const [statusInfo, setStatusInfoState] = useState<LiveConnectionInfo | null>(null);

  const setStatusInfo = useCallback((info: LiveConnectionInfo | null) => {
    setStatusInfoState(info);
  }, []);

  return (
    <LiveConnectionContext.Provider value={{ statusInfo, setStatusInfo }}>
      {children}
    </LiveConnectionContext.Provider>
  );
};

export function useLiveConnection(): LiveConnectionContextValue {
  return useContext(LiveConnectionContext);
}
