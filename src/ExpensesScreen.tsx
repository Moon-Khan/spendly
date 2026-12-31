import React, { useEffect, useMemo, useState } from 'react';
import { Pressable, SectionList, View } from 'react-native';
import { Banknote, CircleAlert, Copy, ReceiptText } from 'lucide-react-native';
import { Expense, Spendly, rupees } from './shared';
import {
  Button,
  Card,
  CategoryIcon,
  Chip,
  Empty,
  Field,
  Header,
  IconBubble,
  MonthSwitcher,
  Segmented,
  Sheet,
  T,
  styles,
} from './ui/kit';
import { space, useTheme } from './ui/theme';

export type Filter = 'all' | 'unlabelled';

const startOfDay = (t: number) => new Date(t).setHours(0, 0, 0, 0);

function dayLabel(t: number) {
  const d = startOfDay(t);
  const today = startOfDay(Date.now());
  if (d === today) return 'Today';
  if (d === today - 86400000) return 'Yesterday';
  return new Date(t).toLocaleDateString('en-US', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });
}

const time = (t: number) =>
  new Date(t).toLocaleTimeString('en-US', {
    hour: 'numeric',
    minute: '2-digit',
  });

function Row({ e, onPress }: { e: Expense; onPress: () => void }) {
  const { c } = useTheme();
  const cash = e.status === 'cash_withdrawal';
  const notSpending = e.status === 'duplicate' || e.status === 'own_transfer';
  return (
    <Pressable
      onPress={cash ? undefined : onPress}
      disabled={cash}
      accessibilityRole="button"
      style={({ pressed }) => [
        styles.row,
        {
          paddingVertical: space.md,
          paddingHorizontal: space.lg,
          gap: space.md,
          opacity: pressed ? 0.7 : 1,
        },
      ]}
    >
      {e.status === 'duplicate' ? (
        <IconBubble icon={Copy} color={c.faint} />
      ) : cash ? (
        <IconBubble icon={Banknote} color={c.muted} />
      ) : (
        <CategoryIcon name={e.category} />
      )}
      <View style={{ flex: 1 }}>
        <T v="strong" numberOfLines={1}>
          {e.payee}
        </T>
        {cash ? (
          <T v="caption" muted>
            Cash withdrawn · not spending
          </T>
        ) : e.reason ? (
          // ‎ keeps Urdu-script reasons from flipping the line
          <T v="caption" muted numberOfLines={1}>
            {`‎“${e.reason}”‎ · ${e.category}`}
          </T>
        ) : e.category ? (
          <T v="caption" muted>
            {e.category}
          </T>
        ) : (
          <T v="caption" color={c.warn}>
            Add a reason
          </T>
        )}
        {e.status === 'needs_review' && (
          <View style={{ flexDirection: 'row', marginTop: 4 }}>
            <Chip label="Check: identical payment" tone="warn" />
          </View>
        )}
      </View>
      <View style={{ alignItems: 'flex-end' }}>
        <T
          v="strong"
          color={notSpending || cash ? c.muted : c.text}
          style={notSpending && { textDecorationLine: 'line-through' }}
        >
          {rupees(e.mySharePaisa)}
        </T>
        <T v="caption" muted>
          {notSpending ? 'Duplicate' : time(e.paidAt)}
        </T>
      </View>
    </Pressable>
  );
}

function EditSheet({
  e,
  onClose,
  onChanged,
}: {
  e: Expense | null;
  onClose: () => void;
  onChanged: () => void;
}) {
  const { c } = useTheme();
  const [reason, setReason] = useState('');
  const [picked, setPicked] = useState<number | null>(null);
  const [cats, setCats] = useState<{ id: number; name: string }[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    Spendly.getCategories().then((j: string) => setCats(JSON.parse(j)));
  }, []);
  useEffect(() => {
    setReason(e?.reason ?? '');
    setPicked(null);
    setError('');
  }, [e]);
  if (!e) return null;

  // Untouched reason keeps the current category; a new reason picks one from its words unless a chip is tapped.
  const reasonChanged = reason.trim() !== (e.reason ?? '');
  const shownCat = picked ?? (reasonChanged ? null : e.categoryId);
  const save = () => run(Spendly.labelExpense(e.id, reason, shownCat ?? -1));

  const run = (p: Promise<unknown>) => {
    setBusy(true);
    p.then(() => {
      onChanged();
      onClose();
    })
      .catch((err: Error) => setError(err.message))
      .finally(() => setBusy(false));
  };

  return (
    <Sheet visible onClose={onClose}>
      <T v="caption" muted>
        {new Date(e.paidAt).toLocaleString('en-US', {
          dateStyle: 'medium',
          timeStyle: 'short',
        })}{' '}
        · {e.bank}
      </T>
      <T v="title" style={{ marginTop: 4 }}>
        {rupees(e.amountPaisa)}
      </T>
      <T muted numberOfLines={2} style={{ marginBottom: space.lg }}>
        to {e.payee}
      </T>

      {(e.status === 'needs_review' || e.status === 'duplicate') && (
        <Card
          style={{
            backgroundColor: c.warnSoft,
            borderColor: c.warnSoft,
            marginBottom: space.lg,
          }}
        >
          <View style={[styles.row, { gap: space.sm, marginBottom: space.md }]}>
            <CircleAlert size={18} color={c.warn} />
            <T v="strong" color={c.warn} style={{ flex: 1 }}>
              {e.status === 'duplicate'
                ? 'Marked as a duplicate, not counted'
                : 'Another identical payment came from the same app'}
            </T>
          </View>
          <View style={[styles.row, { gap: space.sm }]}>
            <Button
              small
              kind="secondary"
              title={
                e.status === 'duplicate' ? 'Not a duplicate' : 'Both are real'
              }
              onPress={() => run(Spendly.resolveExpense(e.id, false))}
            />
            {e.status === 'needs_review' && (
              <Button
                small
                kind="warn"
                title="It's a duplicate"
                onPress={() => run(Spendly.resolveExpense(e.id, true))}
              />
            )}
          </View>
        </Card>
      )}

      <Field
        label="What was it for?"
        placeholder="e.g. ghar ka rashan"
        value={reason}
        onChangeText={setReason}
        autoFocus={!e.reason && e.status !== 'duplicate'}
        returnKeyType="done"
        onSubmitEditing={save}
      />
      <T v="label" muted style={{ marginBottom: space.sm }}>
        Category
      </T>
      <View
        style={{
          flexDirection: 'row',
          flexWrap: 'wrap',
          gap: space.sm,
          marginBottom: space.sm,
        }}
      >
        {cats.map(k => (
          <Chip
            key={k.id}
            label={k.name}
            active={shownCat === k.id}
            onPress={() => setPicked(k.id)}
          />
        ))}
      </View>
      <T v="caption" muted style={{ marginBottom: space.lg }}>
        {shownCat === null
          ? 'Picked from your words when you save. Tap one to choose it yourself.'
          : 'Tap another to change it.'}
      </T>
      {!!error && (
        <T color={c.danger} style={{ marginBottom: space.md }}>
          {error}
        </T>
      )}
      <Button title="Save" busy={busy} onPress={save} />
    </Sheet>
  );
}

