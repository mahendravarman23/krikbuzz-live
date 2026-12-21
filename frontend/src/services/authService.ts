import { apiGet, apiPost } from './apiClient';
import type {
  AuthResponse,
  LoginPayload,
  SignupPayload,
  UserProfile,
} from '../types/auth';

export async function signup(payload: SignupPayload): Promise<AuthResponse> {
  return apiPost<AuthResponse>('/api/auth/signup', payload);
}

export async function login(payload: LoginPayload): Promise<AuthResponse> {
  return apiPost<AuthResponse>('/api/auth/login', payload);
}

export async function fetchCurrentUser(signal?: AbortSignal): Promise<UserProfile> {
  return apiGet<UserProfile>('/api/auth/me', signal);
}
