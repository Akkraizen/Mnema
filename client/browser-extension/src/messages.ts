import type { PasskeyRequest } from "./passkeys";

export interface LoginSummary {
  id: string;
  title: string;
  username: string;
  hasTotp: boolean;
}

export type Availability = "ready" | "locked" | "unpaired" | "offline";

export type LoginsResult = { availability: "ready"; logins: LoginSummary[]; lookalike: string | null } | { availability: Exclude<Availability, "ready"> };

export interface Credentials {
  username: string;
  password: string | null;
}

export interface PendingSave {
  host: string;
  username: string;
  update: boolean;
}

export type PairingState =
  | { phase: "unpaired" }
  | { phase: "waiting"; code: string }
  | { phase: "paired" }
  | { phase: "denied" }
  | { phase: "failed"; reason: string };

export type ContentRequest =
  | { kind: "logins" }
  | { kind: "fill"; itemId: string }
  | { kind: "totp"; itemId: string }
  | { kind: "followUpTotp" }
  | { kind: "submitted"; username: string; password: string }
  | { kind: "pendingSave" }
  | { kind: "confirmSave" }
  | { kind: "dismissSave" }
  | { kind: "showApp" }
  | { kind: "theme" }
  | PasskeyRequest;

export type PopupRequest =
  | { kind: "popupState"; tabId: number; url: string }
  | { kind: "popupFill"; tabId: number; url: string; itemId: string }
  | { kind: "popupTotp"; url: string; itemId: string }
  | { kind: "pair" }
  | { kind: "pairing" }
  | { kind: "forget" }
  | { kind: "showApp" }
  | { kind: "confirmSave"; tabId: number }
  | { kind: "dismissSave"; tabId: number }
  | { kind: "theme" };

export type TabCommand = { kind: "fillWith"; credentials: Credentials } | { kind: "fillFirst" };

export interface PopupState {
  pairing: PairingState;
  logins: LoginsResult;
  pendingSave: PendingSave | null;
}
