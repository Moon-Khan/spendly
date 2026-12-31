import React, { ReactNode } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Modal,
  Pressable,
  StyleProp,
  StyleSheet,
  Text,
  TextInput,
  TextInputProps,
  TextStyle,
  View,
  ViewStyle,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { ChevronLeft, ChevronRight, X } from 'lucide-react-native';
import { categoryMeta, radius, space, useTheme } from './theme';

type Icon = React.ComponentType<{
  size?: number;
  color?: string;
  strokeWidth?: number;
}>;

// ---------- Text ----------

const TYPE = {
  display: { fontSize: 36, fontWeight: '800', letterSpacing: -1 },
  title: { fontSize: 26, fontWeight: '800', letterSpacing: -0.5 },
  h: { fontSize: 17, fontWeight: '700' },
  body: { fontSize: 15, fontWeight: '400' },
  strong: { fontSize: 15, fontWeight: '600' },
  label: { fontSize: 13, fontWeight: '600' },
  caption: { fontSize: 12.5, fontWeight: '400' },
} as const;

export function T({
  v = 'body',
  color,
  muted,
  style,
  children,
  ...rest
}: {
  v?: keyof typeof TYPE;
  color?: string;
  muted?: boolean;
  style?: StyleProp<TextStyle>;
  children: ReactNode;
  numberOfLines?: number;
  selectable?: boolean;
}) {
  const { c } = useTheme();
  return (
    <Text
      style={[TYPE[v], { color: color ?? (muted ? c.muted : c.text) }, style]}
      {...rest}
    >
      {children}
    </Text>
  );
}

// ---------- Layout ----------

export function Card({
  children,
  style,
  pad = true,
}: {
  children: ReactNode;
  style?: StyleProp<ViewStyle>;
  pad?: boolean;
}) {
  const { c } = useTheme();
  return (
    <View
      style={[
        {
          backgroundColor: c.surface,
          borderRadius: radius.lg,
          borderWidth: 1,
          borderColor: c.border,
        },
        pad && { padding: space.lg },
        style,
      ]}
    >
      {children}
    </View>
  );
}

export function Section({
  title,
  action,
  children,
}: {
  title?: string;
  action?: ReactNode;
  children: ReactNode;
}) {
  return (
    <View style={{ marginTop: space.xl }}>
      {(title || action) && (
        <View
          style={[
            styles.row,
            { marginBottom: space.sm, paddingHorizontal: space.xs },
          ]}
        >
          {title && (
            <T
              v="label"
              muted
              style={{
                flex: 1,
                textTransform: 'uppercase',
                letterSpacing: 0.6,
              }}
            >
              {title}
            </T>
          )}
          {action}
        </View>
      )}
      {children}
    </View>
  );
}

/** Screen title row with an optional right-hand element. */
export function Header({
  title,
  subtitle,
  right,
  onBack,
}: {
  title: string;
  subtitle?: string;
  right?: ReactNode;
  onBack?: () => void;
}) {
  const { c } = useTheme();
  return (
    <View
      style={[
        styles.row,
        {
          paddingHorizontal: space.lg,
          paddingTop: space.md,
          paddingBottom: space.sm,
        },
      ]}
    >
      {onBack && (
        <Pressable
          onPress={onBack}
          hitSlop={12}
          accessibilityRole="button"
          accessibilityLabel="Back"
          style={{ marginRight: space.sm }}
        >
          <ChevronLeft size={26} color={c.text} />
        </Pressable>
      )}
      <View style={{ flex: 1 }}>
        <T v={onBack ? 'h' : 'title'}>{title}</T>
        {subtitle && (
          <T v="caption" muted>
            {subtitle}
          </T>
        )}
      </View>
      {right}
    </View>
  );
}

export function Divider({ inset = 0 }: { inset?: number }) {
  const { c } = useTheme();
  return (
    <View
      style={{
        height: StyleSheet.hairlineWidth,
        backgroundColor: c.border,
        marginLeft: inset,
      }}
    />
  );
}

// ---------- Controls ----------

