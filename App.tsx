import React, {useCallback, useEffect, useState} from 'react';
import {
  AppState,
  Button,
  FlatList,
  NativeModules,
  PermissionsAndroid,
  Platform,
  Pressable,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import {SafeAreaProvider, SafeAreaView} from 'react-native-safe-area-context';

const {Spendly} = NativeModules;

type App = {packageName: string; label: string};
type OwnAccount = {label: string; digits: string};
type Settings = {
  bankPackages: string[];
  nameSpellings: string[];
  ownAccounts: OwnAccount[];
  speechLanguage?: 'ur-PK' | 'en-US';
  promptDelaySeconds?: number;
};
type Alert = {
  id: number;
  packageName: string;
  text: string;
  receivedAt: number;
  result: 'saved' | 'same_reference' | 'needs_review' | 'ignored';
  amountPaisa: number | null;
  payee: string | null;
  bank: string | null;
  reason: string | null;
  category: string | null;
};

const RESULT_LABEL: Record<Alert['result'], string> = {
  saved: 'Saved as expense',
  same_reference: 'Same payment already saved',
  needs_review: 'Needs review — could not read',
  ignored: 'Ignored — not a payment',
};

const rupees = (paisa: number) =>
  'Rs. ' + (paisa / 100).toLocaleString('en-PK', {minimumFractionDigits: 2, maximumFractionDigits: 2});

const lines = (s: string) => s.split('\n').map(l => l.trim()).filter(Boolean);

// "HBL: 1234" per line -> {label, digits}
const parseAccounts = (s: string): OwnAccount[] =>
  lines(s).map(l => {
    const i = l.lastIndexOf(':');
    return i < 0 ? {label: '', digits: l} : {label: l.slice(0, i).trim(), digits: l.slice(i + 1).trim()};
  });

export default function Root() {
  const [tab, setTab] = useState<'setup' | 'debug'>('setup');
  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" />
      <SafeAreaView style={s.root}>
        <View style={s.tabs}>
          {(['setup', 'debug'] as const).map(t => (
            <Pressable key={t} onPress={() => setTab(t)} style={[s.tab, tab === t && s.tabOn]}>
              <Text style={s.tabText}>{t === 'setup' ? 'Setup' : 'Debug alerts'}</Text>
            </Pressable>
          ))}
        </View>
        {tab === 'setup' ? <Setup /> : <DebugList />}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

function useOnResume(fn: () => void) {
  useEffect(() => {
    fn();
    const sub = AppState.addEventListener('change', st => st === 'active' && fn());
    return () => sub.remove();
  }, [fn]);
}

function Setup() {
  const [listenerOn, setListenerOn] = useState(false);
  const [apps, setApps] = useState<App[]>([]);
  const [chosen, setChosen] = useState<Set<string>>(new Set());
  const [filter, setFilter] = useState('');
  const [names, setNames] = useState('');
  const [accounts, setAccounts] = useState('');
  const [speech, setSpeech] = useState<'ur-PK' | 'en-US'>('ur-PK');
  const [rest, setRest] = useState<Partial<Settings>>({});
  const [saved, setSaved] = useState('');

  const refresh = useCallback(() => {
    Spendly.isListenerEnabled().then(setListenerOn);
  }, []);
  useOnResume(refresh);

  useEffect(() => {
    Spendly.getInstalledApps().then((j: string) => setApps(JSON.parse(j)));
    Spendly.getSettings().then((j: string) => {
      const st: Settings = JSON.parse(j);
      setRest(st);
      setSpeech(st.speechLanguage ?? 'ur-PK');
      setChosen(new Set(st.bankPackages));
      setNames(st.nameSpellings.join('\n'));
      setAccounts(st.ownAccounts.map(a => (a.label ? `${a.label}: ${a.digits}` : a.digits)).join('\n'));
    });
  }, []);

  const toggle = (pkg: string) => {
    const next = new Set(chosen);
    next.has(pkg) ? next.delete(pkg) : next.add(pkg);
    setChosen(next);
  };

  const save = async () => {
    const st: Settings = {
      ...rest,
      speechLanguage: speech,
      bankPackages: [...chosen],
      nameSpellings: lines(names),
      ownAccounts: parseAccounts(accounts),
    };
    await Spendly.saveSettings(JSON.stringify(st));
    if (Number(Platform.Version) >= 33) {
      // Android 13+: the "kis liye?" prompt needs permission to show notifications.
      await PermissionsAndroid.request(PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS);
    }
    setSaved(`Saved. Reading ${chosen.size} app(s).`);
  };

  const f = filter.toLowerCase();
  const shown = apps.filter(a => !f || a.label.toLowerCase().includes(f) || chosen.has(a.packageName));

  return (
    <ScrollView contentContainerStyle={s.pad} keyboardShouldPersistTaps="handled">
      <Text style={s.h}>1. Notification access</Text>
      <Text style={listenerOn ? s.ok : s.bad}>{listenerOn ? 'On — Spendly can read alerts.' : 'Off — Spendly cannot read alerts yet.'}</Text>
      <Button title="Open notification access" onPress={() => Spendly.openListenerSettings()} />
      {Number(Platform.Version) >= 33 && (
        <>
          <Text style={s.note}>
            If Spendly is greyed out: open App info below, tap the ⋮ menu, choose “Allow restricted settings”, then
            try again.
          </Text>
          <Button title="Open app info" onPress={() => Spendly.openAppInfo()} />
        </>
      )}
      <Text style={s.note}>
        On phones that close background apps, also set Battery to “No restrictions” and turn on autostart for Spendly.
      </Text>

      <Text style={s.h}>2. Bank and SMS apps ({chosen.size} chosen)</Text>
      <Text style={s.note}>Tick each bank app and your SMS app. Only these are read.</Text>
      <TextInput style={s.input} placeholder="Search apps" value={filter} onChangeText={setFilter} />
      {shown.map(a => (
        <Pressable key={a.packageName} onPress={() => toggle(a.packageName)} style={s.row}>
          <Text style={s.check}>{chosen.has(a.packageName) ? '☑' : '☐'}</Text>
          <View style={s.flex}>
            <Text>{a.label}</Text>
            <Text style={s.small}>{a.packageName}</Text>
          </View>
        </Pressable>
      ))}

      <Text style={s.h}>3. Your name as banks write it</Text>
      <Text style={s.note}>One spelling per line, e.g. full name and short forms.</Text>
      <TextInput style={[s.input, s.multi]} multiline value={names} onChangeText={setNames} />

      <Text style={s.h}>4. Your own accounts</Text>
      <Text style={s.note}>One per line as “label: last digits”, e.g. “HBL: 4321”.</Text>
      <TextInput style={[s.input, s.multi]} multiline value={accounts} onChangeText={setAccounts} />

      <Text style={s.h}>5. Speaking the reason</Text>
      <Text style={s.note}>
        Urdu returns Urdu script; English suits Roman Urdu and English words. Try both and keep the one that hears you
        better.
      </Text>
      <View style={s.buttons}>
        {(['ur-PK', 'en-US'] as const).map(l => (
          <Pressable key={l} onPress={() => setSpeech(l)} style={s.row}>
            <Text style={s.check}>{speech === l ? '◉' : '○'}</Text>
            <Text style={s.dark}>{l === 'ur-PK' ? 'Urdu' : 'English'}</Text>
          </Pressable>
        ))}
      </View>

      <View style={s.gap} />
      <Button title="Save setup" onPress={save} />
      {!!saved && <Text style={s.ok}>{saved}</Text>}
    </ScrollView>
  );
}

function DebugList() {
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const load = useCallback(() => {
    Spendly.getDebugAlerts().then((j: string) => setAlerts(JSON.parse(j)));
  }, []);
  useOnResume(load);

  return (
    <View style={s.flex}>
      <View style={[s.pad, s.buttons]}>
        <Button title="Refresh" onPress={load} />
        <Button title="Clear" onPress={() => Spendly.clearDebugAlerts().then(load)} />
      </View>
      <FlatList
        data={alerts}
        keyExtractor={a => String(a.id)}
        contentContainerStyle={s.pad}
        ListEmptyComponent={<Text style={s.note}>No alerts yet from the chosen apps.</Text>}
        renderItem={({item}) => (
          <View style={s.card}>
            <Text style={s.small}>
              {new Date(item.receivedAt).toLocaleString()} · {item.packageName}
            </Text>
            <Text selectable style={s.dark}>
              {item.text}
            </Text>
            <Text style={item.result === 'needs_review' ? s.bad : item.result === 'ignored' ? s.small : s.ok}>
              {RESULT_LABEL[item.result]}
              {item.amountPaisa != null && `: ${rupees(item.amountPaisa)} to ${item.payee} (${item.bank})`}
            </Text>
            {item.amountPaisa != null && (
              <Text style={s.dark}>
                {item.reason ? `Reason: “${item.reason}” → ${item.category}` : 'No reason yet'}
              </Text>
            )}
          </View>
        )}
      />
    </View>
  );
}

const s = StyleSheet.create({
  root: {flex: 1, backgroundColor: '#fff'},
  flex: {flex: 1},
  pad: {padding: 16},
  tabs: {flexDirection: 'row', borderBottomWidth: 1, borderColor: '#ddd'},
  tab: {flex: 1, padding: 14, alignItems: 'center'},
  tabOn: {borderBottomWidth: 3, borderColor: '#2a7'},
  tabText: {fontWeight: '600', color: '#222'},
  h: {fontSize: 17, fontWeight: '700', marginTop: 20, marginBottom: 6, color: '#222'},
  note: {color: '#555', marginVertical: 6},
  ok: {color: '#2a7', marginVertical: 6},
  bad: {color: '#c33', marginVertical: 6},
  input: {borderWidth: 1, borderColor: '#ccc', borderRadius: 6, padding: 10, marginVertical: 6, color: '#222'},
  multi: {minHeight: 80, textAlignVertical: 'top'},
  row: {flexDirection: 'row', alignItems: 'center', paddingVertical: 8},
  check: {fontSize: 22, marginRight: 10, color: '#222'},
  small: {fontSize: 12, color: '#777'},
  dark: {color: '#222'},
  gap: {height: 16},
  buttons: {flexDirection: 'row', justifyContent: 'space-between'},
  card: {borderWidth: 1, borderColor: '#e3e3e3', borderRadius: 8, padding: 10, marginBottom: 10},
});
