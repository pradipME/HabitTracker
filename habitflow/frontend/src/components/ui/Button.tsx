import { Loader2 } from 'lucide-react';
import type { AnchorHTMLAttributes, ButtonHTMLAttributes, ComponentType } from 'react';
import { Link } from 'react-router-dom';
import { cn } from '@/utils/cn';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
export type ButtonSize = 'sm' | 'md' | 'lg';

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  /** Internal destination (or legacy href) — rendered as a router Link. */
  href?: string;
  to?: string;
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  icon?: ComponentType<any>;
  iconClassName?: string;
}

const VARIANT_STYLES: Record<ButtonVariant, string> = {
  primary: 'bg-primary text-primary-foreground hover:bg-primary-hover active:bg-primary-hover',
  secondary: 'bg-card-hover text-text border border-border hover:bg-surface',
  ghost: 'text-text-secondary hover:text-text hover:bg-card-hover active:bg-card-hover',
  danger: 'bg-destructive text-white hover:bg-destructive active:bg-destructive',
};

const SIZE_STYLES: Record<ButtonSize, string> = {
  sm: 'px-3 py-1.5 text-sm rounded-md',
  md: 'px-4 py-2.5 text-sm rounded-lg',
  lg: 'px-5 py-3 text-base rounded-lg',
};

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  icon: Icon,
  iconClassName,
  children,
  className,
  disabled,
  type = 'button',
  href,
  to,
  ...rest
}: ButtonProps) {
  const classes = cn(
    'inline-flex items-center justify-center gap-2 font-medium transition-colors',
    VARIANT_STYLES[variant],
    SIZE_STYLES[size],
    className,
  );

  const content = (
    <>
      {loading ? (
        <Loader2 size={16} className="flex-shrink-0 animate-spin" />
      ) : (
        Icon && <Icon size={16} className={cn('flex-shrink-0', iconClassName)} />
      )}
      {children && <span className="truncate">{children}</span>}
    </>
  );

  const destination = to ?? href;
  const isExternal = destination
    ? /^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(destination)
    : false;
  // Button and anchor event handlers use different element types; the shared props are identical at runtime.
  const linkRest = rest as unknown as AnchorHTMLAttributes<HTMLAnchorElement>;

  if (destination && !isExternal) {
    return (
      <Link {...linkRest} to={destination} className={classes} aria-busy={loading}>
        {content}
      </Link>
    );
  }

  if (destination) {
    return (
      <a {...linkRest} href={destination} className={classes} aria-busy={loading}>
        {content}
      </a>
    );
  }

  return (
    <button type={type} className={classes} disabled={loading || disabled} {...rest}>
      {content}
    </button>
  );
}
