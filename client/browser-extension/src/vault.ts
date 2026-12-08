import type { Credentials, LoginSummary, LoginsResult, PairingState } from "./messages";
import { NativeClient, NativeUnavailable, type Reply } from "./native";
import { outcomeOf, type PasskeyOutcome, type PasskeyRequest } from "./passkeys";
import { parseTheme, type AppTheme } from "./theme";

const PASSKEY_TIMEOUT_MILLIS = 125_000;

export interface TokenStore {
  read(): Promise<string | null>;
  write(token: string | null): Promise<void>;
}

export class VaultLocked extends Error {}

export class NotPaired extends Error {}

export class Offline extends Error {}

export class Vault {
  private pairing: PairingState = { phase: "unpaired" };
  private pairingRequest: string | null = null;
  private pollTimer: ReturnType<typeof setTimeout> | null = null;
  private versionReported = false;

  constructor(
    private readonly client: NativeClient,
    private readonly tokens: TokenStore,
    private readonly browserName: string,
    private readonly extensionVersion = "",
  ) {}

  async pairingState(): Promise<PairingState> {
    if (this.pairing.phase === "waiting") return this.pairing;
    const token = await this.tokens.read();
    if (!token) return this.pairing.phase === "denied" || this.pairing.phase === "failed" ? this.pairing : { phase: "unpaired" };
    return { phase: "paired" };
  }

  async pair(): Promise<PairingState> {
    const reply = await this.send({ type: "pair", name: this.browserName });
    if (reply.type === "pairPending") {
      this.pairingRequest = String(reply.requestId);
      this.pairing = { phase: "waiting", code: String(reply.code) };
      this.schedulePoll();
    } else {
      this.pairing = { phase: "failed", reason: String(reply.error ?? "") };
    }
    return this.pairing;
  }

  async logins(url: string): Promise<LoginsResult> {
    try {
      const reply = await this.authorized({ type: "logins", url });
      const logins = Array.isArray(reply.logins) ? (reply.logins as LoginSummary[]) : [];
      const lookalike = typeof reply.lookalike === "string" ? reply.lookalike : null;
      return { availability: "ready", logins, lookalike };
    } catch (error) {
      if (error instanceof VaultLocked) return { availability: "locked" };
      if (error instanceof NotPaired) return { availability: "unpaired" };
      if (error instanceof Offline) return { availability: "offline" };
      throw error;
    }
  }

  async credentials(url: string, itemId: string): Promise<Credentials> {
    const reply = await this.authorized({ type: "credentials", url, itemId });
    return { username: String(reply.username ?? ""), password: typeof reply.password === "string" ? reply.password : null };
  }

  async totp(url: string, itemId: string): Promise<string> {
    const reply = await this.authorized({ type: "totp", url, itemId });
    return String(reply.code ?? "");
  }

  async save(url: string, username: string, password: string): Promise<void> {
    await this.authorized({ type: "save", url, username, password });
  }

  async passkey(url: string, request: PasskeyRequest): Promise<PasskeyOutcome> {
    const message = request.kind === "passkeyCreate"
      ? {
          type: request.kind,
          rpId: request.rpId,
          userHandle: request.userHandle,
          userName: request.userName,
          challenge: request.challenge,
          algorithms: request.algorithms,
          excludeIds: request.excludeIds,
        }
      : { type: request.kind, rpId: request.rpId, challenge: request.challenge, allowIds: request.allowIds };
    try {
      return outcomeOf(await this.authorized({ ...message, url }, PASSKEY_TIMEOUT_MILLIS));
    } catch (error) {
      if (error instanceof Error && error.message === "EXCLUDED") return { status: "excluded" };
      return { status: "fallback" };
    }
  }

  async showApp(): Promise<void> {
    await this.authorized({ type: "showApp" });
  }

  async theme(): Promise<AppTheme | null> {
    return parseTheme(await this.authorized({ type: "theme" }));
  }

  async forget(): Promise<void> {
    await this.tokens.write(null);
    this.pairing = { phase: "unpaired" };
  }

  private async authorized(message: Record<string, unknown>, timeoutMillis?: number): Promise<Reply> {
    const token = await this.tokens.read();
    if (!token) throw new NotPaired();
    const reply = await this.send({ ...message, token }, timeoutMillis);
    if (reply.type !== "error") {
      this.reportVersion(token);
      return reply;
    }
    if (reply.error === "LOCKED") throw new VaultLocked();
    if (reply.error === "NOT_PAIRED") {
      await this.tokens.write(null);
      throw new NotPaired();
    }
    throw new Error(String(reply.error));
  }

  private reportVersion(token: string): void {
    if (this.versionReported || !this.extensionVersion) return;
    this.versionReported = true;
    this.send({ type: "status", token, version: this.extensionVersion }).catch(() => {
      this.versionReported = false;
    });
  }

  private async send(message: Record<string, unknown>, timeoutMillis?: number): Promise<Reply> {
    try {
      return await this.client.request(message, timeoutMillis);
    } catch (error) {
      if (error instanceof NativeUnavailable) throw new Offline();
      throw error;
    }
  }

  private schedulePoll(): void {
    if (this.pollTimer) clearTimeout(this.pollTimer);
    this.pollTimer = setTimeout(() => void this.poll(), 1_500);
  }

  private async poll(): Promise<void> {
    const requestId = this.pairingRequest;
    if (!requestId) return;
    try {
      const reply = await this.send({ type: "pairStatus", requestId });
      if (reply.type === "pairApproved" && typeof reply.token === "string") {
        await this.tokens.write(reply.token);
        this.pairing = { phase: "paired" };
        this.pairingRequest = null;
      } else if (reply.type === "pairPending") {
        this.schedulePoll();
      } else {
        this.pairing = { phase: "denied" };
        this.pairingRequest = null;
      }
    } catch {
      this.pairing = { phase: "failed", reason: "offline" };
      this.pairingRequest = null;
    }
  }
}
