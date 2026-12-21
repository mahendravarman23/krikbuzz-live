const DEFAULT_API_BASE_URL = 'http://localhost:8080';

/**
 * Returns the configured backend API base URL without a trailing slash.
 */
export function getApiBaseUrl(): string {
  const configured = import.meta.env.VITE_API_BASE_URL as string | undefined;
  const baseUrl =
    configured && configured.trim().length > 0
      ? configured.trim()
      : DEFAULT_API_BASE_URL;

  return baseUrl.replace(/\/+$/, '');
}

/**
 * Returns the configured WebSocket base URL, or derives ws:// / wss:// from VITE_API_BASE_URL.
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
  return apiUrl;
}
