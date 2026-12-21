const DEFAULT_API_BASE_URL = 'http://localhost:8080';

/**
 * Returns the configured backend API base URL without a trailing slash.
 */
export function getApiBaseUrl(): string {
  const configured = import.meta.env.VITE_API_BASE_URL as string | undefined;
  const baseUrl = configured && configured.trim().length > 0
    ? configured.trim()
    : DEFAULT_API_BASE_URL;

  return baseUrl.replace(/\/+$/, '');
}
