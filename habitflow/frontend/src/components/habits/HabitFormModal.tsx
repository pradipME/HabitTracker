import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { Textarea } from '@/components/ui/Textarea';
import {
  HABIT_CATEGORIES,
  HABIT_COLORS,
  HABIT_FREQUENCIES,
  HABIT_ICONS,
  WEEKDAYS,
  categoryOptions,
} from '@/data/habitOptions';
import { categoryService } from '@/services/categoryService';
import { habitService } from '@/services/habitService';
import type {
  HabitFrequency,
  HabitIconName,
  HabitRequest,
  HabitResponse,
  Weekday,
} from '@/types';
import { cn } from '@/utils/cn';
import { invalidateHabitData } from '@/utils/cache';
import { dateKeyInTimeZone } from '@/utils/date';
import { describeApiError } from '@/utils/errors';
import { describeSchedule, validateSchedule } from '@/utils/habitPresentation';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { HABIT_ICON_COMPONENTS } from './habitIcons';

interface HabitFormModalProps {
  open: boolean;
  habit: HabitResponse | null;
  onClose: () => void;
}

interface FormState {
  name: string;
  description: string;
  category: string;
  icon: HabitIconName;
  color: string;
  frequency: HabitFrequency;
  weekdays: Weekday[];
  startDate: string;
  endDate: string;
}

function emptyForm(timeZone: string): FormState {
  return {
    name: '',
    description: '',
    category: 'PERSONAL',
    icon: 'target',
    color: '#6C5CE7',
    frequency: 'DAILY',
    weekdays: [],
    startDate: dateKeyInTimeZone(timeZone),
    endDate: '',
  };
}

function formFromHabit(habit: HabitResponse): FormState {
  return {
    name: habit.name,
    description: habit.description ?? '',
    category: habit.category,
    icon: habit.icon,
    color: habit.color,
    frequency: habit.frequency,
    weekdays: habit.weekdays,
    startDate: habit.startDate,
    endDate: habit.endDate ?? '',
  };
}

