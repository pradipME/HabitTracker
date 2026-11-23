import type { AuthUser, LoginRequest, LoginResponse, RegisterRequest } from '@/types';
import { apiRequest } from './api';

export const authService = {
  register(payload: RegisterRequest): Promise<AuthUser> {
    return apiRequest<AuthUser>('/v1/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  login(payload: LoginRequest): Promise<LoginResponse> {
    return apiRequest<LoginResponse>('/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  getCurrentUser(): Promise<AuthUser> {
    return apiRequest<AuthUser>('/v1/auth/me', { method: 'GET' });
  },

  logout(): Promise<void> {
    return apiRequest<void>('/v1/auth/logout', { method: 'POST' });
  },
};
