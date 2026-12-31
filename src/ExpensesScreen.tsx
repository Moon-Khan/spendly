import React, { useState } from 'react';
import {
  Button,
  FlatList,
  Pressable,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Expense, Spendly, rupees, s } from './shared';

const STATUS_NOTE: Partial<Record<Expense['status'], string>> = {
  own_transfer: 'Own transfer — not spending',
  duplicate: 'Duplicate — not spending',
  needs_review: 'Looks like a second, identical payment. Is it real?',
};

function Editor({ e, onSaved }: { e: Expense; onSaved: () => void }) {
  const [reason, setReason] = useState(e.reason ?? '');
  const [error, setError] = useState('');

  // The category always comes from the reason's keywords; no match is Other.
  const save = () => {
    Spendly.labelExpense(e.id, reason)
      .then(onSaved)
      .catch((err: Error) => setError(err.message));
  };

  return (
    <View style={s.editor}>
      <TextInput
        style={s.input}
        placeholder="Reason, e.g. ghar ka rashan"
        value={reason}
        onChangeText={setReason}
      />
      <Text style={s.small}>The category is picked from the reason.</Text>
      {!!error && <Text style={s.bad}>{error}</Text>}
      <Button title="Save" onPress={save} />
    </View>
  );
}

export default function ExpensesScreen({
  expenses,
  onChanged,
}: {
  expenses: Expense[];
  onChanged: () => void;
}) {
  const [open, setOpen] = useState<number | null>(null);
  return (
    <FlatList
      data={expenses}
      keyExtractor={e => String(e.id)}
      contentContainerStyle={s.pad}
      keyboardShouldPersistTaps="handled"
      ListEmptyComponent={<Text style={s.note}>No payments this month.</Text>}
      renderItem={({ item: e }) => (
        <View style={s.card}>
          <Pressable onPress={() => setOpen(open === e.id ? null : e.id)}>
            <View style={s.lineRow}>
              <Text style={[s.bold, s.flex]}>{e.payee}</Text>
              <Text style={s.bold}>{rupees(e.amountPaisa)}</Text>
            </View>
            <Text style={s.small}>
              {new Date(e.paidAt).toLocaleString()} · {e.bank}
            </Text>
            {e.mySharePaisa !== e.amountPaisa && (
              <Text style={s.small}>Your share {rupees(e.mySharePaisa)}</Text>
            )}
            <Text style={e.reason || e.category ? s.dark : s.bad}>
              {e.reason || e.category
                ? // ‎ keeps the line left-to-right when the reason is in Urdu script
                  `‎${e.reason ? `“${e.reason}”‎ → ` : ''}${
                    e.category ?? 'No category'
                  }`
                : 'No reason — tap to add'}
            </Text>
            {STATUS_NOTE[e.status] && (
              <Text style={s.small}>{STATUS_NOTE[e.status]}</Text>
            )}
          </Pressable>
          {(e.status === 'needs_review' || e.status === 'duplicate') && (
            <View style={[s.buttons, s.gapTop]}>
              <Button
                title={
                  e.status === 'duplicate' ? 'Not a duplicate' : 'It is real'
                }
                onPress={() =>
                  Spendly.resolveExpense(e.id, false).then(onChanged)
                }
              />
              {e.status === 'needs_review' && (
                <Button
                  title="Duplicate"
                  color="#888"
                  onPress={() =>
                    Spendly.resolveExpense(e.id, true).then(onChanged)
                  }
                />
              )}
            </View>
          )}
          {open === e.id && (
            <Editor
              e={e}
              onSaved={() => {
                setOpen(null);
                onChanged();
              }}
            />
          )}
        </View>
      )}
    />
  );
}
