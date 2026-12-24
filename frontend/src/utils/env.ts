const DEFAULT_DEV_API_BASE_URL = 'http://localhost:8080';

function isDevOrTest(): boolean {
  return Boolean(import.meta.env.DEV) || import.meta.env.MODE === 'test';
}

/**
 * Returns the configured backend API base URL without a trailing slash.
 * In production builds without VITE_API_BASE_URL, returns '' for same-origin requests.
 */
export function getApiBaseUrl(): string {
  const configured = import.meta.env.VITE_API_BASE_URL as string | undefined;
  if (configured && configured.trim().length > 0) {
    return configured.trim().replace(/\/+$/, '');
  }
  return isDevOrTest() ? DEFAULT_DEV_API_BASE_URL : '';
}

/**
 * Returns the configured WebSocket base URL, or derives ws:// / wss://
 * from VITE_API_BASE_URL or window.location for same-origin deployments.
 */
export function getWsBaseUrl(): string {
  const configured = import.meta.env.VITE_WS_BASE_URL as string | undefined;
  if (configured && configured.trim().length > 0) {
    return configured.trim().replace(/\/+$/, '');
  }
  const apiUrl = getApiBaseUrl();
  if (apiUrl.startsWith('https://')) {
    return 'wss://' + apiUrl.slice('https://'.length);
  }
  if (apiUrl.startsWith('http://')) {
    return 'ws://' + apiUrl.slice('http://'.length);
  }
  if (typeof window !== 'undefined' && window.location?.host) {
    const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${wsProtocol}//${window.location.host}`;
  }
  return 'ws://localhost:8080';
}
