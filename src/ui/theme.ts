import { useColorScheme } from 'react-native';
import {
  CircleAlert,
  CircleHelp,
  Fuel,
  Handshake,
  HeartPulse,
  House,
  ShoppingBag,
  ShoppingBasket,
  Users,
  UtensilsCrossed,
  Zap,
} from 'lucide-react-native';

const light = {
  bg: '#F3F5F7',
  surface: '#FFFFFF',
  surface2: '#EEF1F4',
  text: '#0F172A',
  muted: '#64748B',
  faint: '#94A3B8',
  border: '#E3E8EE',
  accent: '#059669',
  accentSoft: '#DDF4EA',
  onAccent: '#FFFFFF',
  warn: '#B45309',
  warnSoft: '#FEF1D6',
  danger: '#DC2626',
  dangerSoft: '#FDE8E8',
  scrim: 'rgba(15,23,42,0.45)',
};

const dark: typeof light = {
  bg: '#0B1015',
  surface: '#141B22',
  surface2: '#1C252E',
  text: '#E8EDF2',
  muted: '#94A3B8',
  faint: '#64748B',
  border: '#25303B',
  accent: '#34D399',
  accentSoft: '#11342A',
  onAccent: '#04130D',
  warn: '#FBBF24',
  warnSoft: '#3A2C0B',
  danger: '#F87171',
  dangerSoft: '#3B1818',
  scrim: 'rgba(0,0,0,0.6)',
};

export type Colors = typeof light;

/** Follows the phone's light or dark setting. */
export function useTheme() {
  const isDark = useColorScheme() === 'dark';
  return { c: isDark ? dark : light, isDark };
}

export const space = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24, xxl: 32 };
export const radius = { sm: 10, md: 14, lg: 20, pill: 999 };

/** Icon and colour per category name, as the database names them. */
export const CATEGORY: Record<string, { icon: typeof Fuel; color: string }> = {
  Groceries: { icon: ShoppingBasket, color: '#16A34A' },
  Food: { icon: UtensilsCrossed, color: '#EA580C' },
  'Petrol and Transport': { icon: Fuel, color: '#2563EB' },
  Bills: { icon: Zap, color: '#CA8A04' },
  Rent: { icon: House, color: '#7C3AED' },
  Shopping: { icon: ShoppingBag, color: '#DB2777' },
  Health: { icon: HeartPulse, color: '#DC2626' },
  Family: { icon: Users, color: '#0891B2' },
  Friends: { icon: Handshake, color: '#4F46E5' },
  Other: { icon: CircleHelp, color: '#64748B' },
  'No reason': { icon: CircleAlert, color: '#D97706' },
};

export const categoryMeta = (name: string | null) =>
  CATEGORY[name ?? 'No reason'] ?? CATEGORY.Other;