export function HabitFormModal({ open, habit, onClose }: HabitFormModalProps) {
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const { showToast } = useToast();
  const [form, setForm] = useState<FormState>(() => emptyForm(timezone));
  const [error, setError] = useState<string | null>(null);

  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: categoryService.listCategories,
    enabled: open,
  });

  useEffect(() => {
    if (!open) return;
    setForm(habit ? formFromHabit(habit) : emptyForm(timezone));
    setError(null);
  }, [open, habit, timezone]);

  const mutation = useMutation({
    mutationFn: (payload: HabitRequest) =>
      habit
        ? habitService.updateHabit(habit.id, payload)
        : habitService.createHabit(payload),
    onSuccess: () => {
      invalidateHabitData(queryClient);
      showToast(habit ? 'Habit updated.' : 'Habit created.', 'success');
      onClose();
    },
    onError: (cause: unknown) => {
      const described = describeApiError(cause, 'Unable to save this habit.');
      setError(described.message);
      showToast(described.message, 'error');
    },
  });

  const categorySelectOptions = categoryOptions(categoriesQuery.data ?? HABIT_CATEGORIES.map(
    (category) => ({
      id: category.value,
      name: category.label,
      icon: 'target' as HabitIconName,
      color: '#6C5CE7',
      custom: false,
      createdAt: null,
      updatedAt: null,
    }),
  ));
  if (form.category && !categorySelectOptions.some((option) => option.value === form.category)) {
    categorySelectOptions.unshift({
      value: form.category,
      label: habit?.categoryName ?? form.category,
    });
  }

  const toggleWeekday = (day: Weekday): void => {
    setForm((previous) => ({
      ...previous,
      weekdays: previous.weekdays.includes(day)
        ? previous.weekdays.filter((value) => value !== day)
        : [...previous.weekdays, day],
    }));
  };

  const submit = (event: FormEvent<HTMLFormElement>): void => {
    event.preventDefault();
    setError(null);

    if (!form.name.trim()) {
      setError('Habit name is required.');
      return;
    }
    if (!form.category) {
      setError('Choose a category.');
      return;
    }
    const scheduleError = validateSchedule({
      frequency: form.frequency,
      weekdays: form.weekdays,
      startDate: form.startDate,
      endDate: form.endDate,
    });
    if (scheduleError) {
      setError(scheduleError);
      return;
    }

    const payload: HabitRequest = {
      name: form.name.trim(),
      description: form.description.trim() || null,
      category: form.category,
      icon: form.icon,
      color: form.color,
      frequency: form.frequency,
      weekdays: form.frequency === 'DAILY' ? [] : form.weekdays,
      startDate: form.startDate,
      endDate: form.endDate || null,
    };
    mutation.mutate(payload);
  };

  const preview = describeSchedule(
    form.frequency,
    form.frequency === 'DAILY' ? [] : form.weekdays,
    form.endDate || null,
  );

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={habit ? 'Edit habit' : 'Create a new habit'}
      description="Define the routine, schedule and appearance of your habit."
      maxWidth="max-w-3xl"
      footer={
        <>
          <Button variant="ghost" disabled={mutation.isPending} onClick={onClose}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="habit-form"
            loading={mutation.isPending}
            disabled={mutation.isPending}
          >
            {habit ? 'Save changes' : 'Create habit'}
          </Button>
        </>
      }
    >
      <form id="habit-form" className="space-y-5" onSubmit={submit}>
        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Habit name"
            placeholder="e.g., Morning walk"
            value={form.name}
            disabled={mutation.isPending}
            onChange={(event) => setForm((previous) => ({ ...previous, name: event.target.value }))}
          />
          <Select
            label="Category"
            value={form.category}
            disabled={mutation.isPending}
            onChange={(event) =>
              setForm((previous) => ({
                ...previous,
                category: event.target.value,
              }))
            }
          >
            {categorySelectOptions.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
        </div>

        <Textarea
          label="Description (optional)"
          placeholder="What does success look like?"
          value={form.description}
          disabled={mutation.isPending}
          onChange={(event) =>
            setForm((previous) => ({ ...previous, description: event.target.value }))
          }
        />

        <div className="grid gap-4 sm:grid-cols-2">
          <Select
            label="Frequency"
            value={form.frequency}
            disabled={mutation.isPending}
            onChange={(event) =>
              setForm((previous) => ({
                ...previous,
                frequency: event.target.value as HabitFrequency,
              }))
            }
          >
            {HABIT_FREQUENCIES.map((frequency) => (
              <option key={frequency.value} value={frequency.value}>
                {frequency.label}
              </option>
            ))}
          </Select>
          <Input
            label="Start date"
            type="date"
            value={form.startDate}
            disabled={mutation.isPending}
            onChange={(event) =>
              setForm((previous) => ({ ...previous, startDate: event.target.value }))
            }
          />
        </div>

        <Input
          label="End date (optional)"
          type="date"
          min={form.startDate}
          value={form.endDate}
          disabled={mutation.isPending}
          onChange={(event) =>
            setForm((previous) => ({ ...previous, endDate: event.target.value }))
          }
        />

        {form.frequency === 'DAILY' ? (
          <p className="text-xs text-muted">
            Daily habits run every day. Weekday selection is only used for weekly and custom habits.
          </p>
        ) : (
          <div>
            <p className="mb-2 text-sm font-medium text-text-secondary">Selected weekdays</p>
            <div className="flex flex-wrap gap-2">
              {WEEKDAYS.map((day) => {
                const selected = form.weekdays.includes(day.value);
                return (
                  <button
                    key={day.value}
                    type="button"
                    aria-pressed={selected}
                    disabled={mutation.isPending}
                    onClick={() => toggleWeekday(day.value)}
                    className={cn(
                      'rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors',
                      selected
                        ? 'border-primary bg-primary text-primary-foreground'
                        : 'border-border bg-card text-text-secondary hover:bg-card-hover',
                    )}
                  >
                    {day.short}
                  </button>
                );
              })}
            </div>
          </div>
        )}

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

        <div className="rounded-xl border border-border bg-surface p-3">
          <p className="text-xs font-medium uppercase tracking-wide text-muted">Schedule preview</p>
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <Badge variant="primary">{preview}</Badge>
            <Badge variant="muted">
              Starts {form.startDate ? form.startDate : '—'}
            </Badge>
            {categoriesQuery.data?.find((category) => category.id === form.category)?.custom && (
              <Badge variant="neutral">Custom category</Badge>
            )}
          </div>
        </div>

        {error && (
          <p role="alert" className="text-sm font-medium text-destructive">
            {error}
          </p>
        )}
      </form>
    </Modal>
  );
}
