import { build } from "esbuild";
import { spawnSync } from "node:child_process";
import { copyFileSync, cpSync, existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, statSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { parseArgs } from "node:util";
import { WEB_EXT_BINARY, TARGETS, bundleOptions, cleanOutput, writeStaticFiles } from "./bundle.mjs";

const SIGNED_DIRECTORY = "signed";
const ROOT_BUILD_SCRIPT = "../../build.gradle.kts";
const REVIEWER_NOTES = "../../docs/EXTENSION-SOURCE.md";
const SOURCE_ENTRIES = ["src", "test", "build.mjs", "bundle.mjs", "dev.mjs", "sign.mjs", "package.json", "package-lock.json", "tsconfig.json"];
const REQUIRED_ENVIRONMENT = ["WEB_EXT_API_KEY", "WEB_EXT_API_SECRET"];

const { values: options } = parseArgs({
  options: {
    version: { type: "string" },
    "approval-timeout": { type: "string", default: "900000" },
  },
});

function fail(message) {
  console.error(`[mnema-sign] ${message}`);
  process.exit(1);
}

function log(message) {
  console.log(`[mnema-sign] ${message}`);
}

function appVersion() {
  if (options.version) return options.version;
  const script = readFileSync(ROOT_BUILD_SCRIPT, "utf8");
  const match = script.match(/^\s*version\s*=\s*"([^"]+)"/m);
  if (!match) fail(`no version found in ${ROOT_BUILD_SCRIPT}; pass --version`);
  return match[1].split("-")[0];
}

function run(command, args, description, cwd = undefined) {
  const result = spawnSync(command, args, { stdio: "inherit", env: process.env, cwd });
  if (result.status !== 0) fail(`${description} failed`);
}

function sourceArchive(workspace, version) {
  const staging = join(workspace, `mnema-browser-extension-${version}`);
  mkdirSync(staging, { recursive: true });
  for (const entry of SOURCE_ENTRIES) cpSync(entry, join(staging, entry), { recursive: true });
  copyFileSync(REVIEWER_NOTES, join(staging, "README.md"));
  const archiveName = `mnema-browser-extension-${version}-source.tar.gz`;
  run("tar", ["-czf", archiveName, `mnema-browser-extension-${version}`], "packing the source archive", workspace);
  return join(workspace, archiveName);
}

function newestPackage(directory) {
  const packages = readdirSync(directory)
    .filter((name) => name.endsWith(".xpi"))
    .map((name) => join(directory, name))
    .sort((left, right) => statSync(right).mtimeMs - statSync(left).mtimeMs);
  return packages[0] ?? null;
}

const missing = REQUIRED_ENVIRONMENT.filter((name) => !process.env[name]);
if (missing.length > 0) fail(`set ${missing.join(" and ")} to the JWT issuer and secret from https://addons.mozilla.org/developers/addon/api/key/`);

const version = appVersion();
const target = resolve(SIGNED_DIRECTORY, `mnema-${version}.xpi`);
if (existsSync(target)) fail(`${target} already exists; AMO signs every version once, so raise the app version first`);

process.env.MNEMA_EXTENSION_VERSION = version;
const firefox = TARGETS.firefox;
cleanOutput(firefox);
await build(bundleOptions(firefox));
writeStaticFiles(firefox);
log(`built version ${version} into ${firefox.directory}`);

const workspace = mkdtempSync(join(tmpdir(), "mnema-sign-"));
try {
  const archive = sourceArchive(workspace, version);
  const artifacts = join(workspace, "artifacts");
  mkdirSync(artifacts);
  log("uploading to addons.mozilla.org as unlisted; this waits for Mozilla's automatic review");
  run(process.execPath, [
    WEB_EXT_BINARY,
    "sign",
    "--channel", "unlisted",
    "--source-dir", resolve(firefox.directory),
    "--artifacts-dir", artifacts,
    "--upload-source-code", archive,
    "--approval-timeout", options["approval-timeout"],
  ], "web-ext sign");
  const signed = newestPackage(artifacts);
  if (!signed) fail("web-ext finished without a signed package; download it from the Developer Hub into the signed folder");
  mkdirSync(SIGNED_DIRECTORY, { recursive: true });
  copyFileSync(signed, target);
  log(`signed package: ${target}`);
} finally {
  rmSync(workspace, { recursive: true, force: true });
}
