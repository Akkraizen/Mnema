import { context } from "esbuild";
import { spawn } from "node:child_process";
import { watch } from "node:fs";
import { resolve } from "node:path";
import { parseArgs } from "node:util";
import { WEB_EXT_BINARY, STATIC_FILES, TARGETS, bundleOptions, cleanOutput, writeStaticFiles } from "./bundle.mjs";

const STATIC_DELAY_MILLIS = 150;
const PROFILE_DIRECTORY = ".dev-profile";

const { values: options } = parseArgs({
  options: {
    firefox: { type: "string", default: process.env.MNEMA_FIREFOX ?? "firefox" },
    "no-browser": { type: "boolean", default: false },
    url: { type: "string" },
  },
});

const target = TARGETS.firefox;

function log(message) {
  console.log(`[mnema-dev] ${new Date().toLocaleTimeString()} ${message}`);
}

function rebuildReporter() {
  return {
    name: "mnema-dev-reporter",
    setup(build) {
      build.onEnd((result) => {
        if (result.errors.length > 0) log(`сборка с ошибками: ${result.errors.length}`);
        else log("сборка обновлена");
      });
    },
  };
}

function watchStaticFiles() {
  let timer = null;
  const isStatic = (name) => name !== null && (STATIC_FILES.includes(name) || name.startsWith("icons"));
  return watch("src", { recursive: true }, (_, fileName) => {
    if (!isStatic(fileName?.replaceAll("\\", "/") ?? null)) return;
    clearTimeout(timer);
    timer = setTimeout(() => {
      try {
        writeStaticFiles(target);
        log(`обновлён ${fileName}`);
      } catch (error) {
        log(`не удалось скопировать ${fileName}: ${error.message}`);
      }
    }, STATIC_DELAY_MILLIS);
  });
}

function runFirefox() {
  const args = [
    WEB_EXT_BINARY,
    "run",
    "--source-dir", resolve(target.directory),
    "--firefox", options.firefox,
    "--firefox-profile", resolve(PROFILE_DIRECTORY),
    "--profile-create-if-missing",
    "--keep-profile-changes",
  ];
  if (options.url) args.push("--start-url", options.url);
  return spawn(process.execPath, args, { stdio: "inherit" });
}

cleanOutput(target);
writeStaticFiles(target);
const bundler = await context({ ...bundleOptions(target), plugins: [rebuildReporter()] });
await bundler.rebuild();
await bundler.watch();
const staticWatcher = watchStaticFiles();
log(`слежу за src, результат в ${target.directory}`);

async function stop(code) {
  staticWatcher.close();
  await bundler.dispose();
  process.exit(code);
}

process.on("SIGINT", () => void stop(0));

if (!options["no-browser"]) {
  const firefox = runFirefox();
  firefox.on("exit", (code) => void stop(code ?? 0));
}
