import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { HABIT_COLORS, HABIT_ICONS } from '@/data/habitOptions';
import { categoryService } from '@/services/categoryService';
import type { CategoryRequest, CategoryResponse, HabitIconName } from '@/types';
import { cn } from '@/utils/cn';
import { invalidateHabitData } from '@/utils/cache';
import { describeApiError } from '@/utils/errors';
import { useToast } from '@/context/ToastContext';
import { HABIT_ICON_COMPONENTS } from '@/components/habits/habitIcons';

interface CategoryFormModalProps {
  open: boolean;
  category: CategoryResponse | null;
  onClose: () => void;
}

interface FormState {
  name: string;
  icon: HabitIconName;
  color: string;
}

function emptyForm(): FormState {
  return { name: '', icon: 'target', color: '#6C5CE7' };
}

function formFromCategory(category: CategoryResponse): FormState {
  return { name: category.name, icon: category.icon, color: category.color };
}

export function CategoryFormModal({ open, category, onClose }: CategoryFormModalProps) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [form, setForm] = useState<FormState>(emptyForm);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setForm(category ? formFromCategory(category) : emptyForm());
    setError(null);
  }, [open, category]);

  const mutation = useMutation({
    mutationFn: (payload: CategoryRequest) =>
      category
        ? categoryService.updateCategory(category.id, payload)
        : categoryService.createCategory(payload),
    onSuccess: () => {
      invalidateHabitData(queryClient);
      showToast(category ? 'Category updated.' : 'Category created.', 'success');
      onClose();
    },
    onError: (cause: unknown) => {
      const described = describeApiError(cause, 'Unable to save this category.');
      setError(described.message);
      showToast(described.message, 'error');
    },
  });

  const submit = (event: FormEvent<HTMLFormElement>): void => {
    event.preventDefault();
    setError(null);
    const name = form.name.trim();
    if (!name) {
      setError('Category name is required.');
      return;
    }
    if (name.length > 60) {
      setError('Category name must be 60 characters or fewer.');
      return;
    }
    mutation.mutate({ name, icon: form.icon, color: form.color });
  };

  const PreviewIcon = HABIT_ICON_COMPONENTS[form.icon];

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={category ? 'Edit category' : 'Create a custom category'}
      description="Organise habits with a name, icon and colour of your own."
      maxWidth="max-w-xl"
      footer={
        <>
          <Button variant="ghost" disabled={mutation.isPending} onClick={onClose}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="category-form"
            loading={mutation.isPending}
            disabled={mutation.isPending}
          >
            {category ? 'Save changes' : 'Create category'}
          </Button>
        </>
      }
    >
      <form id="category-form" className="space-y-5" onSubmit={submit}>
        <div className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3">
          <div
            className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border"
            style={{
              backgroundColor: `${form.color}22`,
              borderColor: `${form.color}55`,
              color: form.color,
            }}
          >
            <PreviewIcon size={20} />
          </div>
          <div className="min-w-0">
            <p className="truncate font-medium text-text">{form.name.trim() || 'Category preview'}</p>
            <p className="text-xs text-muted">This is how the category will appear on your habits.</p>
          </div>
        </div>

        <Input
          label="Category name"
          placeholder="e.g., Creative"
          value={form.name}
          error={error ?? undefined}
          maxLength={60}
          disabled={mutation.isPending}
          onChange={(event) => setForm((previous) => ({ ...previous, name: event.target.value }))}
        />

        <div>
          <p className="mb-2 text-sm font-medium text-text-secondary">Icon</p>
          <div className="grid grid-cols-6 gap-2 sm:grid-cols-12">
            {HABIT_ICONS.map((icon) => {
              const Icon = HABIT_ICON_COMPONENTS[icon.value];
              const selected = form.icon === icon.value;
              return (
                <button
                  key={icon.value}
                  type="button"
                  title={icon.label}
                  aria-label={icon.label}
                  aria-pressed={selected}
                  disabled={mutation.isPending}
                  onClick={() => setForm((previous) => ({ ...previous, icon: icon.value }))}
                  className={cn(
                    'flex h-10 items-center justify-center rounded-lg border transition-colors',
                    selected
                      ? 'border-primary bg-primary/10 text-primary'
                      : 'border-border bg-card text-text-secondary hover:bg-card-hover',
                  )}
                >
                  <Icon size={18} />
                </button>
              );
            })}
          </div>
        </div>

        <div>
          <p className="mb-2 text-sm font-medium text-text-secondary">Colour</p>
          <div className="flex flex-wrap gap-2">
            {HABIT_COLORS.map((color) => (
              <button
                key={color.value}
                type="button"
                title={color.label}
                aria-label={color.label}
                aria-pressed={form.color === color.value}
                disabled={mutation.isPending}
                onClick={() => setForm((previous) => ({ ...previous, color: color.value }))}
                className={cn(
                  'h-9 w-9 rounded-full border-2 transition-transform',
                  form.color === color.value
                    ? 'scale-110 border-text'
                    : 'border-transparent hover:scale-105',
                )}
                style={{ backgroundColor: color.value }}
              />
            ))}
          </div>
        </div>
      </form>
    </Modal>
  );
}
