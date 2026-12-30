import React, { useCallback, useEffect, useState } from 'react';
import {
  Button,
  PermissionsAndroid,
  Platform,
  Pressable,
  ScrollView,
  Text,
  TextInput,
  View,
} from 'react-native';
import {
  App,
  Settings,
  Spendly,
  lines,
  parseAccounts,
  s,
  useOnResume,
} from './shared';

export default function SettingsScreen() {
  const [listenerOn, setListenerOn] = useState(false);
  const [apps, setApps] = useState<App[]>([]);
  const [chosen, setChosen] = useState<Set<string>>(new Set());
  const [filter, setFilter] = useState('');
  const [names, setNames] = useState('');
  const [accounts, setAccounts] = useState('');
  const [speech, setSpeech] = useState<'ur-PK' | 'en-US'>('ur-PK');
  const [delay, setDelay] = useState('30');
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
      setDelay(String(st.promptDelaySeconds ?? 30));
      setChosen(new Set(st.bankPackages));
      setNames(st.nameSpellings.join('\n'));
      setAccounts(
        st.ownAccounts
          .map(a => (a.label ? `${a.label}: ${a.digits}` : a.digits))
          .join('\n'),
      );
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
      // Blank or nonsense falls back to the default 30 seconds; capped at 10 minutes.
      promptDelaySeconds: Math.min(600, Math.max(0, parseInt(delay, 10) || 30)),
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
    setSaved(`Saved. Reading ${chosen.size} app(s).`);
  };

  const f = filter.toLowerCase();
  const shown = apps.filter(
    a => !f || a.label.toLowerCase().includes(f) || chosen.has(a.packageName),
  );

  return (
    <ScrollView
      contentContainerStyle={s.pad}
      keyboardShouldPersistTaps="handled"
    >
      <Text style={s.h}>1. Notification access</Text>
      <Text style={listenerOn ? s.ok : s.bad}>
        {listenerOn
          ? 'On — Spendly can read alerts.'
          : 'Off — Spendly cannot read alerts yet.'}
      </Text>
      <Button
        title="Open notification access"
        onPress={() => Spendly.openListenerSettings()}
      />
      {Number(Platform.Version) >= 33 && (
        <>
          <Text style={s.note}>
            If Spendly is greyed out: open App info below, tap the ⋮ menu,
            choose “Allow restricted settings”, then try again.
          </Text>
          <Button title="Open app info" onPress={() => Spendly.openAppInfo()} />
        </>
      )}
      <Text style={s.note}>
        On phones that close background apps, also set Battery to “No
        restrictions” and turn on autostart for Spendly.
      </Text>

      <Text style={s.h}>2. Bank and SMS apps ({chosen.size} chosen)</Text>
      <Text style={s.note}>
        Tick each bank app and your SMS app. Only these are read.
      </Text>
      <TextInput
        style={s.input}
        placeholder="Search apps"
        value={filter}
        onChangeText={setFilter}
      />
      {shown.map(a => (
        <Pressable
          key={a.packageName}
          onPress={() => toggle(a.packageName)}
          style={s.row}
        >
          <Text style={s.check}>{chosen.has(a.packageName) ? '☑' : '☐'}</Text>
          <View style={s.flex}>
            <Text>{a.label}</Text>
            <Text style={s.small}>{a.packageName}</Text>
          </View>
        </Pressable>
      ))}

      <Text style={s.h}>3. Your name as banks write it</Text>
      <Text style={s.note}>
        One spelling per line, e.g. full name and short forms.
      </Text>
      <TextInput
        style={[s.input, s.multi]}
        multiline
        value={names}
        onChangeText={setNames}
      />

      <Text style={s.h}>4. Your own accounts</Text>
      <Text style={s.note}>
        One per line as “label: last digits”, e.g. “HBL: 4321”.
      </Text>
      <TextInput
        style={[s.input, s.multi]}
        multiline
        value={accounts}
        onChangeText={setAccounts}
      />

      <Text style={s.h}>5. Speaking the reason</Text>
      <Text style={s.note}>
        Urdu returns Urdu script; English suits Roman Urdu and English words.
        Try both and keep the one that hears you better.
      </Text>
      <View style={s.buttons}>
        {(['ur-PK', 'en-US'] as const).map(l => (
          <Pressable key={l} onPress={() => setSpeech(l)} style={s.row}>
            <Text style={s.check}>{speech === l ? '◉' : '○'}</Text>
            <Text style={s.dark}>{l === 'ur-PK' ? 'Urdu' : 'English'}</Text>
          </Pressable>
        ))}
      </View>

      <Text style={s.h}>6. When to ask “kis liye?”</Text>
      <Text style={s.note}>
        Seconds after a payment, so you can finish in the bank app first.
      </Text>
      <TextInput
        style={s.input}
        keyboardType="number-pad"
        value={delay}
        onChangeText={setDelay}
      />

      <View style={s.gap} />
      <Button title="Save settings" onPress={save} />
      {!!saved && <Text style={s.ok}>{saved}</Text>}
    </ScrollView>
  );
}
