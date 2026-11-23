import type { CategoryRequest, CategoryResponse } from '@/types';
import { apiRequest } from './api';

/** Custom category CRUD plus the built-in categories returned by the backend. */
export const categoryService = {
  listCategories(): Promise<CategoryResponse[]> {
    return apiRequest<CategoryResponse[]>('/v1/categories', { method: 'GET' });
  },

  createCategory(payload: CategoryRequest): Promise<CategoryResponse> {
    return apiRequest<CategoryResponse>('/v1/categories', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  updateCategory(id: string, payload: CategoryRequest): Promise<CategoryResponse> {
    return apiRequest<CategoryResponse>(`/v1/categories/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  deleteCategory(id: string, reassignTo?: string): Promise<void> {
    const params = new URLSearchParams();
    if (reassignTo) params.set('reassignTo', reassignTo);
    const suffix = params.toString();
    return apiRequest<void>(`/v1/categories/${id}${suffix ? `?${suffix}` : ''}`, {
      method: 'DELETE',
    });
  },
};
