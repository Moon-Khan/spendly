import { useEffect } from 'react';
import { AppState, BackHandler, NativeModules } from 'react-native';

export const { Spendly } = NativeModules;

export type App = { packageName: string; label: string };
export type OwnAccount = { label: string; digits: string };
export type Settings = {
  bankPackages: string[];
  nameSpellings: string[];
  ownAccounts: OwnAccount[];
  speechLanguage?: 'ur-PK' | 'en-US';
  promptDelaySeconds?: number;
};
export type Alert = {
  id: number;
  packageName: string;
  text: string;
  receivedAt: number;
  result:
    | 'saved'
    | 'same_reference'
    | 'needs_review'
    | 'ignored'
    | 'dismissed'
    | 'received';
  amountPaisa: number | null;
  payee: string | null;
  bank: string | null;
  reason: string | null;
  category: string | null;
};

export const RESULT_LABEL: Record<Alert['result'], string> = {
  saved: 'Saved as expense',
  same_reference: 'Same payment already saved',
  needs_review: 'Needs review — could not read',
  ignored: 'Ignored — not a payment',
  dismissed: 'Dismissed in review',
  received: 'Money received — not an expense',
};

/** 250000 -> "Rs. 2,500", 250050 -> "Rs. 2,500.50". */
export const rupees = (paisa: number) =>
  'Rs. ' +
  (paisa / 100).toLocaleString('en-US', {
    minimumFractionDigits: paisa % 100 ? 2 : 0,
    maximumFractionDigits: 2,
  });

export type Line = { name: string; paisa: number; count: number };
export type Expense = {
  id: number;
  amountPaisa: number;
  mySharePaisa: number;
  payee: string;
  bank: string;
  paidAt: number;
  reason: string | null;
  categoryId: number | null;
  category: string | null;
  status:
    | 'needs_reason'
    | 'complete'
    | 'needs_review'
    | 'own_transfer'
    | 'duplicate'
    | 'cash_withdrawal';
};
export type Month = {
  totalPaisa: number;
  count: number;
  unlabelled: number;
  byCategory: Line[];
  byPayee: Line[];
  byBank: Line[];
  /** ATM withdrawals, not spending. */
  cashPaisa: number;
  expenses: Expense[];
};

/**
 * While active, the phone's back button calls fn instead of closing the app.
 * The newest handler runs first, so an inner page wins over the tab.
 */
export function useBack(active: boolean, fn: () => void) {
  useEffect(() => {
    if (!active) return;
    const sub = BackHandler.addEventListener('hardwareBackPress', () => {
      fn();
      return true;
    });
    return () => sub.remove();
  }, [active, fn]);
}

/** Calls fn now and whenever the app comes back to the front. */
export function useOnResume(fn: () => void) {
  useEffect(() => {
    fn();
    const sub = AppState.addEventListener(
      'change',
      st => st === 'active' && fn(),
    );
    return () => sub.remove();
  }, [fn]);
}

export const lines = (s: string) =>
  s
    .split('\n')
    .map(l => l.trim())
    .filter(Boolean);

// "HBL: 1234" per line -> {label, digits}
export const parseAccounts = (s: string): OwnAccount[] =>
  lines(s).map(l => {
    const i = l.lastIndexOf(':');
    return i < 0
      ? { label: '', digits: l }
      : { label: l.slice(0, i).trim(), digits: l.slice(i + 1).trim() };
  });
