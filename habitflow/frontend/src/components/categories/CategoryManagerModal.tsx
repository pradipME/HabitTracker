import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Plus, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { HABIT_ICON_COMPONENTS } from '@/components/habits/habitIcons';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/context/ToastContext';
import { ApiRequestError } from '@/services/api';
import { categoryService } from '@/services/categoryService';
import type { CategoryResponse } from '@/types';
import { invalidateHabitData } from '@/utils/cache';
import { describeApiError } from '@/utils/errors';
import { CategoryFormModal } from './CategoryFormModal';

interface CategoryManagerModalProps {
  open: boolean;
  onClose: () => void;
}

export function CategoryManagerModal({ open, onClose }: CategoryManagerModalProps) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<CategoryResponse | null>(null);
  const [deleting, setDeleting] = useState<CategoryResponse | null>(null);
  const [reassigning, setReassigning] = useState<CategoryResponse | null>(null);
  const [reassignTo, setReassignTo] = useState('HEALTH');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: categoryService.listCategories,
    enabled: open,
  });

  const categories = categoriesQuery.data ?? [];
  const builtIns = categories.filter((category) => !category.custom);
  const customs = categories.filter((category) => category.custom);
  const reassignmentOptions = categories.filter((category) => category.id !== reassigning?.id);

  const refresh = (): void => {
    invalidateHabitData(queryClient);
  };

  const openCreate = (): void => {
    setEditing(null);
    setFormOpen(true);
  };

  const openEdit = (category: CategoryResponse): void => {
    setEditing(category);
    setFormOpen(true);
  };

  const requestDelete = (category: CategoryResponse): void => {
    setError(null);
    setDeleting(category);
  };

  const performDelete = async (replacement?: string): Promise<void> => {
    const target = reassigning ?? deleting;
    if (!target) return;
    setBusy(true);
    setError(null);
    try {
      await categoryService.deleteCategory(target.id, replacement);
      refresh();
      showToast('Category deleted.', 'success');
      setDeleting(null);
      setReassigning(null);
    } catch (cause) {
      if (!replacement && cause instanceof ApiRequestError && cause.status === 409) {
        setReassigning(target);
        setDeleting(null);
        setReassignTo(categories.find((category) => category.id === 'HEALTH')?.id ?? 'OTHER');
      } else {
        setError(describeApiError(cause, 'Unable to delete this category.').message);
      }
    } finally {
      setBusy(false);
    }
  };

  const handleParentClose = (): void => {
    if (formOpen || deleting || reassigning) return;
    onClose();
  };

  return (
    <>
      <Modal
        open={open}
        onClose={handleParentClose}
        title="Manage categories"
        description="Built-in categories stay available. Add your own for anything else."
        maxWidth="max-w-2xl"
        footer={
          <Button variant="secondary" onClick={handleParentClose}>
            Done
          </Button>
        }
      >
        <div className="mb-4 flex justify-end">
          <Button icon={Plus} onClick={openCreate}>
            New category
          </Button>
        </div>

        {error && (
          <p role="alert" className="mb-4 text-sm font-medium text-destructive">
            {error}
          </p>
        )}

        {categoriesQuery.isLoading ? (
          <div className="space-y-2">
            {Array.from({ length: 5 }, (_, index) => (
              <Skeleton key={index} className="h-14 w-full rounded-xl" />
            ))}
          </div>
        ) : categoriesQuery.isError ? (
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p role="alert" className="text-sm font-medium text-destructive">
              {describeApiError(categoriesQuery.error, 'Unable to load categories.').message}
            </p>
            <Button variant="secondary" onClick={() => void categoriesQuery.refetch()}>
              Retry
            </Button>
          </div>
        ) : (
          <div className="space-y-5">
            <section>
              <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-muted">
                Built-in categories
              </p>
              <ul className="space-y-2">
                {builtIns.map((category) => {
                  const Icon = HABIT_ICON_COMPONENTS[category.icon];
                  return (
                    <li
                      key={category.id}
                      className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3"
                    >
                      <div
                        className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border"
                        style={{
                          backgroundColor: `${category.color}22`,
                          borderColor: `${category.color}55`,
                          color: category.color,
                        }}
                      >
                        <Icon size={17} />
                      </div>
                      <span className="flex-1 font-medium text-text">{category.name}</span>
                      <Badge variant="muted">Default</Badge>
                    </li>
                  );
                })}
              </ul>
            </section>

            <section>
              <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-muted">
                Your categories
              </p>
              {customs.length === 0 ? (
                <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-text-secondary">
                  No custom categories yet. Create one to group habits your own way.
                </p>
              ) : (
                <ul className="space-y-2">
                  {customs.map((category) => {
                    const Icon = HABIT_ICON_COMPONENTS[category.icon];
                    return (
                      <li
                        key={category.id}
                        className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3"
                      >
                        <div
                          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border"
                          style={{
                            backgroundColor: `${category.color}22`,
                            borderColor: `${category.color}55`,
                            color: category.color,
                          }}
                        >
                          <Icon size={17} />
                        </div>
                        <span className="min-w-0 flex-1 truncate font-medium text-text">
                          {category.name}
                        </span>
                        <Button
                          variant="ghost"
                          size="sm"
                          aria-label={`Edit ${category.name}`}
                          icon={Pencil}
                          disabled={busy}
                          onClick={() => openEdit(category)}
                        >
                          Edit
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          aria-label={`Delete ${category.name}`}
                          icon={Trash2}
                          disabled={busy}
                          onClick={() => requestDelete(category)}
                        >
                          Delete
                        </Button>
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>
          </div>
        )}
      </Modal>

      <CategoryFormModal
        open={formOpen}
        category={editing}
        onClose={() => {
          setFormOpen(false);
          setEditing(null);
        }}
      />

      <Modal
        open={Boolean(deleting)}
        onClose={() => setDeleting(null)}
        title="Delete category"
        description={`Delete “${deleting?.name ?? ''}”?`}
        footer={
          <>
            <Button variant="ghost" disabled={busy} onClick={() => setDeleting(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              loading={busy}
              disabled={busy}
              onClick={() => void performDelete()}
            >
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-text-secondary">
          The custom category will be removed. Built-in categories are never deleted.
        </p>
      </Modal>

      <Modal
        open={Boolean(reassigning)}
        onClose={() => setReassigning(null)}
        title="Reassign dependent habits"
        description={`“${reassigning?.name ?? ''}” is used by one or more habits.`}
        footer={
          <>
            <Button variant="ghost" disabled={busy} onClick={() => setReassigning(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              loading={busy}
              disabled={busy || !reassignTo}
              onClick={() => void performDelete(reassignTo)}
            >
              Reassign and delete
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          <p className="text-sm text-text-secondary">
            Choose a replacement category for those habits before deleting this one.
          </p>
          <Select
            label="Reassign habits to"
            value={reassignTo}
            onChange={(event) => setReassignTo(event.target.value)}
          >
            {reassignmentOptions.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </Select>
        </div>
      </Modal>
    </>
  );
}
