export type ThemeMode = 'light' | 'dark';

export type SurfaceIntensity =
  | 'pure'
  | 'soft_tint'
  | 'balanced'
  | 'strong'
  | 'deep';

interface SurfaceSet {
  surface: string;
  background: string;
  addressBar: string;
}

interface PaletteTones {
  primary: string;
  base: SurfaceSet;
  soft: SurfaceSet;
  pureAddressBar: string;
  pureCard: string;
}

export interface ClintAccentPalette {
  key: string;
  label: string;
  light: PaletteTones;
  dark: PaletteTones;
}

export const ACCENT_PALETTES: ClintAccentPalette[] = [
  {
    key: 'default',
    label: 'Default',
    light: {
      primary: '#171A21',
      base: { surface: '#FBFCFD', background: '#F3F5F8', addressBar: '#E8ECF1' },
      soft: { surface: '#F7F9FB', background: '#F0F2F6', addressBar: '#E4E8EE' },
      pureAddressBar: '#E0E5EC',
      pureCard: '#FBFCFD',
    },
    dark: {
      primary: '#3ED6C4',
      base: { surface: '#171A21', background: '#101216', addressBar: '#20242D' },
      soft: { surface: '#14171D', background: '#0E1014', addressBar: '#1C2028' },
      pureAddressBar: '#1C2028',
      pureCard: '#14171D',
    },
  },
  {
    key: 'purple',
    label: 'Purple',
    light: {
      primary: '#7053B5',
      base: { surface: '#EBE3FA', background: '#F3EEFF', addressBar: '#E2D7F5' },
      soft: { surface: '#F2EEF9', background: '#F8F6FD', addressBar: '#EAE4F4' },
      pureAddressBar: '#E2DAF0',
      pureCard: '#F0ECF6',
    },
    dark: {
      primary: '#9B7EDB',
      base: { surface: '#241E3E', background: '#1A1530', addressBar: '#302952' },
      soft: { surface: '#1B1827', background: '#121018', addressBar: '#201C30' },
      pureAddressBar: '#201C30',
      pureCard: '#100818',
    },
  },
  {
    key: 'deep_purple',
    label: 'Deep Purple',
    light: {
      primary: '#5B3DB0',
      base: { surface: '#E2D9F5', background: '#EFEAFA', addressBar: '#D3C5EF' },
      soft: { surface: '#EFE9F9', background: '#F6F3FC', addressBar: '#E4DBF3' },
      pureAddressBar: '#DFD1F0',
      pureCard: '#F1ECF9',
    },
    dark: {
      primary: '#8A6FD9',
      base: { surface: '#1C1530', background: '#130E22', addressBar: '#261C42' },
      soft: { surface: '#161222', background: '#0E0B16', addressBar: '#1B1730' },
      pureAddressBar: '#1B1730',
      pureCard: '#0B0714',
    },
  },
  {
    key: 'royal_purple',
    label: 'Royal Purple',
    light: {
      primary: '#6B1FC7',
      base: { surface: '#E9DBF9', background: '#F3EBFC', addressBar: '#DCC7F5' },
      soft: { surface: '#F2E9FA', background: '#F8F3FD', addressBar: '#E9DBF6' },
      pureAddressBar: '#E5D1F7',
      pureCard: '#F5EDFB',
    },
    dark: {
      primary: '#A374E8',
      base: { surface: '#241640', background: '#190F2A', addressBar: '#302054' },
      soft: { surface: '#1B1330', background: '#120B1C', addressBar: '#21193C' },
      pureAddressBar: '#21193C',
      pureCard: '#0F0819',
    },
  },
  {
    key: 'amethyst',
    label: 'Amethyst',
    light: {
      primary: '#8735C4',
      base: { surface: '#F0E1F7', background: '#F8F0FC', addressBar: '#E4CCF0' },
      soft: { surface: '#F4EAF8', background: '#FAF4FC', addressBar: '#ECD9F4' },
      pureAddressBar: '#E6CDF2',
      pureCard: '#F5E9FA',
    },
    dark: {
      primary: '#A85FE0',
      base: { surface: '#281832', background: '#1C1226', addressBar: '#35213F' },
      soft: { surface: '#1F1726', background: '#150F1B', addressBar: '#26192E' },
      pureAddressBar: '#26192E',
      pureCard: '#150D1C',
    },
  },
  {
    key: 'teal',
    label: 'Teal',
    light: {
      primary: '#1E8C86',
      base: { surface: '#DFF5F2', background: '#EAFBF9', addressBar: '#D0EDE9' },
      soft: { surface: '#EFF8F7', background: '#F5FBFA', addressBar: '#E4F1EF' },
      pureAddressBar: '#D8EFEC',
      pureCard: '#ECF7F5',
    },
    dark: {
      primary: '#5EC6C0',
      base: { surface: '#16302E', background: '#0F1F1E', addressBar: '#1D3E3B' },
      soft: { surface: '#141F1E', background: '#0D1615', addressBar: '#192726' },
      pureAddressBar: '#192726',
      pureCard: '#081615',
    },
  },
  {
    key: 'azure',
    label: 'Azure',
    light: {
      primary: '#1D6FBE',
      base: { surface: '#DAEAF9', background: '#EAF3FC', addressBar: '#C6DEF5' },
      soft: { surface: '#EAF2FB', background: '#F3F8FD', addressBar: '#DDEAF8' },
      pureAddressBar: '#CDE3F7',
      pureCard: '#E4F0FB',
    },
    dark: {
      primary: '#5AA8F0',
      base: { surface: '#12212F', background: '#0B1520', addressBar: '#1A2D3E' },
      soft: { surface: '#101B24', background: '#0A1218', addressBar: '#16232E' },
      pureAddressBar: '#16232E',
      pureCard: '#081119',
    },
  },
  {
    key: 'indigo',
    label: 'Indigo',
    light: {
      primary: '#5361B5',
      base: { surface: '#E3E6FA', background: '#EEF0FF', addressBar: '#D7DCF5' },
      soft: { surface: '#EEEFF9', background: '#F6F6FD', addressBar: '#E4E5F4' },
      pureAddressBar: '#DADCF0',
      pureCard: '#ECEDF6',
    },
    dark: {
      primary: '#7E8FDB',
      base: { surface: '#1E223E', background: '#151830', addressBar: '#292E52' },
      soft: { surface: '#181A27', background: '#101018', addressBar: '#1D2030' },
      pureAddressBar: '#1D2030',
      pureCard: '#0A0B18',
    },
  },
  {
    key: 'cyan',
    label: 'Cyan',
    light: {
      primary: '#1D82AC',
      base: { surface: '#DBF2FA', background: '#E8F9FF', addressBar: '#CCE9F5' },
      soft: { surface: '#EBF6F9', background: '#F3FBFD', addressBar: '#DEEEF3' },
      pureAddressBar: '#D4ECF5',
      pureCard: '#E9F6FA',
    },
    dark: {
      primary: '#6FCFEF',
      base: { surface: '#162E36', background: '#0E1E24', addressBar: '#1D3C46' },
      soft: { surface: '#131F22', background: '#0C1618', addressBar: '#182629' },
      pureAddressBar: '#182629',
      pureCard: '#071417',
    },
  },
  {
    key: 'pink',
    label: 'Pink',
    light: {
      primary: '#B5527F',
      base: { surface: '#FAE3ED', background: '#FFF0F6', addressBar: '#F5D7E5' },
      soft: { surface: '#FAEEF3', background: '#FDF6F9', addressBar: '#F4E4EC' },
      pureAddressBar: '#F0DBE6',
      pureCard: '#F9ECF2',
    },
    dark: {
      primary: '#E091B0',
      base: { surface: '#3A1E2B', background: '#2A151E', addressBar: '#4A2738' },
      soft: { surface: '#25181F', background: '#191014', addressBar: '#2E1E27' },
      pureAddressBar: '#2E1E27',
      pureCard: '#190B12',
    },
  },
  {
    key: 'amber',
    label: 'Amber',
    light: {
      primary: '#B5821E',
      base: { surface: '#FAEDD3', background: '#FFF6E6', addressBar: '#F5E3BE' },
      soft: { surface: '#F9F2E4', background: '#FDFAF3', addressBar: '#F4E9D5' },
      pureAddressBar: '#F0E3C6',
      pureCard: '#F8F1E1',
    },
    dark: {
      primary: '#E0AC5E',
      base: { surface: '#362A16', background: '#261C0F', addressBar: '#46371D' },
      soft: { surface: '#231D14', background: '#161210', addressBar: '#2B2419' },
      pureAddressBar: '#2B2419',
      pureCard: '#191309',
    },
  },
  {
    key: 'mint',
    label: 'Mint',
    light: {
      primary: '#1E9C5E',
      base: { surface: '#DBFAE9', background: '#E8FFF3', addressBar: '#CCF2DB' },
      soft: { surface: '#EBF9F1', background: '#F3FDF7', addressBar: '#DEF2E5' },
      pureAddressBar: '#D4EFDF',
      pureCard: '#E9F9EF',
    },
    dark: {
      primary: '#6FDBA8',
      base: { surface: '#173627', background: '#0F241A', addressBar: '#1E4634' },
      soft: { surface: '#131F19', background: '#0C1712', addressBar: '#18261F' },
      pureAddressBar: '#18261F',
      pureCard: '#071710',
    },
  },
  {
    key: 'crimson',
    label: 'Crimson',
    light: {
      primary: '#B01E30',
      base: { surface: '#FADBDD', background: '#FFEBEC', addressBar: '#F5CCCE' },
      soft: { surface: '#F9EBEC', background: '#FDF3F4', addressBar: '#F4DEE0' },
      pureAddressBar: '#F0D4D6',
      pureCard: '#F8E9EA',
    },
    dark: {
      primary: '#DB6F7E',
      base: { surface: '#361717', background: '#24100F', addressBar: '#461D1D' },
      soft: { surface: '#231313', background: '#170D0C', addressBar: '#2B1818' },
      pureAddressBar: '#2B1818',
      pureCard: '#190B0A',
    },
  },
  {
    key: 'slate',
    label: 'Slate',
    light: {
      primary: '#5C6875',
      base: { surface: '#E7E9EC', background: '#F2F3F5', addressBar: '#DCDFE3' },
      soft: { surface: '#F1F2F4', background: '#F8F8F9', addressBar: '#E7E9EB' },
      pureAddressBar: '#DEE1E4',
      pureCard: '#EEEFF1',
    },
    dark: {
      primary: '#9AA5B1',
      base: { surface: '#212428', background: '#16181B', addressBar: '#2A2E33' },
      soft: { surface: '#1A1C1F', background: '#121315', addressBar: '#202225' },
      pureAddressBar: '#202225',
      pureCard: '#0E0F11',
    },
  },
  {
    key: 'coral',
    label: 'Coral',
    light: {
      primary: '#B5501E',
      base: { surface: '#FAE4D9', background: '#FFF1EA', addressBar: '#F5D6C6' },
      soft: { surface: '#F9EFE8', background: '#FDF7F4', addressBar: '#F4E3D8' },
      pureAddressBar: '#F0DCC9',
      pureCard: '#F8EEE6',
    },
    dark: {
      primary: '#E08A6F',
      base: { surface: '#362017', background: '#261510', addressBar: '#46291D' },
      soft: { surface: '#231A15', background: '#161110', addressBar: '#2B2018' },
      pureAddressBar: '#2B2018',
      pureCard: '#190E09',
    },
  },
  {
    key: 'midnight',
    label: 'Midnight',
    light: {
      primary: '#3F5590',
      base: { surface: '#E1E6F2', background: '#EEF1F8', addressBar: '#D3DAEC' },
      soft: { surface: '#ECEFF6', background: '#F5F7FB', addressBar: '#E0E4EF' },
      pureAddressBar: '#D8DDEB',
      pureCard: '#ECEFF6',
    },
    dark: {
      primary: '#6E8AC0',
      base: { surface: '#121A26', background: '#0B0E16', addressBar: '#182233' },
      soft: { surface: '#0F141C', background: '#090B10', addressBar: '#141A24' },
      pureAddressBar: '#141A24',
      pureCard: '#05070C',
    },
  },
  {
    key: 'forest',
    label: 'Forest',
    light: {
      primary: '#3D6E4A',
      base: { surface: '#DCEBE0', background: '#EAF3EC', addressBar: '#CCE0D2' },
      soft: { surface: '#EAF3EC', background: '#F3F8F4', addressBar: '#DDECDF' },
      pureAddressBar: '#D4E7D9',
      pureCard: '#E8F2EA',
    },
    dark: {
      primary: '#6FA37E',
      base: { surface: '#1B2A1F', background: '#121B15', addressBar: '#233829' },
      soft: { surface: '#151F18', background: '#0E140F', addressBar: '#1A271D' },
      pureAddressBar: '#1A271D',
      pureCard: '#0A100B',
    },
  },
  {
    key: 'emerald',
    label: 'Emerald',
    light: {
      primary: '#138A5E',
      base: { surface: '#D3F5E4', background: '#E5FBF1', addressBar: '#BFEBD3' },
      soft: { surface: '#E5F8EE', background: '#F1FCF6', addressBar: '#D6F0E3' },
      pureAddressBar: '#C9EEDA',
      pureCard: '#E4F8EE',
    },
    dark: {
      primary: '#3FCA8B',
      base: { surface: '#132E22', background: '#0C1F17', addressBar: '#1A3D2C' },
      soft: { surface: '#0F211A', background: '#091712', addressBar: '#132A21' },
      pureAddressBar: '#132A21',
      pureCard: '#06120D',
    },
  },
  {
    key: 'blue',
    label: 'Blue',
    light: {
      primary: '#1B58B0',
      base: { surface: '#E2EDFB', background: '#EEF4FF', addressBar: '#D5E5F7' },
      soft: { surface: '#E8F0F9', background: '#F0F5FD', addressBar: '#DDEAF8' },
      pureAddressBar: '#D5E4F9',
      pureCard: '#E8F0FC',
    },
    dark: {
      primary: '#79ADEF',
      base: { surface: '#162030', background: '#0F1829', addressBar: '#1E2B40' },
      soft: { surface: '#131C26', background: '#0E1218', addressBar: '#172030' },
      pureAddressBar: '#172030',
      pureCard: '#070F1C',
    },
  },
  {
    key: 'ruby',
    label: 'Ruby',
    light: {
      primary: '#C3123A',
      base: { surface: '#FBD6DC', background: '#FFEBEE', addressBar: '#F5C1C9' },
      soft: { surface: '#FAE6E9', background: '#FDF2F3', addressBar: '#F5D8DC' },
      pureAddressBar: '#F2C7CE',
      pureCard: '#F9E3E7',
    },
    dark: {
      primary: '#E5566B',
      base: { surface: '#351319', background: '#220C10', addressBar: '#481A22' },
      soft: { surface: '#221012', background: '#160A0C', addressBar: '#2A1417' },
      pureAddressBar: '#2A1417',
      pureCard: '#190709',
    },
  },
  {
    key: 'gold',
    label: 'Gold',
    light: {
      primary: '#9A7815',
      base: { surface: '#F7ECC8', background: '#FDF8E9', addressBar: '#EFDFA9' },
      soft: { surface: '#F8F1DA', background: '#FCFAF1', addressBar: '#F1E6C0' },
      pureAddressBar: '#EEDFAE',
      pureCard: '#F7EFD4',
    },
    dark: {
      primary: '#D4AF37',
      base: { surface: '#332912', background: '#231C0D', addressBar: '#423518' },
      soft: { surface: '#211B10', background: '#16120A', addressBar: '#292216' },
      pureAddressBar: '#292216',
      pureCard: '#191408',
    },
  },
  {
    key: 'sky',
    label: 'Sky',
    light: {
      primary: '#3A85B0',
      base: { surface: '#E0F1FB', background: '#EEF9FF', addressBar: '#CFE7F5' },
      soft: { surface: '#ECF7FC', background: '#F5FBFE', addressBar: '#DFF0F8' },
      pureAddressBar: '#D5ECF7',
      pureCard: '#E9F5FB',
    },
    dark: {
      primary: '#8FCBEF',
      base: { surface: '#1B2C34', background: '#121C22', addressBar: '#233A44' },
      soft: { surface: '#161F23', background: '#0E1518', addressBar: '#1B262A' },
      pureAddressBar: '#1B262A',
      pureCard: '#0A1114',
    },
  },
  {
    key: 'terracotta',
    label: 'Terracotta',
    light: {
      primary: '#A6501F',
      base: { surface: '#F6DDC8', background: '#FCEFE5', addressBar: '#EEC7A5' },
      soft: { surface: '#F9EADD', background: '#FDF5EE', addressBar: '#F2DCC6' },
      pureAddressBar: '#EFCCA9',
      pureCard: '#F7E4D3',
    },
    dark: {
      primary: '#D97E56',
      base: { surface: '#2F1D10', background: '#211309', addressBar: '#3E2716' },
      soft: { surface: '#22160E', background: '#180F08', addressBar: '#2A1C12' },
      pureAddressBar: '#2A1C12',
      pureCard: '#170D07',
    },
  },
  {
    key: 'sepia',
    label: 'Sepia',
    light: {
      primary: '#8C6425',
      base: { surface: '#F3E5C8', background: '#FBF3E3', addressBar: '#EAD8B2' },
      soft: { surface: '#F8EFDB', background: '#FCF8EF', addressBar: '#F1E4C7' },
      pureAddressBar: '#EBDCB8',
      pureCard: '#F6ECD6',
    },
    dark: {
      primary: '#C9A876',
      base: { surface: '#2E2517', background: '#211A10', addressBar: '#3B301E' },
      soft: { surface: '#1E1810', background: '#141009', addressBar: '#251E13' },
      pureAddressBar: '#251E13',
      pureCard: '#150F08',
    },
  },
];

