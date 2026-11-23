/**
 * In-memory access token store. Tokens are deliberately never written to
 * localStorage or sessionStorage. A page refresh therefore signs the user out,
 * which is the expected behavior for this phase.
 */
let accessToken: string | null = null;

export const UNAUTHORIZED_EVENT = 'habitflow:unauthorized';

export const tokenStore = {
  getAccessToken(): string | null {
    return accessToken;
  },

  setAccessToken(token: string | null): void {
    accessToken = token;
  },

  clear(): void {
    accessToken = null;
  },
};
