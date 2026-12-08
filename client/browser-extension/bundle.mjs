import { copyFileSync, cpSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

export const ENTRY_POINTS = ["src/background.ts", "src/content.ts", "src/popup.ts", "src/relay.ts", "src/webauthn.ts"];
export const STATIC_FILES = ["popup.html", "popup.css", "manifest.json"];

export const WEB_EXT_BINARY = fileURLToPath(new URL("./node_modules/web-ext/bin/web-ext.js", import.meta.url));

const VERSION_PATTERN = /^\d+(\.\d+){0,3}$/;

export function readManifest() {
  const manifest = JSON.parse(readFileSync("src/manifest.json", "utf8"));
  const version = process.env.MNEMA_EXTENSION_VERSION;
  if (!version) return manifest;
  if (!VERSION_PATTERN.test(version)) throw new Error(`MNEMA_EXTENSION_VERSION must be up to four numbers separated by dots, got ${version}`);
  return { ...manifest, version };
}

function chromiumManifest(manifest) {
  const { browser_specific_settings: _, background, ...rest } = manifest;
  return { ...rest, minimum_chrome_version: "120", background: { service_worker: background.scripts[0] } };
}

export const TARGETS = {
  firefox: { directory: "dist", target: "firefox140", manifest: (manifest) => manifest },
  chromium: { directory: "dist-chromium", target: "chrome120", manifest: chromiumManifest },
};

export function bundleOptions(target) {
  return {
    entryPoints: ENTRY_POINTS,
    bundle: true,
    format: "iife",
    target: target.target,
    loader: { ".svg": "text" },
    outdir: target.directory,
  };
}

export function cleanOutput(target) {
  rmSync(target.directory, { recursive: true, force: true });
  mkdirSync(target.directory, { recursive: true });
}

export function writeStaticFiles(target) {
  writeFileSync(join(target.directory, "manifest.json"), JSON.stringify(target.manifest(readManifest()), null, 2) + "\n");
  for (const file of ["popup.html", "popup.css"]) copyFileSync(join("src", file), join(target.directory, file));
  cpSync("src/icons", join(target.directory, "icons"), { recursive: true });
}
