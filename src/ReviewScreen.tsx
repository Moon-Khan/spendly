import React, { useCallback, useEffect, useState } from 'react';
import { FlatList, View } from 'react-native';
import { CircleCheck, Pencil, Plus } from 'lucide-react-native';
import { Spendly, rupees, useOnResume } from './shared';
import { Button, Card, Empty, Field, Header, Sheet, T, styles } from './ui/kit';
import { radius, space, useTheme } from './ui/theme';

type ReviewAlert = {
  id: number;
  app: string;
  text: string;
  receivedAt: number;
  /** Set when a parser can now read the alert exactly. */
  amountPaisa?: number;
  payee?: string;
};

/** "2,500" or "2500.50" -> paisa; null if it is not a positive amount. */
const toPaisa = (t: string) => {
  const n = Number(t.replace(/,/g, '').trim());
  return Number.isFinite(n) && n > 0 ? Math.round(n * 100) : null;
};

/**
 * Best guess at the amount and who was paid, for the user to confirm.
 * These alerts are ones no parser could read, so the guess is always shown before saving.
 */
export const guess = (text: string) => {
  const t = text.replace(/\s+/g, ' ');
  const amount = /(?:PKR|Rs\.?)\s*([\d,]+(?:\.\d{1,2})?)/i.exec(t)?.[1] ?? '';
  const payee =
    /\b(?:sent to|paid to|transferred to|to|at)\s+(.+?)(?=\s+(?:from|on|via|through|using|for)\b|[.,;]|$)/i
      .exec(t)?.[1]
      ?.trim() ?? '';
  return { amount, payee };
};

function AddSheet({
  a,
  onClose,
  onDone,
}: {
  a: ReviewAlert | null;
  onClose: () => void;
  onDone: () => void;
}) {
  const { c } = useTheme();
  const [amount, setAmount] = useState('');
  const [payee, setPayee] = useState('');
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    const g =
      a?.amountPaisa && a.payee
        ? { amount: String(a.amountPaisa / 100), payee: a.payee }
        : guess(a?.text ?? '');
    setAmount(g.amount);
    setPayee(g.payee);
    // Fields only when something could not be read, or the user asks.
    setEditing(toPaisa(g.amount) === null || !g.payee);
    setError('');
  }, [a]);
  if (!a) return null;
  const paisa = toPaisa(amount);
  const add = () => {
    if (paisa === null || !payee.trim()) {
      setEditing(true);
      return setError('Enter the amount and who was paid, as the alert shows.');
    }
    Spendly.addFromAlert(a.id, paisa, payee.trim())
      .then(onDone)
      .catch((e: Error) => setError(e.message));
  };
  return (
    <Sheet visible onClose={onClose} title="Add as expense">
      <View
        style={{
          backgroundColor: c.surface2,
          borderRadius: radius.md,
          padding: space.md,
          marginBottom: space.lg,
        }}
      >
        <T v="caption" muted selectable>
          {a.text}
        </T>
      </View>
      {editing ? (
        <>
          <Field
            label="Amount (Rs.)"
            placeholder="2,500"
            keyboardType="decimal-pad"
            value={amount}
            onChangeText={setAmount}
            autoFocus={!amount}
          />
          <Field
            label="Paid to"
            placeholder="Ali Traders"
            value={payee}
            onChangeText={setPayee}
          />
        </>
      ) : (
        <View style={[styles.row, { marginBottom: space.lg, gap: space.md }]}>
          <View style={{ flex: 1 }}>
            <T v="title">{rupees(paisa ?? 0)}</T>
            <T muted numberOfLines={2}>
              to {payee}
            </T>
          </View>
          <Button
            small
            kind="ghost"
            icon={Pencil}
            title="Edit"
            onPress={() => setEditing(true)}
          />
        </View>
      )}
      {!!error && (
        <T color={c.danger} style={{ marginBottom: space.md }}>
          {error}
        </T>
      )}
      <Button title="Save expense" icon={Plus} onPress={add} />
    </Sheet>
  );
}

export default function ReviewScreen({ onChanged }: { onChanged: () => void }) {
  const { c } = useTheme();
  const [alerts, setAlerts] = useState<ReviewAlert[]>([]);
  const [adding, setAdding] = useState<ReviewAlert | null>(null);
  const load = useCallback(() => {
    Spendly.getReview().then((j: string) => setAlerts(JSON.parse(j)));
  }, []);
  useOnResume(load);
  const done = () => {
    setAdding(null);
    load();
    onChanged();
  };

  return (
    <View style={{ flex: 1 }}>
      <Header title="Review" subtitle="Money alerts Spendly couldn't read" />
      <FlatList
        data={alerts}
        keyExtractor={a => String(a.id)}
        contentContainerStyle={{
          padding: space.lg,
          paddingTop: space.sm,
          gap: space.md,
        }}
        ListEmptyComponent={
          <Empty
            icon={CircleCheck}
            title="All clear"
            text="Nothing to review. Unreadable money alerts will wait here."
          />
        }
        renderItem={({ item: a }) => (
          <Card>
            <View style={[styles.row, { marginBottom: space.sm }]}>
              <T v="label" style={{ flex: 1 }}>
                {a.app}
              </T>
              <T v="caption" muted>
                {new Date(a.receivedAt).toLocaleString('en-US', {
                  day: 'numeric',
                  month: 'short',
                  hour: 'numeric',
                  minute: '2-digit',
                })}
              </T>
            </View>
            <View
              style={{
                backgroundColor: c.surface2,
                borderRadius: radius.md,
                padding: space.md,
              }}
            >
              <T v="caption" selectable>
                {a.text}
              </T>
            </View>
            <View style={[styles.row, { gap: space.sm, marginTop: space.md }]}>
              <Button
                small
                title="Add as expense"
                icon={Plus}
                onPress={() => setAdding(a)}
                style={{ flex: 1 }}
              />
              <Button
                small
                kind="secondary"
                title="Not a payment"
                onPress={() => Spendly.dismissAlert(a.id).then(done)}
                style={{ flex: 1 }}
              />
            </View>
          </Card>
        )}
      />
      <AddSheet a={adding} onClose={() => setAdding(null)} onDone={done} />
    </View>
  );
}
