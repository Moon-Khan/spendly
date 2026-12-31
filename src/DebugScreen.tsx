import React, { useCallback, useState } from 'react';
import { FlatList, View } from 'react-native';
import { ScrollText, Trash2 } from 'lucide-react-native';
import { Alert, RESULT_LABEL, Spendly, rupees, useOnResume } from './shared';
import { Button, Card, Empty, Header, T, styles } from './ui/kit';
import { radius, space, useTheme } from './ui/theme';

/** Every alert received from the chosen apps, and what Spendly did with it. */
export default function DebugScreen({ onBack }: { onBack: () => void }) {
  const { c } = useTheme();
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const load = useCallback(() => {
    Spendly.getDebugAlerts().then((j: string) => setAlerts(JSON.parse(j)));
  }, []);
  useOnResume(load);

  const tone = (r: Alert['result']) =>
    r === 'needs_review'
      ? c.warn
      : r === 'saved' || r === 'same_reference'
      ? c.accent
      : c.muted;

  return (
    <View style={{ flex: 1 }}>
      <Header
        title="Alert log"
        subtitle="Last 30 days"
        onBack={onBack}
        right={
          <Button
            small
            kind="secondary"
            icon={Trash2}
            title="Clear"
            onPress={() => Spendly.clearDebugAlerts().then(load)}
          />
        }
      />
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
            icon={ScrollText}
            title="No alerts yet"
            text="Alerts from your chosen apps will be listed here."
          />
        }
        renderItem={({ item }) => (
          <Card>
            <View style={[styles.row, { marginBottom: space.sm }]}>
              <T v="caption" muted style={{ flex: 1 }} numberOfLines={1}>
                {item.packageName}
              </T>
              <T v="caption" muted>
                {new Date(item.receivedAt).toLocaleString('en-US', {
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
                {item.text}
              </T>
            </View>
            <T
              v="label"
              color={tone(item.result)}
              style={{ marginTop: space.sm }}
            >
              {RESULT_LABEL[item.result]}
              {item.amountPaisa != null &&
                ` · ${rupees(item.amountPaisa)} to ${item.payee}`}
            </T>
            {item.amountPaisa != null && (
              <T v="caption" muted>
                {item.reason
                  ? `‎“${item.reason}”‎ → ${item.category}`
                  : 'No reason yet'}
              </T>
            )}
          </Card>
        )}
      />
    </View>
  );
}
