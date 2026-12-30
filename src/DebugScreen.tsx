import React, { useCallback, useState } from 'react';
import { Button, FlatList, Text, View } from 'react-native';
import { Alert, RESULT_LABEL, Spendly, rupees, s, useOnResume } from './shared';

export default function DebugScreen() {
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const load = useCallback(() => {
    Spendly.getDebugAlerts().then((j: string) => setAlerts(JSON.parse(j)));
  }, []);
  useOnResume(load);

  return (
    <View style={s.flex}>
      <View style={[s.pad, s.buttons]}>
        <Button title="Refresh" onPress={load} />
        <Button
          title="Clear"
          onPress={() => Spendly.clearDebugAlerts().then(load)}
        />
      </View>
      <FlatList
        data={alerts}
        keyExtractor={a => String(a.id)}
        contentContainerStyle={s.pad}
        ListEmptyComponent={
          <Text style={s.note}>No alerts yet from the chosen apps.</Text>
        }
        renderItem={({ item }) => (
          <View style={s.card}>
            <Text style={s.small}>
              {new Date(item.receivedAt).toLocaleString()} · {item.packageName}
            </Text>
            <Text selectable style={s.dark}>
              {item.text}
            </Text>
            <Text
              style={
                item.result === 'needs_review'
                  ? s.bad
                  : item.result === 'saved' || item.result === 'same_reference'
                  ? s.ok
                  : s.small
              }
            >
              {RESULT_LABEL[item.result]}
              {item.amountPaisa != null &&
                `: ${rupees(item.amountPaisa)} to ${item.payee} (${item.bank})`}
            </Text>
            {item.amountPaisa != null && (
              <Text style={s.dark}>
                {item.reason
                  ? `Reason: “${item.reason}” → ${item.category}`
                  : 'No reason yet'}
              </Text>
            )}
          </View>
        )}
      />
    </View>
  );
}
