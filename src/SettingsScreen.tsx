import React, { useCallback, useEffect, useState } from 'react';
import {
  FlatList,
  PermissionsAndroid,
  Platform,
  Pressable,
  ScrollView,
  View,
} from 'react-native';
import { Bell, Check, Info, ScrollText, Smartphone } from 'lucide-react-native';
import DebugScreen from './DebugScreen';
import {
  App,
  Settings,
  Spendly,
  lines,
  parseAccounts,
  useBack,
  useOnResume,
} from './shared';
import {
  Button,
  Card,
  Chip,
  Divider,
  Field,
  Header,
  ListRow,
  Section,
  Segmented,
  T,
  styles,
} from './ui/kit';
import { radius, space, useTheme } from './ui/theme';

const DELAYS = [10, 30, 60, 120];
const delayLabel = (s: number) => (s < 60 ? `${s} sec` : `${s / 60} min`);

function AppPicker({
  apps,
  chosen,
  onToggle,
  onBack,
}: {
  apps: App[];
  chosen: Set<string>;
  onToggle: (pkg: string) => void;
  onBack: () => void;
}) {
  const { c } = useTheme();
  const [q, setQ] = useState('');
  const f = q.trim().toLowerCase();
  // Chosen apps first, then the rest A–Z.
  const shown = apps
    .filter(
      a => !f || a.label.toLowerCase().includes(f) || a.packageName.includes(f),
    )
    .sort(
      (a, b) =>
        Number(chosen.has(b.packageName)) - Number(chosen.has(a.packageName)),
    );
  return (
    <View style={{ flex: 1 }}>
      <Header
        title="Bank & SMS apps"
        subtitle={`${chosen.size} chosen · only these are read`}
        onBack={onBack}
      />
      <View style={{ paddingHorizontal: space.lg }}>
        <Field placeholder="Search apps" value={q} onChangeText={setQ} />
      </View>
      <FlatList
        data={shown}
        keyExtractor={a => a.packageName}
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{
          paddingHorizontal: space.lg,
          paddingBottom: space.xxl,
        }}
        renderItem={({ item: a }) => {
          const on = chosen.has(a.packageName);
          return (
            <Pressable
              onPress={() => onToggle(a.packageName)}
              accessibilityRole="checkbox"
              accessibilityState={{ checked: on }}
              style={[styles.row, { paddingVertical: space.md, gap: space.md }]}
            >
              <View
                style={{
                  width: 24,
                  height: 24,
                  borderRadius: 7,
                  borderWidth: 2,
                  borderColor: on ? c.accent : c.faint,
                  backgroundColor: on ? c.accent : 'transparent',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                {on && <Check size={16} color={c.onAccent} strokeWidth={3} />}
              </View>
              <View style={{ flex: 1 }}>
                <T v="strong">{a.label}</T>
                <T v="caption" muted>
                  {a.packageName}
                </T>
              </View>
            </Pressable>
          );
        }}
      />
    </View>
  );
}

export default function SettingsScreen() {
  const { c } = useTheme();
  const [page, setPage] = useState<'main' | 'apps' | 'log'>('main');
  const [listenerOn, setListenerOn] = useState(false);
  const [apps, setApps] = useState<App[]>([]);
  const [chosen, setChosen] = useState<Set<string>>(new Set());
  const [names, setNames] = useState('');
  const [accounts, setAccounts] = useState('');
  const [speech, setSpeech] = useState<'ur-PK' | 'en-US'>('ur-PK');
  const [delay, setDelay] = useState(30);
  const [rest, setRest] = useState<Partial<Settings>>({});
  const [dirty, setDirty] = useState(false);
  const [saved, setSaved] = useState(false);
  // Nothing can be edited or saved until the stored settings are in, so they are never overwritten with blanks.
  const [loaded, setLoaded] = useState(false);

  const refresh = useCallback(() => {
    Spendly.isListenerEnabled().then(setListenerOn);
  }, []);
  useOnResume(refresh);
  const toMain = useCallback(() => setPage('main'), []);
  useBack(page !== 'main', toMain);
  useEffect(() => {
    if (!saved) return;
    const t = setTimeout(() => setSaved(false), 2500);
    return () => clearTimeout(t);
  }, [saved]);

  useEffect(() => {
    // Settings first: listing every installed app is slow and would hold them up.
    Spendly.getSettings().then((j: string) => {
      const st: Settings = JSON.parse(j);
      setRest(st);
      setSpeech(st.speechLanguage ?? 'ur-PK');
      setDelay(st.promptDelaySeconds ?? 30);
      setChosen(new Set(st.bankPackages));
      setNames(st.nameSpellings.join('\n'));
      setAccounts(
        st.ownAccounts
          .map(a => (a.label ? `${a.label}: ${a.digits}` : a.digits))
          .join('\n'),
      );
      setLoaded(true);
      Spendly.getInstalledApps().then((a: string) => setApps(JSON.parse(a)));
    });
  }, []);

  /** Wraps a setter so any change shows the Save button. */
  const edit =
    <V,>(set: (v: V) => void) =>
    (v: V) => {
      set(v);
      setDirty(true);
      setSaved(false);
    };

  const toggle = (pkg: string) => {
    const next = new Set(chosen);
    next.has(pkg) ? next.delete(pkg) : next.add(pkg);
    edit(setChosen)(next);
  };

  const save = async () => {
    const st: Settings = {
      ...rest,
      speechLanguage: speech,
      promptDelaySeconds: delay,
      bankPackages: [...chosen],
      nameSpellings: lines(names),
      ownAccounts: parseAccounts(accounts),
    };
    await Spendly.saveSettings(JSON.stringify(st));
    if (Number(Platform.Version) >= 33) {
      // Android 13+: the "kis liye?" prompt needs permission to show notifications.
      await PermissionsAndroid.request(
        PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS,
      );
    }
    setDirty(false);
    setSaved(true);
  };

  if (!loaded) return <Header title="Settings" />;
  if (page === 'apps')
    return (
      <AppPicker
        apps={apps}
        chosen={chosen}
        onToggle={toggle}
        onBack={() => setPage('main')}
      />
    );
  if (page === 'log') return <DebugScreen onBack={() => setPage('main')} />;

  const delayOptions = (
    DELAYS.includes(delay) ? DELAYS : [...DELAYS, delay].sort((a, b) => a - b)
  ).map(s => ({ value: s, label: delayLabel(s) }));

  return (
    <View style={{ flex: 1 }}>
      <ScrollView
        contentContainerStyle={{ paddingBottom: 120 }}
        keyboardShouldPersistTaps="handled"
      >
        <Header title="Settings" />
        <View style={{ paddingHorizontal: space.lg }}>
          <Section title="Reading alerts">
            <Card pad={false}>
              <ListRow
                icon={Bell}
                iconColor={listenerOn ? c.accent : c.warn}
                title="Notification access"
                subtitle={
                  listenerOn
                    ? 'Spendly can read bank alerts'
                    : 'Needed to read bank alerts'
                }
                right={
                  <Chip
                    label={listenerOn ? 'On' : 'Turn on'}
                    tone={listenerOn ? 'accent' : 'warn'}
                    onPress={() => Spendly.openListenerSettings()}
                  />
                }
                onPress={() => Spendly.openListenerSettings()}
              />
              <Divider inset={68} />
              <ListRow
                icon={Smartphone}
                title="Bank & SMS apps"
                subtitle={
                  chosen.size ? `${chosen.size} chosen` : 'None chosen yet'
                }
                onPress={() => setPage('apps')}
              />
            </Card>
            <View
              style={[
                styles.row,
                {
                  gap: space.sm,
                  marginTop: space.md,
                  paddingHorizontal: space.xs,
                  alignItems: 'flex-start',
                },
              ]}
            >
              <Info size={16} color={c.muted} style={{ marginTop: 2 }} />
              <T v="caption" muted style={{ flex: 1 }}>
                If your phone closes background apps, set Spendly’s battery use
                to “No restrictions” and turn on autostart.
                {Number(Platform.Version) >= 33 &&
                  ' If notification access is greyed out: App info → ⋮ → “Allow restricted settings”.'}
              </T>
            </View>
            {Number(Platform.Version) >= 33 && (
              <Button
                small
                kind="ghost"
                title="Open app info"
                onPress={() => Spendly.openAppInfo()}
                style={{ alignSelf: 'flex-start' }}
              />
            )}
          </Section>

          <Section title="Asking the reason">
            <Card>
              <T v="label" muted style={{ marginBottom: space.sm }}>
                Ask “kis liye?” after
              </T>
              <Segmented
                value={delay}
                onChange={edit(setDelay)}
                options={delayOptions}
              />
              <T
                v="label"
                muted
                style={{ marginTop: space.lg, marginBottom: space.sm }}
              >
                Speech language
              </T>
              <Segmented
                value={speech}
                onChange={edit(setSpeech)}
                options={[
                  { value: 'ur-PK', label: 'Urdu' },
                  { value: 'en-US', label: 'English' },
                ]}
              />
              <T v="caption" muted style={{ marginTop: space.sm }}>
                Urdu writes in Urdu script; English suits Roman Urdu. Keep
                whichever hears you better.
              </T>
            </Card>
          </Section>

          <Section title="About you">
            <Card>
              <Field
                label="Your name, as banks write it"
                hint="One spelling per line."
                multiline
                value={names}
                onChangeText={edit(setNames)}
              />
              <Field
                label="Your own accounts"
                hint="One per line, e.g. “HBL: 4321” (last digits)."
                multiline
                value={accounts}
                onChangeText={edit(setAccounts)}
              />
            </Card>
          </Section>

          <Section title="Advanced">
            <Card pad={false}>
              <ListRow
                icon={ScrollText}
                iconColor={c.muted}
                title="Alert log"
                subtitle="Every alert Spendly received, last 30 days"
                onPress={() => setPage('log')}
              />
            </Card>
          </Section>
        </View>
      </ScrollView>

      {(dirty || saved) && (
        <View
          style={{
            position: 'absolute',
            left: space.lg,
            right: space.lg,
            bottom: space.lg,
          }}
        >
          {dirty ? (
            <Button title="Save changes" onPress={save} />
          ) : (
            <View
              style={[
                styles.row,
                {
                  justifyContent: 'center',
                  gap: space.sm,
                  backgroundColor: c.accentSoft,
                  borderRadius: radius.md,
                  padding: 14,
                },
              ]}
            >
              <Check size={18} color={c.accent} />
              <T v="strong" color={c.accent}>
                Saved · reading {chosen.size} app{chosen.size === 1 ? '' : 's'}
              </T>
            </View>
          )}
        </View>
      )}
    </View>
  );
}
