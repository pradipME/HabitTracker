import {
  BookOpen,
  Brain,
  Coffee,
  Droplets,
  Dumbbell,
  Heart,
  Moon,
  Sparkles,
  Sun,
  Target,
  UserRound,
  Zap,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import type { HabitIconName } from '@/types';

export const HABIT_ICON_COMPONENTS: Record<HabitIconName, LucideIcon> = {
  heart: Heart,
  dumbbell: Dumbbell,
  book: BookOpen,
  zap: Zap,
  brain: Brain,
  user: UserRound,
  sparkles: Sparkles,
  target: Target,
  sun: Sun,
  moon: Moon,
  droplet: Droplets,
  coffee: Coffee,
};
