export type ThemeMode = "system" | "light" | "dark";

export type Palette = Record<string, string>;

export interface AppTheme {
  mode: ThemeMode;
  light: Palette;
  dark: Palette;
}

export type RoleChoice = string | readonly [light: string, dark: string];

export type Variables = Record<string, RoleChoice>;

export const THEME_KEY = "appTheme";

const ROLES = [
  "surface",
  "surfaceContainerLowest",
  "surfaceContainer",
  "surfaceContainerHigh",
  "surfaceContainerHighest",
  "onSurface",
  "onSurfaceVariant",
  "primary",
  "onPrimary",
  "primaryContainer",
  "onPrimaryContainer",
  "secondaryContainer",
  "onSecondaryContainer",
  "outlineVariant",
  "error",
] as const;

const HEX = /^#[0-9a-f]{6}$/i;
const MODES: readonly ThemeMode[] = ["system", "light", "dark"];

export const PopupVariables: Variables = {
  "--bg": "surface",
  "--surface": ["surfaceContainerLowest", "surfaceContainer"],
  "--surface-hover": "surfaceContainerHigh",
  "--header": "surfaceContainer",
  "--on-header": "onSurface",
  "--text": "onSurface",
  "--muted": "onSurfaceVariant",
  "--primary": "primary",
  "--on-primary": "onPrimary",
  "--tonal": "secondaryContainer",
  "--on-tonal": "onSecondaryContainer",
  "--outline": "outlineVariant",
  "--danger": "error",
  "--segment": ["surfaceContainerLowest", "surfaceContainer"],
  "--brand": "primary",
  "--brand-on": "primaryContainer",
};

export const PanelVariables: Variables = {
  "--bg": "surfaceContainer",
  "--text": "onSurface",
  "--muted": "onSurfaceVariant",
  "--primary": "primary",
  "--on-primary": "onPrimary",
  "--tonal": "secondaryContainer",
  "--on-tonal": "onSecondaryContainer",
  "--hover": ["surfaceContainerHigh", "surfaceContainerHighest"],
  "--segment": "surface",
  "--outline": "outlineVariant",
  "--danger": "error",
  "--brand": "primary",
  "--brand-on": "primaryContainer",
};

function palette(value: unknown): Palette | null {
  if (typeof value !== "object" || value === null) return null;
  const source = value as Record<string, unknown>;
  const result: Palette = {};
  for (const role of ROLES) {
    const color = source[role];
    if (typeof color !== "string" || !HEX.test(color)) return null;
    result[role] = color.toLowerCase();
  }
  return result;
}

export function parseTheme(value: unknown): AppTheme | null {
  if (typeof value !== "object" || value === null) return null;
  const source = value as Record<string, unknown>;
  const mode = MODES.find((candidate) => candidate === source.mode);
  const light = palette(source.light);
  const dark = palette(source.dark);
  if (!mode || !light || !dark) return null;
  return { mode, light, dark };
}

function block(selector: string, variables: Variables, colors: Palette, dark: boolean): string {
  const declarations = Object.entries(variables).map(([name, choice]) => {
    const role = typeof choice === "string" ? choice : choice[dark ? 1 : 0];
    return `${name}: ${colors[role]};`;
  });
  return `${selector} { ${declarations.join(" ")} color-scheme: ${dark ? "dark" : "light"}; }`;
}

export function themeCss(theme: AppTheme, selector: string, variables: Variables): string {
  if (theme.mode === "light") return block(selector, variables, theme.light, false);
  if (theme.mode === "dark") return block(selector, variables, theme.dark, true);
  return `${block(selector, variables, theme.light, false)}\n@media (prefers-color-scheme: dark) { ${block(selector, variables, theme.dark, true)} }`;
}
