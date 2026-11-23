import type {
  AuthUser,
  AvatarUploadResponse,
  ChangePasswordRequest,
  UpdateProfileRequest,
  UpdateSettingsRequest,
  UserSettings,
} from '@/types';
import { apiRequest, apiRequestBlob } from './api';

/** Profile, avatar, password and persistent preference APIs for the current user. */
export const userService = {
  getProfile(): Promise<AuthUser> {
    return apiRequest<AuthUser>('/v1/users/me', { method: 'GET' });
  },

  updateProfile(payload: UpdateProfileRequest): Promise<AuthUser> {
    return apiRequest<AuthUser>('/v1/users/me', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  uploadAvatar(file: File): Promise<AvatarUploadResponse> {
    const body = new FormData();
    body.append('file', file);
    return apiRequest<AvatarUploadResponse>('/v1/users/me/avatar', {
      method: 'POST',
      body,
    });
  },

  getAvatar(): Promise<Blob> {
    return apiRequestBlob('/v1/users/me/avatar');
  },

  changePassword(payload: ChangePasswordRequest): Promise<void> {
    return apiRequest<void>('/v1/users/me/password', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  getSettings(): Promise<UserSettings> {
    return apiRequest<UserSettings>('/v1/users/me/settings', { method: 'GET' });
  },

  updateSettings(payload: UpdateSettingsRequest): Promise<UserSettings> {
    return apiRequest<UserSettings>('/v1/users/me/settings', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
};
