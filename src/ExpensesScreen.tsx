import React, { useState } from 'react';
import {
  Button,
  FlatList,
  Pressable,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Category, Expense, Spendly, rupees, s } from './shared';

const STATUS_NOTE: Partial<Record<Expense['status'], string>> = {
  own_transfer: 'Own transfer — not spending',
  duplicate: 'Duplicate — not spending',
  needs_review: 'Needs review',
};

function Editor({
  e,
  categories,
  onSaved,
}: {
  e: Expense;
  categories: Category[];
  onSaved: () => void;
}) {
  const [reason, setReason] = useState(e.reason ?? '');
  const [cat, setCat] = useState<number | null>(e.categoryId);
  const [error, setError] = useState('');

  const save = () => {
    // A newly tapped category is the user's choice and teaches the matcher.
    // Otherwise a changed reason is re-matched (-1); an unchanged one keeps its category.
    const reasonChanged = reason.trim() !== (e.reason ?? '');
    const picked = cat !== e.categoryId ? cat! : reasonChanged ? -1 : cat ?? -1;
    Spendly.labelExpense(e.id, reason, picked)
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
      <Text style={s.small}>
        Category (leave as is to pick from the reason)
      </Text>
      <View style={s.chips}>
        {categories.map(c => (
          <Pressable
            key={c.id}
            onPress={() => setCat(c.id)}
            style={[s.chip, cat === c.id && s.chipOn]}
          >
            <Text style={cat === c.id ? s.chipTextOn : s.dark}>{c.name}</Text>
          </Pressable>
        ))}
      </View>
      {!!error && <Text style={s.bad}>{error}</Text>}
      <Button title="Save" onPress={save} />
    </View>
  );
}

export default function ExpensesScreen({
  expenses,
  categories,
  onChanged,
}: {
  expenses: Expense[];
  categories: Category[];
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
                ? `${e.reason ? `“${e.reason}” → ` : ''}${
                    e.category ?? 'No category'
                  }`
                : 'No reason — tap to add'}
            </Text>
            {STATUS_NOTE[e.status] && (
              <Text style={s.small}>{STATUS_NOTE[e.status]}</Text>
            )}
          </Pressable>
          {open === e.id && (
            <Editor
              e={e}
              categories={categories}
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
