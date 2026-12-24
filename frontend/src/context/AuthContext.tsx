import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  ApiError,
  AUTH_TOKEN_STORAGE_KEY,
  registerUnauthorizedHandler,
} from '../services/apiClient';
import {
  fetchCurrentUser,
  login as loginRequest,
  signup as signupRequest,
} from '../services/authService';
import type { LoginPayload, SignupPayload, UserProfile } from '../types/auth';

const USER_STORAGE_KEY = 'krikbuzz_auth_user';

interface AuthContextValue {
  user: UserProfile | null;
  token: string | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  sessionExpiredMessage: string | null;
  clearSessionExpiredMessage: () => void;
  login: (payload: LoginPayload) => Promise<void>;
  signup: (payload: SignupPayload) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

function loadStoredUser(): UserProfile | null {
  try {
    const raw = sessionStorage.getItem(USER_STORAGE_KEY);
    return raw ? (JSON.parse(raw) as UserProfile) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() =>
    sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY),
  );
  const [user, setUser] = useState<UserProfile | null>(() => loadStoredUser());
  const [isInitializing, setIsInitializing] = useState<boolean>(() =>
    Boolean(sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)),
  );
  const [sessionExpiredMessage, setSessionExpiredMessage] = useState<string | null>(
    null,
  );

  const clearSession = useCallback((expired = false) => {
    sessionStorage.removeItem(AUTH_TOKEN_STORAGE_KEY);
    sessionStorage.removeItem(USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
    if (expired) {
      setSessionExpiredMessage('Your session has expired. Please sign in again.');
    }
  }, []);

  useEffect(() => {
    registerUnauthorizedHandler(() => {
      clearSession(true);
    });
    return () => {
      registerUnauthorizedHandler(null);
    };
  }, [clearSession]);

  useEffect(() => {
    if (!token) {
      setIsInitializing(false);
      return;
    }
    const controller = new AbortController();
    fetchCurrentUser(controller.signal)
      .then((profile) => {
        setUser(profile);
        sessionStorage.setItem(USER_STORAGE_KEY, JSON.stringify(profile));
      })
      .catch((err) => {
        if (!controller.signal.aborted) {
          if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
            clearSession(true);
          }
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsInitializing(false);
        }
      });

    return () => {
      controller.abort();
    };
  }, [token, clearSession]);

  const persistAuth = useCallback((nextToken: string, nextUser: UserProfile) => {
    sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, nextToken);
    sessionStorage.setItem(USER_STORAGE_KEY, JSON.stringify(nextUser));
    setToken(nextToken);
    setUser(nextUser);
    setSessionExpiredMessage(null);
  }, []);

  const login = useCallback(
    async (payload: LoginPayload) => {
      const response = await loginRequest(payload);
      persistAuth(response.token, response.user);
    },
    [persistAuth],
  );

  const signup = useCallback(
    async (payload: SignupPayload) => {
      const response = await signupRequest(payload);
      persistAuth(response.token, response.user);
    },
    [persistAuth],
  );

  const logout = useCallback(() => {
    clearSession(false);
    setSessionExpiredMessage(null);
  }, [clearSession]);

  const clearSessionExpiredMessage = useCallback(() => {
    setSessionExpiredMessage(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(token && user),
      isInitializing,
      sessionExpiredMessage,
      clearSessionExpiredMessage,
      login,
      signup,
      logout,
    }),
    [
      user,
      token,
      isInitializing,
      sessionExpiredMessage,
      clearSessionExpiredMessage,
      login,
      signup,
      logout,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}

export function useOptionalAuth(): AuthContextValue | null {
  return useContext(AuthContext) ?? null;
}
