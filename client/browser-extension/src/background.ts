import type { ContentRequest, PendingSave, PopupRequest, PopupState, TabCommand } from "./messages";
import { hostOf } from "./fields";
import { TotpFollowUps } from "./followUp";
import { NativeClient } from "./native";
import { currentBrowserName, ext, respondWith } from "./platform";
import { THEME_KEY, parseTheme, type AppTheme } from "./theme";
import { Vault } from "./vault";

const TOKEN_KEY = "pairingToken";
const SAVE_TTL_MILLIS = 5 * 60_000;

interface StoredSave extends PendingSave {
  url: string;
  password: string;
  createdAt: number;
}

const vault = new Vault(
  new NativeClient(() => ext.runtime.connectNative("dev.akkraizen.mnema") as never),
  {
    async read() {
      const stored = await ext.storage.local.get(TOKEN_KEY);
      return typeof stored[TOKEN_KEY] === "string" ? (stored[TOKEN_KEY] as string) : null;
    },
    async write(token) {
      if (token) await ext.storage.local.set({ [TOKEN_KEY]: token });
      else await ext.storage.local.remove(TOKEN_KEY);
    },
  },
  currentBrowserName(),
  ext.runtime.getManifest().version,
);

const pendingSaves = new Map<number, StoredSave>();
const followUps = new TotpFollowUps();

async function currentTheme(): Promise<AppTheme | null> {
  try {
    const theme = await vault.theme();
    if (theme) {
      await ext.storage.local.set({ [THEME_KEY]: theme });
      return theme;
    }
  } catch {
    return parseTheme((await ext.storage.local.get(THEME_KEY))[THEME_KEY]);
  }
  return null;
}

function pendingFor(tabId: number | undefined): StoredSave | null {
  if (tabId === undefined) return null;
  const save = pendingSaves.get(tabId);
  if (!save) return null;
  if (Date.now() - save.createdAt > SAVE_TTL_MILLIS) {
    pendingSaves.delete(tabId);
    return null;
  }
  return save;
}

async function confirmSave(tabId: number): Promise<boolean> {
  const save = pendingFor(tabId);
  if (!save) return false;
  pendingSaves.delete(tabId);
  await vault.save(save.url, save.username, save.password);
  return true;
}

async function rememberSubmission(tabId: number, url: string, username: string, password: string): Promise<void> {
  const host = hostOf(url);
  if (!host) return;
  const result = await vault.logins(url);
  if (result.availability !== "ready" || result.lookalike !== null) return;
  const existing = result.logins.find((login) => login.username === username);
  if (existing) {
    const known = await vault.credentials(url, existing.id);
    if (known.password === password) return;
  }
  pendingSaves.set(tabId, { url, host, username, password, update: existing !== undefined, createdAt: Date.now() });
}

function senderUrl(sender: browser.runtime.MessageSender): string {
  return sender.url ?? sender.tab?.url ?? "";
}

async function handleContent(request: ContentRequest, sender: browser.runtime.MessageSender): Promise<unknown> {
  const url = senderUrl(sender);
  const tabId = sender.tab?.id;
  switch (request.kind) {
    case "logins":
      return vault.logins(url);
    case "fill": {
      const credentials = await vault.credentials(url, request.itemId);
      if (tabId !== undefined && credentials.password !== null) followUps.remember(tabId, url, request.itemId, Date.now());
      return credentials;
    }
    case "followUpTotp": {
      const itemId = tabId === undefined ? null : followUps.take(tabId, url, Date.now());
      return itemId ? vault.totp(url, itemId).catch(() => null) : null;
    }
    case "totp":
      return vault.totp(url, request.itemId);
    case "submitted":
      if (tabId !== undefined) await rememberSubmission(tabId, url, request.username, request.password);
      return null;
    case "pendingSave": {
      const save = pendingFor(tabId);
      return save ? { host: save.host, username: save.username, update: save.update } : null;
    }
    case "confirmSave":
      return tabId === undefined ? false : confirmSave(tabId);
    case "dismissSave":
      if (tabId !== undefined) pendingSaves.delete(tabId);
      return null;
    case "showApp":
      await vault.showApp();
      return null;
    case "theme":
      return currentTheme();
    case "passkeyCreate":
    case "passkeyGet":
      return vault.passkey(url, request);
  }
}

async function handlePopup(request: PopupRequest): Promise<unknown> {
  switch (request.kind) {
    case "popupState": {
      const save = pendingFor(request.tabId);
      const state: PopupState = {
        pairing: await vault.pairingState(),
        logins: await vault.logins(request.url),
        pendingSave: save ? { host: save.host, username: save.username, update: save.update } : null,
      };
      return state;
    }
    case "popupFill": {
      const credentials = await vault.credentials(request.url, request.itemId);
      const command: TabCommand = { kind: "fillWith", credentials };
      await ext.tabs.sendMessage(request.tabId, command, { frameId: 0 });
      if (credentials.password !== null) followUps.remember(request.tabId, request.url, request.itemId, Date.now());
      return true;
    }
    case "popupTotp":
      return vault.totp(request.url, request.itemId);
    case "pair":
      return vault.pair();
    case "pairing":
      return vault.pairingState();
    case "forget":
      await vault.forget();
      await ext.storage.local.remove(THEME_KEY);
      return null;
    case "showApp":
      await vault.showApp();
      return null;
    case "confirmSave":
      return confirmSave(request.tabId);
    case "dismissSave":
      pendingSaves.delete(request.tabId);
      return null;
    case "theme":
      return currentTheme();
  }
}

ext.runtime.onMessage.addListener((message: unknown, sender: browser.runtime.MessageSender, sendResponse: (response?: unknown) => void) => {
  if (sender.id !== ext.runtime.id) return false;
  const request = message as { kind: string };
  return respondWith(sender.tab ? handleContent(request as ContentRequest, sender) : handlePopup(request as PopupRequest), sendResponse);
});

ext.tabs.onRemoved.addListener((tabId) => {
  pendingSaves.delete(tabId);
  followUps.forget(tabId);
});

ext.commands.onCommand.addListener(async (command) => {
  if (command !== "fill-login") return;
  const [tab] = await ext.tabs.query({ active: true, currentWindow: true });
  if (tab?.id === undefined) return;
  const message: TabCommand = { kind: "fillFirst" };
  await ext.tabs.sendMessage(tab.id, message, { frameId: 0 }).catch(() => undefined);
});