export default function ExpensesScreen({
  expenses,
  monthLabel,
  onShift,
  filter,
  onFilter,
  onChanged,
}: {
  expenses: Expense[];
  monthLabel: string;
  onShift: (d: number) => void;
  filter: Filter;
  onFilter: (f: Filter) => void;
  onChanged: () => void;
}) {
  const [editing, setEditing] = useState<Expense | null>(null);
  const unlabelled = expenses.filter(e => e.status === 'needs_reason').length;
  const sections = useMemo(() => {
    const shown =
      filter === 'all'
        ? expenses
        : expenses.filter(e => e.status === 'needs_reason');
    const out: { title: string; total: number; data: Expense[] }[] = [];
    for (const e of shown) {
      const title = dayLabel(e.paidAt);
      let sec = out[out.length - 1];
      if (!sec || sec.title !== title)
        out.push((sec = { title, total: 0, data: [] }));
      sec.data.push(e);
      if (
        e.status !== 'duplicate' &&
        e.status !== 'own_transfer' &&
        e.status !== 'cash_withdrawal'
      )
        sec.total += e.mySharePaisa;
    }
    return out;
  }, [expenses, filter]);

  return (
    <View style={{ flex: 1 }}>
      <Header
        title="Expenses"
        right={<MonthSwitcher label={monthLabel} onShift={onShift} />}
      />
      <View style={{ paddingHorizontal: space.lg, paddingBottom: space.sm }}>
        <Segmented
          value={filter}
          onChange={onFilter}
          options={[
            { value: 'all', label: `All (${expenses.length})` },
            { value: 'unlabelled', label: `Need a reason (${unlabelled})` },
          ]}
        />
      </View>
      <SectionList
        sections={sections}
        keyExtractor={e => String(e.id)}
        stickySectionHeadersEnabled={false}
        contentContainerStyle={{ paddingBottom: space.xxl }}
        ListEmptyComponent={
          filter === 'unlabelled' ? (
            <Empty
              icon={ReceiptText}
              title="All labelled"
              text="Every payment this month has a reason."
            />
          ) : (
            <Empty
              icon={ReceiptText}
              title="No payments yet"
              text="Payments from your chosen bank apps show up here."
            />
          )
        }
        renderSectionHeader={({ section }) => (
          <View
            style={[
              styles.row,
              {
                paddingHorizontal: space.xl,
                paddingTop: space.lg,
                paddingBottom: space.xs,
              },
            ]}
          >
            <T v="label" muted style={{ flex: 1 }}>
              {section.title}
            </T>
            <T v="label" muted>
              {rupees(section.total)}
            </T>
          </View>
        )}
        renderItem={({ item, index, section }) => (
          <SectionCard
            first={index === 0}
            last={index === section.data.length - 1}
          >
            <Row e={item} onPress={() => setEditing(item)} />
          </SectionCard>
        )}
      />
      <EditSheet
        e={editing}
        onClose={() => setEditing(null)}
        onChanged={onChanged}
      />
    </View>
  );
}

/** Rows of one day share a single rounded card. */
function SectionCard({
  first,
  last,
  children,
}: {
  first: boolean;
  last: boolean;
  children: React.ReactNode;
}) {
  const { c } = useTheme();
  return (
    <View
      style={{
        marginHorizontal: space.lg,
        backgroundColor: c.surface,
        borderColor: c.border,
        borderLeftWidth: 1,
        borderRightWidth: 1,
        borderTopWidth: first ? 1 : 0,
        borderBottomWidth: last ? 1 : 0,
        borderTopLeftRadius: first ? 20 : 0,
        borderTopRightRadius: first ? 20 : 0,
        borderBottomLeftRadius: last ? 20 : 0,
        borderBottomRightRadius: last ? 20 : 0,
      }}
    >
      {!first && (
        <View
          style={{ height: 1, backgroundColor: c.border, marginLeft: 68 }}
        />
      )}
      {children}
    </View>
  );
}
