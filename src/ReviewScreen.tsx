import React, { useCallback, useState } from 'react';
import { Button, FlatList, Text, TextInput, View } from 'react-native';
import { Spendly, s, useOnResume } from './shared';

type ReviewAlert = {
  id: number;
  app: string;
  text: string;
  receivedAt: number;
};

/** "2,500" or "2500.50" -> paisa; null if it is not a positive amount. */
const toPaisa = (t: string) => {
  const n = Number(t.replace(/,/g, '').trim());
  return Number.isFinite(n) && n > 0 ? Math.round(n * 100) : null;
};

function AddForm({ a, onDone }: { a: ReviewAlert; onDone: () => void }) {
  const [amount, setAmount] = useState('');
  const [payee, setPayee] = useState('');
  const [error, setError] = useState('');
  const add = () => {
    const paisa = toPaisa(amount);
    if (paisa === null || !payee.trim())
      return setError('Enter the amount and who was paid, as the alert shows.');
    Spendly.addFromAlert(a.id, paisa, payee)
      .then(onDone)
      .catch((e: Error) => setError(e.message));
  };
  return (
    <View style={s.editor}>
      <TextInput
        style={s.input}
        placeholder="Amount, e.g. 2,500"
        keyboardType="decimal-pad"
        value={amount}
        onChangeText={setAmount}
      />
      <TextInput
        style={s.input}
        placeholder="Paid to"
        value={payee}
        onChangeText={setPayee}
      />
      {!!error && <Text style={s.bad}>{error}</Text>}
      <Button title="Save expense" onPress={add} />
    </View>
  );
}

export default function ReviewScreen({ onChanged }: { onChanged: () => void }) {
  const [alerts, setAlerts] = useState<ReviewAlert[]>([]);
  const [open, setOpen] = useState<number | null>(null);
  const load = useCallback(() => {
    Spendly.getReview().then((j: string) => setAlerts(JSON.parse(j)));
  }, []);
  useOnResume(load);
  const done = () => {
    setOpen(null);
    load();
    onChanged();
  };

  return (
    <FlatList
      data={alerts}
      keyExtractor={a => String(a.id)}
      contentContainerStyle={s.pad}
      keyboardShouldPersistTaps="handled"
      ListHeaderComponent={
        <Text style={s.note}>
          Money alerts Spendly could not read. Add the real payments; dismiss
          the rest.
        </Text>
      }
      ListEmptyComponent={<Text style={s.ok}>Nothing to review.</Text>}
      renderItem={({ item: a }) => (
        <View style={s.card}>
          <Text style={s.small}>
            {new Date(a.receivedAt).toLocaleString()} · {a.app}
          </Text>
          <Text selectable style={s.dark}>
            {a.text}
          </Text>
          {open === a.id ? (
            <AddForm a={a} onDone={done} />
          ) : (
            <View style={[s.buttons, s.gapTop]}>
              <Button title="Add as expense" onPress={() => setOpen(a.id)} />
              <Button
                title="Not a payment"
                color="#888"
                onPress={() => Spendly.dismissAlert(a.id).then(done)}
              />
            </View>
          )}
        </View>
      )}
    />
  );
}
