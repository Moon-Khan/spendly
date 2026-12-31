import React from 'react';
import { ScrollView, View } from 'react-native';
import { Banknote, CircleAlert, Landmark, Sparkles } from 'lucide-react-native';
import { Line, Month, rupees } from './shared';
import {
  Card,
  CategoryIcon,
  Chip,
  Divider,
  Empty,
  Header,
  IconBubble,
  MonthSwitcher,
  Section,
  T,
  styles,
} from './ui/kit';
import { categoryMeta, radius, space, useTheme } from './ui/theme';

/** Share of the total as a whole percent, never "0%" for a real amount. */
const pct = (part: number, total: number) =>
  total ? Math.max(1, Math.round((part / total) * 100)) : 0;

function CategoryBar({ lines, total }: { lines: Line[]; total: number }) {
  const { c } = useTheme();
  return (
    <View
      style={{
        flexDirection: 'row',
        height: 12,
        borderRadius: radius.pill,
        overflow: 'hidden',
        backgroundColor: c.surface2,
        gap: 2,
      }}
    >
      {lines.map(l => (
        <View
          key={l.name}
          style={{
            flex: l.paisa / total,
            backgroundColor: categoryMeta(l.name).color,
          }}
        />
      ))}
    </View>
  );
}

function Initials({ name }: { name: string }) {
  const { c } = useTheme();
  const letters = name
    .split(/\s+/)
    .slice(0, 2)
    .map(w => w[0])
    .join('')
    .toUpperCase();
  return (
    <View
      style={{
        width: 40,
        height: 40,
        borderRadius: 20,
        backgroundColor: c.surface2,
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      <T v="label" muted>
        {letters}
      </T>
    </View>
  );
}

function AmountRow({
  left,
  title,
  subtitle,
  paisa,
}: {
  left: React.ReactNode;
  title: string;
  subtitle: string;
  paisa: number;
}) {
  return (
    <View style={[styles.row, { paddingVertical: space.md, gap: space.md }]}>
      {left}
      <View style={{ flex: 1 }}>
        <T v="strong" numberOfLines={1}>
          {title}
        </T>
        <T v="caption" muted>
          {subtitle}
        </T>
      </View>
      <T v="strong">{rupees(paisa)}</T>
    </View>
  );
}

export default function MonthScreen({
  month,
  monthLabel,
  onShift,
  onShowUnlabelled,
}: {
  month: Month | null;
  monthLabel: string;
  onShift: (d: number) => void;
  onShowUnlabelled: () => void;
}) {
  const { c } = useTheme();
  const total = month?.totalPaisa ?? 0;
  return (
    <ScrollView contentContainerStyle={{ paddingBottom: space.xxl }}>
      <Header
        title="Spendly"
        right={<MonthSwitcher label={monthLabel} onShift={onShift} />}
      />
      <View style={{ paddingHorizontal: space.lg }}>
        <Card
          style={{
            backgroundColor: c.accent,
            borderColor: c.accent,
            paddingVertical: space.xl,
          }}
        >
          <T v="label" color={c.onAccent} style={{ opacity: 0.85 }}>
            You spent
          </T>
          <T v="display" color={c.onAccent} style={{ marginTop: 2 }}>
            {rupees(total)}
          </T>
          <T
            v="caption"
            color={c.onAccent}
            style={{ opacity: 0.85, marginTop: 2 }}
          >
            {month?.count ?? 0} payment{month?.count === 1 ? '' : 's'} in{' '}
            {monthLabel}
          </T>
        </Card>

        {!!month?.unlabelled && (
          <Card
            style={[
              styles.row,
              {
                marginTop: space.md,
                gap: space.md,
                backgroundColor: c.warnSoft,
                borderColor: c.warnSoft,
              },
            ]}
          >
            <CircleAlert size={22} color={c.warn} />
            <T v="strong" color={c.warn} style={{ flex: 1 }}>
              {month.unlabelled} payment{month.unlabelled === 1 ? '' : 's'} need
              {month.unlabelled === 1 ? 's' : ''} a reason
            </T>
            <Chip label="Add" tone="warn" onPress={onShowUnlabelled} />
          </Card>
        )}

        {!!month?.cashPaisa && (
          <Card style={[styles.row, { marginTop: space.md, gap: space.md }]}>
            <IconBubble icon={Banknote} color={c.muted} />
            <View style={{ flex: 1 }}>
              <T v="strong">Cash withdrawn</T>
              <T v="caption" muted>
                From ATMs · not counted as spending
              </T>
            </View>
            <T v="strong">{rupees(month.cashPaisa)}</T>
          </Card>
        )}

        {month && month.count === 0 ? (
          <Empty
            icon={Sparkles}
            title="Nothing spent yet"
            text="Payments from your bank apps will appear here by themselves."
          />
        ) : (
          month && (
            <>
              <Section title="Where it went">
                <Card>
                  <CategoryBar lines={month.byCategory} total={total} />
                  <View style={{ marginTop: space.sm }}>
                    {month.byCategory.map((l, i) => (
                      <View key={l.name}>
                        {i > 0 && <Divider inset={52} />}
                        <AmountRow
                          left={<CategoryIcon name={l.name} />}
                          title={l.name}
                          subtitle={`${pct(l.paisa, total)}% · ${
                            l.count
                          } payment${l.count === 1 ? '' : 's'}`}
                          paisa={l.paisa}
                        />
                      </View>
                    ))}
                  </View>
                </Card>
              </Section>

              <Section title="Top payees">
                <Card style={{ paddingVertical: space.xs }}>
                  {month.byPayee.slice(0, 5).map((l, i) => (
                    <View key={l.name}>
                      {i > 0 && <Divider inset={52} />}
                      <AmountRow
                        left={<Initials name={l.name} />}
                        title={l.name}
                        subtitle={`${l.count} payment${
                          l.count === 1 ? '' : 's'
                        }`}
                        paisa={l.paisa}
                      />
                    </View>
                  ))}
                </Card>
              </Section>

              <Section title="By bank">
                <Card style={{ paddingVertical: space.xs }}>
                  {month.byBank.map((l, i) => (
                    <View key={l.name}>
                      {i > 0 && <Divider inset={52} />}
                      <AmountRow
                        left={<IconBubble icon={Landmark} color={c.muted} />}
                        title={l.name}
                        subtitle={`${pct(l.paisa, total)}% of spending`}
                        paisa={l.paisa}
                      />
                    </View>
                  ))}
                </Card>
              </Section>
            </>
          )
        )}
      </View>
    </ScrollView>
  );
}