export const SURFACE_INTENSITY_OPTIONS: { key: SurfaceIntensity; label: string }[] = [
  { key: 'pure', label: 'Pure' },
  { key: 'soft_tint', label: 'Soft Tint' },
  { key: 'balanced', label: 'Balanced' },
  { key: 'strong', label: 'Strong' },
  { key: 'deep', label: 'Deep' },
];

function hexToRgba(hex: string, alpha: number): string {
  const clean = hex.replace('#', '');
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean;
  const n = parseInt(full, 16);
  const r = (n >> 16) & 255;
  const g = (n >> 8) & 255;
  const b = n & 255;
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

export function applyClintTheme(
  accentKey: string,
  mode: ThemeMode,
  intensity: SurfaceIntensity,
): void {
  const palette = ACCENT_PALETTES.find((p) => p.key === accentKey) ?? ACCENT_PALETTES[1];
  const tones = mode === 'dark' ? palette.dark : palette.light;
  const root = document.documentElement;

  let background = tones.soft.background;
  let surface = tones.soft.surface;
  let card = mode === 'dark' ? tones.base.surface : '#ffffff';
  let cardSubtle = tones.soft.surface;
  let addressBar = tones.soft.addressBar;

  if (intensity === 'pure') {
    background = mode === 'dark' ? '#09090b' : '#ffffff';
    surface = tones.pureCard;
    card = mode === 'dark' ? tones.pureCard : '#ffffff';
    cardSubtle = background;
    addressBar = tones.pureAddressBar;
  } else if (intensity === 'balanced') {
    background = tones.base.background;
    surface = tones.base.surface;
    card = mode === 'dark' ? tones.base.surface : '#ffffff';
    cardSubtle = tones.soft.surface;
    addressBar = tones.base.addressBar;
  } else if (intensity === 'strong') {
    background = tones.base.surface;
    surface = tones.base.addressBar;
    card = tones.base.background;
    cardSubtle = tones.base.surface;
    addressBar = tones.base.addressBar;
  } else if (intensity === 'deep') {
    background = mode === 'dark' ? tones.pureCard : tones.base.addressBar;
    surface = tones.base.surface;
    card = tones.base.background;
    cardSubtle = tones.soft.background;
    addressBar = tones.base.addressBar;
  }

  root.style.setProperty('--cb-primary', tones.primary);
  root.style.setProperty('--cb-primary-soft', hexToRgba(tones.primary, mode === 'dark' ? 0.2 : 0.13));
  root.style.setProperty('--cb-background', background);
  root.style.setProperty('--cb-surface', surface);
  root.style.setProperty('--cb-card', card);
  root.style.setProperty('--cb-card-subtle', cardSubtle);
  root.style.setProperty('--cb-address-bar', addressBar);
  root.style.setProperty(
    '--cb-border',
    mode === 'dark' ? 'rgba(255, 255, 255, 0.10)' : 'rgba(23, 26, 33, 0.10)',
  );
  root.style.setProperty('--cb-text', mode === 'dark' ? '#f4f4f8' : '#171a21');
  root.style.setProperty('--cb-text-muted', mode === 'dark' ? '#a0a6b8' : '#5c6270');
  root.style.setProperty('--cb-danger', mode === 'dark' ? '#f07878' : '#c3123a');
  root.style.setProperty('--cb-success', mode === 'dark' ? '#6fdba8' : '#138a5e');
  root.style.setProperty('--cb-warning', mode === 'dark' ? '#e0ac5e' : '#b5821e');
  root.dataset.theme = mode;
}
