export const PAGE_SOURCE = "mnema-passkey-page";
export const RELAY_SOURCE = "mnema-passkey-relay";
export const ES256 = -7;

export interface PasskeyCreateRequest {
  kind: "passkeyCreate";
  rpId: string | null;
  userHandle: string;
  userName: string;
  challenge: string;
  algorithms: number[];
  excludeIds: string[];
}

export interface PasskeyGetRequest {
  kind: "passkeyGet";
  rpId: string | null;
  challenge: string;
  allowIds: string[];
}

export type PasskeyRequest = PasskeyCreateRequest | PasskeyGetRequest;

export interface CreatedPasskey {
  status: "created";
  credentialId: string;
  clientDataJSON: string;
  attestationObject: string;
  authenticatorData: string;
  publicKey: string;
  algorithm: number;
}

export interface PasskeyAssertion {
  status: "asserted";
  credentialId: string;
  clientDataJSON: string;
  authenticatorData: string;
  signature: string;
  userHandle: string;
}

export type PasskeyOutcome = CreatedPasskey | PasskeyAssertion | { status: "pending" } | { status: "fallback" } | { status: "excluded" };

export interface PageMessage {
  source: typeof PAGE_SOURCE;
  id: string;
  request: PasskeyRequest;
}

export interface RelayMessage {
  source: typeof RELAY_SOURCE;
  id: string;
  outcome: PasskeyOutcome;
}

export function toBase64Url(source: BufferSource): string {
  const bytes = source instanceof ArrayBuffer ? new Uint8Array(source) : new Uint8Array(source.buffer, source.byteOffset, source.byteLength);
  let binary = "";
  bytes.forEach((byte) => (binary += String.fromCharCode(byte)));
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export function fromBase64Url(text: string): ArrayBuffer {
  const padded = text.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(text.length / 4) * 4, "=");
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let index = 0; index < binary.length; index++) bytes[index] = binary.charCodeAt(index);
  return bytes.buffer;
}

export function createRequest(options: CredentialCreationOptions | undefined): PasskeyCreateRequest | null {
  const publicKey = options?.publicKey;
  if (!publicKey) return null;
  if (publicKey.authenticatorSelection?.authenticatorAttachment === "cross-platform") return null;
  const algorithms = publicKey.pubKeyCredParams.filter((parameter) => parameter.type === "public-key").map((parameter) => parameter.alg);
  if (!algorithms.includes(ES256)) return null;
  return {
    kind: "passkeyCreate",
    rpId: publicKey.rp.id ?? null,
    userHandle: toBase64Url(publicKey.user.id),
    userName: publicKey.user.name || publicKey.user.displayName || "",
    challenge: toBase64Url(publicKey.challenge),
    algorithms,
    excludeIds: (publicKey.excludeCredentials ?? []).map((credential) => toBase64Url(credential.id)),
  };
}

export function getRequest(options: CredentialRequestOptions | undefined): PasskeyGetRequest | null {
  const publicKey = options?.publicKey;
  if (!publicKey || options?.mediation === "conditional") return null;
  return {
    kind: "passkeyGet",
    rpId: publicKey.rpId ?? null,
    challenge: toBase64Url(publicKey.challenge),
    allowIds: (publicKey.allowCredentials ?? []).map((credential) => toBase64Url(credential.id)),
  };
}

export function outcomeOf(reply: Record<string, unknown>): PasskeyOutcome {
  const text = (key: string): string => (typeof reply[key] === "string" ? (reply[key] as string) : "");
  if (reply.type === "passkeyCreated") {
    return {
      status: "created",
      credentialId: text("credentialId"),
      clientDataJSON: text("clientDataJSON"),
      attestationObject: text("attestationObject"),
      authenticatorData: text("authenticatorData"),
      publicKey: text("publicKey"),
      algorithm: typeof reply.algorithm === "number" ? reply.algorithm : ES256,
    };
  }
  if (reply.type === "passkeyAssertion") {
    return {
      status: "asserted",
      credentialId: text("credentialId"),
      clientDataJSON: text("clientDataJSON"),
      authenticatorData: text("authenticatorData"),
      signature: text("signature"),
      userHandle: text("userHandle"),
    };
  }
  if (reply.type === "error" && reply.error === "EXCLUDED") return { status: "excluded" };
  return { status: "fallback" };
}

export function isPageMessage(data: unknown): data is PageMessage {
  if (typeof data !== "object" || data === null) return false;
  const message = data as Partial<PageMessage>;
  const kind = message.request?.kind;
  return message.source === PAGE_SOURCE && typeof message.id === "string" && (kind === "passkeyCreate" || kind === "passkeyGet");
}

export function isRelayMessage(data: unknown, id: string): data is RelayMessage {
  if (typeof data !== "object" || data === null) return false;
  const message = data as Partial<RelayMessage>;
  return message.source === RELAY_SOURCE && message.id === id && typeof message.outcome === "object" && message.outcome !== null;
}

export function credentialJson(outcome: CreatedPasskey | PasskeyAssertion): Record<string, unknown> {
  const base = { id: outcome.credentialId, rawId: outcome.credentialId, type: "public-key", authenticatorAttachment: "platform", clientExtensionResults: {} };
  if (outcome.status === "created") {
    return {
      ...base,
      response: {
        clientDataJSON: outcome.clientDataJSON,
        attestationObject: outcome.attestationObject,
        authenticatorData: outcome.authenticatorData,
        publicKey: outcome.publicKey,
        publicKeyAlgorithm: outcome.algorithm,
        transports: ["internal"],
      },
    };
  }
  return {
    ...base,
    response: {
      clientDataJSON: outcome.clientDataJSON,
      authenticatorData: outcome.authenticatorData,
      signature: outcome.signature,
      userHandle: outcome.userHandle,
    },
  };
}