export function Button({
  title,
  onPress,
  kind = 'primary',
  icon: IconC,
  small,
  disabled,
  busy,
  style,
}: {
  title: string;
  onPress: () => void;
  kind?: 'primary' | 'secondary' | 'ghost' | 'warn';
  icon?: Icon;
  small?: boolean;
  disabled?: boolean;
  busy?: boolean;
  style?: StyleProp<ViewStyle>;
}) {
  const { c } = useTheme();
  const bg = {
    primary: c.accent,
    secondary: c.surface2,
    ghost: 'transparent',
    warn: c.warnSoft,
  }[kind];
  const fg = {
    primary: c.onAccent,
    secondary: c.text,
    ghost: c.accent,
    warn: c.warn,
  }[kind];
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled || busy}
      accessibilityRole="button"
      style={({ pressed }) => [
        styles.row,
        {
          justifyContent: 'center',
          backgroundColor: bg,
          borderRadius: radius.md,
          paddingVertical: small ? 9 : 14,
          paddingHorizontal: small ? 14 : 18,
          opacity: disabled ? 0.45 : pressed ? 0.8 : 1,
          gap: space.sm,
        },
        style,
      ]}
    >
      {busy ? (
        <ActivityIndicator color={fg} />
      ) : (
        IconC && <IconC size={small ? 16 : 18} color={fg} strokeWidth={2.2} />
      )}
      <T v={small ? 'label' : 'strong'} color={fg}>
        {title}
      </T>
    </Pressable>
  );
}

export function Chip({
  label,
  active,
  onPress,
  tone,
}: {
  label: string;
  active?: boolean;
  onPress?: () => void;
  tone?: 'warn' | 'accent';
}) {
  const { c } = useTheme();
  const bg = active
    ? c.text
    : tone === 'warn'
    ? c.warnSoft
    : tone === 'accent'
    ? c.accentSoft
    : c.surface2;
  const fg = active
    ? c.bg
    : tone === 'warn'
    ? c.warn
    : tone === 'accent'
    ? c.accent
    : c.muted;
  return (
    <Pressable
      onPress={onPress}
      disabled={!onPress}
      accessibilityRole={onPress ? 'button' : undefined}
      accessibilityState={{ selected: active }}
      style={{
        backgroundColor: bg,
        borderRadius: radius.pill,
        paddingHorizontal: 12,
        paddingVertical: 6,
      }}
    >
      <T v="label" color={fg}>
        {label}
      </T>
    </Pressable>
  );
}

export function Segmented<V extends string | number>({
  options,
  value,
  onChange,
}: {
  options: { value: V; label: string }[];
  value: V;
  onChange: (v: V) => void;
}) {
  const { c } = useTheme();
  return (
    <View
      style={[
        styles.row,
        { backgroundColor: c.surface2, borderRadius: radius.md, padding: 4 },
      ]}
    >
      {options.map(o => {
        const on = o.value === value;
        return (
          <Pressable
            key={String(o.value)}
            onPress={() => onChange(o.value)}
            accessibilityRole="button"
            accessibilityState={{ selected: on }}
            style={{
              flex: 1,
              alignItems: 'center',
              paddingVertical: 9,
              borderRadius: radius.sm,
              backgroundColor: on ? c.surface : 'transparent',
            }}
          >
            <T v="label" color={on ? c.text : c.muted}>
              {o.label}
            </T>
          </Pressable>
        );
      })}
    </View>
  );
}

export function Field(
  props: TextInputProps & { label?: string; hint?: string },
) {
  const { c } = useTheme();
  const { label, hint, style, ...rest } = props;
  return (
    <View style={{ marginBottom: space.md }}>
      {label && (
        <T v="label" muted style={{ marginBottom: 6 }}>
          {label}
        </T>
      )}
      <TextInput
        placeholderTextColor={c.faint}
        style={[
          {
            backgroundColor: c.surface2,
            color: c.text,
            borderRadius: radius.md,
            paddingHorizontal: 14,
            paddingVertical: 12,
            fontSize: 16,
          },
          rest.multiline && { minHeight: 88, textAlignVertical: 'top' },
          style,
        ]}
        {...rest}
      />
      {hint && (
        <T v="caption" muted style={{ marginTop: 6 }}>
          {hint}
        </T>
      )}
    </View>
  );
}

