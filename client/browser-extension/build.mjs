import { build } from "esbuild";
import { readdirSync, rmSync } from "node:fs";
import { join } from "node:path";
import { TARGETS, bundleOptions, cleanOutput, writeStaticFiles } from "./bundle.mjs";

const tests = process.argv.includes("--tests");

if (tests) {
  rmSync("dist-test", { recursive: true, force: true });
  const entries = readdirSync("test").filter((name) => name.endsWith(".test.ts")).map((name) => join("test", name));
  await build({ entryPoints: entries, bundle: true, platform: "node", format: "esm", outdir: "dist-test", outExtension: { ".js": ".mjs" } });
} else {
  for (const target of Object.values(TARGETS)) {
    cleanOutput(target);
    await build(bundleOptions(target));
    writeStaticFiles(target);
  }
}
