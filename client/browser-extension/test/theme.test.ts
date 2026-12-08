import { test } from "node:test";
import assert from "node:assert/strict";
import { PanelVariables, PopupVariables, parseTheme, themeCss } from "../src/theme";

const roles = [
  "surface", "surfaceContainerLowest", "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest", "onSurface", "onSurfaceVariant",
  "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "secondaryContainer", "onSecondaryContainer", "outlineVariant", "error",
];

function palette(primary: string): Record<string, string> {
  return Object.fromEntries(roles.map((role) => [role, role === "primary" ? primary : "#102030"]));
}

test("a theme from Mnema is accepted only with every role as a hex colour", () => {
  const theme = parseTheme({ type: "theme", mode: "dark", light: palette("#3D64D8"), dark: palette("#b3c5ff") });
  assert.equal(theme?.mode, "dark");
  assert.equal(theme?.light.primary, "#3d64d8");
  assert.equal(parseTheme({ mode: "dark", light: palette("red; } body { display: none"), dark: palette("#b3c5ff") }), null);
  assert.equal(parseTheme({ mode: "sepia", light: palette("#3d64d8"), dark: palette("#b3c5ff") }), null);
  assert.equal(parseTheme({ mode: "light", light: { primary: "#3d64d8" }, dark: palette("#b3c5ff") }), null);
  assert.equal(parseTheme(null), null);
});

test("the stylesheet follows the mode chosen in Mnema", () => {
  const light = palette("#3d64d8");
  const dark = palette("#b3c5ff");
  const system = themeCss({ mode: "system", light, dark }, ":root", PopupVariables);
  assert.match(system, /^:root \{ [^}]*--primary: #3d64d8;[^}]*color-scheme: light; \}/);
  assert.match(system, /@media \(prefers-color-scheme: dark\) \{ :root \{ [^}]*--primary: #b3c5ff;/);
  const forcedDark = themeCss({ mode: "dark", light, dark }, ".panel", PanelVariables);
  assert.doesNotMatch(forcedDark, /@media|#3d64d8/);
  assert.match(forcedDark, /--brand: #b3c5ff;/);
  assert.match(forcedDark, /color-scheme: dark;/);
});