/** A tappable list row: icon, title, subtitle, and something on the right. */
export function ListRow({
  icon: IconC,
  iconColor,
  title,
  subtitle,
  right,
  onPress,
}: {
  icon?: Icon;
  iconColor?: string;
  title: string;
  subtitle?: string;
  right?: ReactNode;
  onPress?: () => void;
}) {
  const { c } = useTheme();
  return (
    <Pressable
      onPress={onPress}
      disabled={!onPress}
      style={({ pressed }) => [
        styles.row,
        { padding: space.lg, gap: space.md, opacity: pressed ? 0.7 : 1 },
      ]}
    >
      {IconC && <IconBubble icon={IconC} color={iconColor ?? c.accent} />}
      <View style={{ flex: 1 }}>
        <T v="strong">{title}</T>
        {subtitle && (
          <T v="caption" muted>
            {subtitle}
          </T>
        )}
      </View>
      {right ?? (onPress && <ChevronRight size={20} color={c.faint} />)}
    </Pressable>
  );
}

// ---------- Pieces ----------

export function IconBubble({
  icon: IconC,
  color,
  size = 40,
}: {
  icon: Icon;
  color: string;
  size?: number;
}) {
  return (
    <View
      style={{
        width: size,
        height: size,
        borderRadius: size / 2,
        backgroundColor: color + '22',
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      <IconC size={size * 0.5} color={color} strokeWidth={2.2} />
    </View>
  );
}

export const CategoryIcon = ({
  name,
  size,
}: {
  name: string | null;
  size?: number;
}) => {
  const m = categoryMeta(name);
  return <IconBubble icon={m.icon} color={m.color} size={size} />;
};

export function MonthSwitcher({
  label,
  onShift,
}: {
  label: string;
  onShift: (d: number) => void;
}) {
  const { c } = useTheme();
  return (
    <View
      style={[
        styles.row,
        {
          backgroundColor: c.surface,
          borderRadius: radius.pill,
          borderWidth: 1,
          borderColor: c.border,
        },
      ]}
    >
      <Pressable
        onPress={() => onShift(-1)}
        hitSlop={8}
        accessibilityLabel="Previous month"
        style={{ padding: 8 }}
      >
        <ChevronLeft size={18} color={c.text} />
      </Pressable>
      <T v="label">{label}</T>
      <Pressable
        onPress={() => onShift(1)}
        hitSlop={8}
        accessibilityLabel="Next month"
        style={{ padding: 8 }}
      >
        <ChevronRight size={18} color={c.text} />
      </Pressable>
    </View>
  );
}

export function Empty({
  icon: IconC,
  title,
  text,
}: {
  icon: Icon;
  title: string;
  text?: string;
}) {
  const { c } = useTheme();
  return (
    <View
      style={{
        alignItems: 'center',
        paddingVertical: 56,
        paddingHorizontal: space.xl,
      }}
    >
      <IconBubble icon={IconC} color={c.accent} size={64} />
      <T v="h" style={{ marginTop: space.lg, textAlign: 'center' }}>
        {title}
      </T>
      {text && (
        <T muted style={{ marginTop: space.xs, textAlign: 'center' }}>
          {text}
        </T>
      )}
    </View>
  );
}

/** A bottom sheet for focused edits. */
export function Sheet({
  visible,
  onClose,
  title,
  children,
}: {
  visible: boolean;
  onClose: () => void;
  title?: string;
  children: ReactNode;
}) {
  const { c } = useTheme();
  const insets = useSafeAreaInsets();
  return (
    <Modal
      visible={visible}
      transparent
      animationType="slide"
      onRequestClose={onClose}
      statusBarTranslucent
    >
      <KeyboardAvoidingView
        behavior="padding"
        style={{ flex: 1, justifyContent: 'flex-end' }}
      >
        <Pressable
          style={[StyleSheet.absoluteFill, { backgroundColor: c.scrim }]}
          onPress={onClose}
          accessibilityLabel="Close"
        />
        <View
          style={{
            backgroundColor: c.surface,
            borderTopLeftRadius: 24,
            borderTopRightRadius: 24,
            padding: space.xl,
            paddingBottom: space.xl + insets.bottom,
          }}
        >
          <View
            style={{
              alignSelf: 'center',
              width: 40,
              height: 4,
              borderRadius: 2,
              backgroundColor: c.border,
              marginBottom: space.lg,
            }}
          />
          {title && (
            <View style={[styles.row, { marginBottom: space.lg }]}>
              <T v="h" style={{ flex: 1 }}>
                {title}
              </T>
              <Pressable
                onPress={onClose}
                hitSlop={12}
                accessibilityLabel="Close"
              >
                <X size={22} color={c.muted} />
              </Pressable>
            </View>
          )}
          {children}
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

export const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center' },
});
