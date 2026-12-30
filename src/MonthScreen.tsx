import React from 'react';
import { ScrollView, Text, View } from 'react-native';
import { Line, Month, rupees, s } from './shared';

function Lines({ title, lines }: { title: string; lines: Line[] }) {
  if (!lines.length) return null;
  return (
    <>
      <Text style={s.h}>{title}</Text>
      {lines.map(l => (
        <View key={l.name} style={s.lineRow}>
          <Text style={[s.dark, s.flex]}>
            {l.name} <Text style={s.small}>({l.count})</Text>
          </Text>
          <Text style={s.dark}>{rupees(l.paisa)}</Text>
        </View>
      ))}
    </>
  );
}

export default function MonthScreen({ month }: { month: Month | null }) {
  if (!month) return null;
  return (
    <ScrollView contentContainerStyle={s.pad}>
      <Text style={s.note}>Your spending</Text>
      <Text style={s.total}>{rupees(month.totalPaisa)}</Text>
      <Text style={s.note}>
        {month.count} payment(s)
        {month.unlabelled > 0 && ` · ${month.unlabelled} without a reason`}
      </Text>
      {month.count === 0 && (
        <Text style={s.note}>No spending recorded this month.</Text>
      )}
      <Lines title="By category" lines={month.byCategory} />
      <Lines title="By payee" lines={month.byPayee} />
      <Lines title="By bank" lines={month.byBank} />
    </ScrollView>
  );
}
