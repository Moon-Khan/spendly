import { useEffect } from 'react';
import { AppState, NativeModules, StyleSheet } from 'react-native';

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
    | 'duplicate';
};
export type Month = {
  totalPaisa: number;
  count: number;
  unlabelled: number;
  byCategory: Line[];
  byPayee: Line[];
  byBank: Line[];
  expenses: Expense[];
};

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

export const s = StyleSheet.create({
  root: { flex: 1, backgroundColor: '#fff' },
  flex: { flex: 1 },
  pad: { padding: 16 },
  tabs: { flexDirection: 'row', borderBottomWidth: 1, borderColor: '#ddd' },
  tab: { flex: 1, paddingVertical: 14, alignItems: 'center' },
  tabOn: { borderBottomWidth: 3, borderColor: '#2a7' },
  tabText: { fontWeight: '600', color: '#222', fontSize: 13 },
  h: {
    fontSize: 17,
    fontWeight: '700',
    marginTop: 20,
    marginBottom: 6,
    color: '#222',
  },
  note: { color: '#555', marginVertical: 6 },
  ok: { color: '#2a7', marginVertical: 6 },
  bad: { color: '#c33', marginVertical: 6 },
  input: {
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 6,
    padding: 10,
    marginVertical: 6,
    color: '#222',
  },
  multi: { minHeight: 80, textAlignVertical: 'top' },
  row: { flexDirection: 'row', alignItems: 'center', paddingVertical: 8 },
  check: { fontSize: 22, marginRight: 10, color: '#222' },
  small: { fontSize: 12, color: '#777' },
  dark: { color: '#222' },
  gap: { height: 16 },
  buttons: { flexDirection: 'row', justifyContent: 'space-between' },
  bold: { fontWeight: '700', color: '#222' },
  total: { fontSize: 34, fontWeight: '700', color: '#222' },
  lineRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 6 },
  monthBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderBottomWidth: 1,
    borderColor: '#eee',
  },
  arrow: { fontSize: 28, color: '#2a7', paddingHorizontal: 8 },
  editor: {
    marginTop: 10,
    borderTopWidth: 1,
    borderColor: '#eee',
    paddingTop: 8,
  },
  chips: { flexDirection: 'row', flexWrap: 'wrap', marginVertical: 8 },
  chip: {
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 16,
    paddingHorizontal: 10,
    paddingVertical: 6,
    margin: 3,
  },
  chipOn: { backgroundColor: '#2a7', borderColor: '#2a7' },
  chipTextOn: { color: '#fff' },
  gapTop: { marginTop: 10 },
  card: {
    borderWidth: 1,
    borderColor: '#e3e3e3',
    borderRadius: 8,
    padding: 10,
    marginBottom: 10,
  },
});
