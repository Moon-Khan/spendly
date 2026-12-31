import React, { useCallback, useState } from 'react';
import { Pressable, StatusBar, View } from 'react-native';
import {
  SafeAreaProvider,
  SafeAreaView,
  useSafeAreaInsets,
} from 'react-native-safe-area-context';
import {
  Inbox,
  LayoutDashboard,
  ReceiptText,
  Settings as SettingsIcon,
} from 'lucide-react-native';
import ExpensesScreen, { Filter } from './src/ExpensesScreen';
import MonthScreen from './src/MonthScreen';
import ReviewScreen from './src/ReviewScreen';
import SettingsScreen from './src/SettingsScreen';
import { Month, Spendly, useBack, useOnResume } from './src/shared';
import { T } from './src/ui/kit';
import { useTheme } from './src/ui/theme';

const TABS = [
  { key: 'home', label: 'Home', icon: LayoutDashboard },
  { key: 'expenses', label: 'Expenses', icon: ReceiptText },
  { key: 'review', label: 'Review', icon: Inbox },
  { key: 'settings', label: 'Settings', icon: SettingsIcon },
] as const;
type Tab = (typeof TABS)[number]['key'];

function TabBar({
  tab,
  onTab,
  badges,
}: {
  tab: Tab;
  onTab: (t: Tab) => void;
  badges: Partial<Record<Tab, number>>;
}) {
  const { c } = useTheme();
  const insets = useSafeAreaInsets();
  return (
    <View
      style={{
        flexDirection: 'row',
        backgroundColor: c.surface,
        borderTopWidth: 1,
        borderTopColor: c.border,
        paddingBottom: insets.bottom,
      }}
    >
      {TABS.map(t => {
        const on = t.key === tab;
        const Icon = t.icon;
        const badge = badges[t.key];
        return (
          <Pressable
            key={t.key}
            onPress={() => onTab(t.key)}
            accessibilityRole="tab"
            accessibilityState={{ selected: on }}
            accessibilityLabel={
              badge ? `${t.label}, ${badge} waiting` : t.label
            }
            style={{
              flex: 1,
              alignItems: 'center',
              paddingTop: 10,
              paddingBottom: 8,
            }}
          >
            <View
              style={{
                paddingHorizontal: 18,
                paddingVertical: 4,
                borderRadius: 16,
                backgroundColor: on ? c.accentSoft : 'transparent',
              }}
            >
              <Icon
                size={22}
                color={on ? c.accent : c.muted}
                strokeWidth={on ? 2.4 : 2}
              />
              {!!badge && (
                <View
                  style={{
                    position: 'absolute',
                    top: 0,
                    right: 10,
                    minWidth: 18,
                    height: 18,
                    borderRadius: 9,
                    backgroundColor: c.warn,
                    alignItems: 'center',
                    justifyContent: 'center',
                    paddingHorizontal: 4,
                  }}
                >
                  <T
                    v="caption"
                    color={c.surface}
                    style={{ fontSize: 11, fontWeight: '700' }}
                  >
                    {badge}
                  </T>
                </View>
              )}
            </View>
            <T
              v="caption"
              color={on ? c.accent : c.muted}
              style={{ marginTop: 2, fontWeight: on ? '700' : '500' }}
            >
              {t.label}
            </T>
          </Pressable>
        );
      })}
    </View>
  );
}

function Main() {
  const { c, isDark } = useTheme();
  const [tab, setTab] = useState<Tab>('home');
  const [filter, setFilter] = useState<Filter>('all');
  const goHome = useCallback(() => setTab('home'), []);
  useBack(tab !== 'home', goHome);
  const now = new Date();
  const [ym, setYm] = useState({ y: now.getFullYear(), m: now.getMonth() + 1 });
  const [month, setMonth] = useState<Month | null>(null);
  const [reviewCount, setReviewCount] = useState(0);

  const load = useCallback(() => {
    Spendly.getMonth(ym.y, ym.m).then((j: string) => setMonth(JSON.parse(j)));
    Spendly.getReview().then((j: string) =>
      setReviewCount(JSON.parse(j).length),
    );
  }, [ym]);
  useOnResume(load);

  const shift = (d: number) => {
    const t = new Date(ym.y, ym.m - 1 + d, 1);
    setYm({ y: t.getFullYear(), m: t.getMonth() + 1 });
  };
  const monthLabel = new Date(ym.y, ym.m - 1, 1).toLocaleString('en-US', {
    month: 'long',
    year: 'numeric',
  });

  return (
    <SafeAreaView
      edges={['top', 'left', 'right']}
      style={{ flex: 1, backgroundColor: c.bg }}
    >
      <StatusBar barStyle={isDark ? 'light-content' : 'dark-content'} />
      <View style={{ flex: 1 }}>
        {tab === 'home' && (
          <MonthScreen
            month={month}
            monthLabel={monthLabel}
            onShift={shift}
            onShowUnlabelled={() => {
              setFilter('unlabelled');
              setTab('expenses');
            }}
          />
        )}
        {tab === 'expenses' && (
          <ExpensesScreen
            expenses={month?.expenses ?? []}
            monthLabel={monthLabel}
            onShift={shift}
            filter={filter}
            onFilter={setFilter}
            onChanged={load}
          />
        )}
        {tab === 'review' && <ReviewScreen onChanged={load} />}
        {tab === 'settings' && <SettingsScreen />}
      </View>
      <TabBar
        tab={tab}
        onTab={setTab}
        badges={{ review: reviewCount, expenses: month?.unlabelled }}
      />
    </SafeAreaView>
  );
}

export default function Root() {
  return (
    <SafeAreaProvider>
      <Main />
    </SafeAreaProvider>
  );
}
