import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { Loader2 } from 'lucide-react';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'amber';
export type ButtonSize = 'sm' | 'md' | 'lg';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  isLoading?: boolean;
  children: ReactNode;
}

const variantClasses: Record<ButtonVariant, string> = {
  primary:
    'bg-lime text-void hover:bg-lime-hover border border-lime font-semibold',
  secondary:
    'bg-elevated text-ink-primary hover:bg-[#20272f] border border-line-strong font-medium',
  ghost:
    'bg-transparent text-ink-secondary hover:text-ink-primary hover:bg-elevated border border-transparent font-medium',
  danger:
    'bg-wicket/15 text-red-300 hover:bg-wicket/25 border border-wicket/40 font-medium',
  amber:
    'bg-amber text-void hover:bg-amber-400 border border-amber font-semibold',
};

const sizeClasses: Record<ButtonSize, string> = {
  sm: 'h-8 px-3 text-xs rounded-[5px] gap-1.5',
  md: 'h-10 px-4 text-sm rounded-[6px] gap-2',
  lg: 'h-11 px-5 text-sm rounded-[6px] gap-2',
};

export function Button({
  variant = 'primary',
  size = 'md',
  isLoading = false,
  disabled,
  className = '',
  children,
  ...props
}: ButtonProps) {
  return (
    <button
      disabled={disabled || isLoading}
      className={`inline-flex cursor-pointer items-center justify-center whitespace-nowrap transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${variantClasses[variant]} ${sizeClasses[size]} ${className}`}
      {...props}
    >
      {isLoading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
      {children}
    </button>
  );
}
