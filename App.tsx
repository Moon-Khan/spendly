import React, { useCallback, useEffect, useState } from 'react';
import { Pressable, StatusBar, Text, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import DebugScreen from './src/DebugScreen';
import ExpensesScreen from './src/ExpensesScreen';
import MonthScreen from './src/MonthScreen';
import ReviewScreen from './src/ReviewScreen';
import SettingsScreen from './src/SettingsScreen';
import { Category, Month, Spendly, s, useOnResume } from './src/shared';

const TABS = ['Month', 'Expenses', 'Review', 'Settings', 'Debug'] as const;
type Tab = (typeof TABS)[number];

export default function Root() {
  const [tab, setTab] = useState<Tab>('Month');
  const now = new Date();
  const [ym, setYm] = useState({ y: now.getFullYear(), m: now.getMonth() + 1 });
  const [month, setMonth] = useState<Month | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);

  const load = useCallback(() => {
    Spendly.getMonth(ym.y, ym.m).then((j: string) => setMonth(JSON.parse(j)));
  }, [ym]);
  useOnResume(load);
  useEffect(() => {
    Spendly.getCategories().then((j: string) => setCategories(JSON.parse(j)));
  }, []);

  const shift = (d: number) => {
    const t = new Date(ym.y, ym.m - 1 + d, 1);
    setYm({ y: t.getFullYear(), m: t.getMonth() + 1 });
  };
  const monthName = new Date(ym.y, ym.m - 1, 1).toLocaleString('en-US', {
    month: 'long',
    year: 'numeric',
  });

  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" />
      <SafeAreaView style={s.root}>
        <View style={s.tabs}>
          {TABS.map(t => (
            <Pressable
              key={t}
              onPress={() => setTab(t)}
              style={[s.tab, tab === t && s.tabOn]}
            >
              <Text style={s.tabText} numberOfLines={1}>
                {t}
              </Text>
            </Pressable>
          ))}
        </View>
        {(tab === 'Month' || tab === 'Expenses') && (
          <View style={s.monthBar}>
            <Pressable
              onPress={() => shift(-1)}
              hitSlop={12}
              accessibilityLabel="Previous month"
            >
              <Text style={s.arrow}>‹</Text>
            </Pressable>
            <Text style={s.bold}>{monthName}</Text>
            <Pressable
              onPress={() => shift(1)}
              hitSlop={12}
              accessibilityLabel="Next month"
            >
              <Text style={s.arrow}>›</Text>
            </Pressable>
          </View>
        )}
        {tab === 'Month' && <MonthScreen month={month} />}
        {tab === 'Expenses' && (
          <ExpensesScreen
            expenses={month?.expenses ?? []}
            categories={categories}
            onChanged={load}
          />
        )}
        {tab === 'Review' && <ReviewScreen onChanged={load} />}
        {tab === 'Settings' && <SettingsScreen />}
        {tab === 'Debug' && <DebugScreen />}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}
