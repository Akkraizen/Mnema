import { test } from "node:test";
import assert from "node:assert/strict";
import { NativeClient, type NativePort } from "../src/native";
import { Vault } from "../src/vault";

function scripted(answer: (message: Record<string, unknown>) => Record<string, unknown>): NativeClient {
  return new NativeClient(() => {
    const listeners: ((message: unknown) => void)[] = [];
    const port: NativePort = {
      postMessage: (message) => queueMicrotask(() => listeners.forEach((listener) => listener({ ...answer(message as Record<string, unknown>), id: (message as { id: string }).id }))),
      onMessage: { addListener: (listener) => void listeners.push(listener) },
      onDisconnect: { addListener: () => undefined },
      disconnect: () => undefined,
    };
    return port;
  });
}

test("logins report a locked vault and a revoked pairing", async () => {
  let token: string | null = "t";
  const tokens = { read: async () => token, write: async (value: string | null) => void (token = value) };
  const locked = new Vault(scripted(() => ({ type: "error", error: "LOCKED" })), tokens, "Firefox");
  assert.deepEqual(await locked.logins("https://example.test"), { availability: "locked" });
  const revoked = new Vault(scripted(() => ({ type: "error", error: "NOT_PAIRED" })), tokens, "Firefox");
  assert.deepEqual(await revoked.logins("https://example.test"), { availability: "unpaired" });
  assert.equal(token, null);
  assert.deepEqual(await revoked.pairingState(), { phase: "unpaired" });
});

test("pairing shows the code and stores the token once approved", async () => {
  let token: string | null = null;
  const tokens = { read: async () => token, write: async (value: string | null) => void (token = value) };
  const vault = new Vault(scripted((message) => {
    if (message.type === "pair") return { type: "pairPending", requestId: "r", code: "123456" };
    if (message.type === "pairStatus") return { type: "pairApproved", token: "secret", clientId: "c" };
    return { type: "logins", logins: [{ id: "1", title: "Mail", username: "me", hasTotp: false }] };
  }), tokens, "Firefox");
  assert.deepEqual(await vault.pair(), { phase: "waiting", code: "123456" });
  await new Promise((resolve) => setTimeout(resolve, 1_700));
  assert.equal(token, "secret");
  assert.deepEqual(await vault.pairingState(), { phase: "paired" });
  const logins = await vault.logins("https://mail.example.test");
  assert.equal(logins.availability, "ready");
  assert.equal(logins.availability === "ready" ? logins.lookalike : undefined, null);
});

test("logins carry the saved site a lookalike page imitates", async () => {
  const tokens = { read: async () => "secret", write: async () => undefined };
  const vault = new Vault(scripted(() => ({ type: "logins", logins: [], lookalike: "paypal.com" })), tokens, "Firefox");
  assert.deepEqual(await vault.logins("https://paypa1.com"), { availability: "ready", logins: [], lookalike: "paypal.com" });
});

test("the extension version is reported once, after the first answered request", async () => {
  const sent: Record<string, unknown>[] = [];
  const tokens = { read: async () => "secret", write: async () => undefined };
  const vault = new Vault(scripted((message) => {
    sent.push(message);
    return message.type === "status" ? { type: "status", paired: true, locked: false } : { type: "logins", logins: [], lookalike: null };
  }), tokens, "Firefox", "1.4.0");
  await vault.logins("https://example.test");
  await vault.logins("https://example.test");
  await new Promise((resolve) => setTimeout(resolve, 10));
  const reports = sent.filter((message) => message.type === "status");
  assert.equal(reports.length, 1);
  assert.equal(reports[0].version, "1.4.0");
  assert.equal(reports[0].token, "secret");
});
