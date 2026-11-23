import { ApiRequestError } from '@/services/api';

interface DescribedError {
  message: string;
  fieldErrors: Record<string, string>;
}

export function describeApiError(error: unknown, fallback: string): DescribedError {
  if (error instanceof ApiRequestError) {
    return { message: error.message, fieldErrors: error.fieldErrors };
  }
  return { message: fallback, fieldErrors: {} };
}
