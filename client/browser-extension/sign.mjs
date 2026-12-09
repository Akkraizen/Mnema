import { build } from "esbuild";
import { SignJWT } from "jose";
import { spawnSync } from "node:child_process";
import { createHash } from "node:crypto";
import { copyFileSync, cpSync, existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { parseArgs } from "node:util";
import { WEB_EXT_BINARY, TARGETS, bundleOptions, cleanOutput, writeStaticFiles } from "./bundle.mjs";

const SIGNED_DIRECTORY = "signed";
const ROOT_BUILD_SCRIPT = "../../build.gradle.kts";
const REVIEWER_NOTES = "../../docs/EXTENSION-SOURCE.md";
const SOURCE_ENTRIES = ["src", "test", "build.mjs", "bundle.mjs", "dev.mjs", "sign.mjs", "package.json", "package-lock.json", "tsconfig.json"];
const REQUIRED_ENVIRONMENT = ["WEB_EXT_API_KEY", "WEB_EXT_API_SECRET"];
const AMO_API = "https://addons.mozilla.org/api/v5/addons/addon";
const AMO_TOKEN_LIFETIME = "60seconds";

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

function addonId() {
  const manifest = JSON.parse(readFileSync("src/manifest.json", "utf8"));
  const id = manifest.browser_specific_settings?.gecko?.id;
  if (!id) fail("src/manifest.json has no browser_specific_settings.gecko.id");
  return id;
}

async function amoToken() {
  return new SignJWT({ iss: process.env.WEB_EXT_API_KEY })
    .setProtectedHeader({ alg: "HS256" })
    .setIssuedAt()
    .setExpirationTime(AMO_TOKEN_LIFETIME)
    .sign(new TextEncoder().encode(process.env.WEB_EXT_API_SECRET));
}

async function amoFetch(url) {
  return fetch(url, { headers: { Authorization: `JWT ${await amoToken()}` } });
}

function checkHash(bytes, expected, version) {
  const [algorithm, digest] = (expected ?? "").split(":");
  if (algorithm !== "sha256" || !digest) fail(`addons.mozilla.org gave no SHA-256 hash for version ${version}`);
  const actual = createHash("sha256").update(bytes).digest("hex");
  if (actual !== digest) fail(`the package of version ${version} downloaded from addons.mozilla.org does not match its hash`);
}

async function downloadSignedVersion(version, target) {
  const response = await amoFetch(`${AMO_API}/${encodeURIComponent(addonId())}/versions/${encodeURIComponent(version)}/`);
  if (response.status === 404) return false;
  if (!response.ok) fail(`addons.mozilla.org answered ${response.status} when asked for version ${version}`);
  const { file } = await response.json();
  if (file?.status !== "public" || !file.url) {
    fail(`version ${version} is already on addons.mozilla.org but not signed yet (file status ${file?.status ?? "unknown"}); run again once Mozilla approves it`);
  }
  const download = await amoFetch(file.url);
  if (!download.ok) fail(`downloading the signed package of version ${version} failed with ${download.status}`);
  const bytes = Buffer.from(await download.arrayBuffer());
  checkHash(bytes, file.hash, version);
  mkdirSync(SIGNED_DIRECTORY, { recursive: true });
  writeFileSync(target, bytes);
  return true;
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
if (await downloadSignedVersion(version, target)) {
  log(`version ${version} was already signed on addons.mozilla.org; downloaded it to ${target}`);
  process.exit(0);
}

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
