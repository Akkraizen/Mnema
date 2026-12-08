import {
  PAGE_SOURCE,
  createRequest,
  credentialJson,
  fromBase64Url,
  getRequest,
  isRelayMessage,
  type CreatedPasskey,
  type PasskeyAssertion,
  type PasskeyOutcome,
  type PasskeyRequest,
} from "./passkeys";

const RELAY_ANSWER_MILLIS = 1_500;
const APPROVAL_MILLIS = 130_000;

function ask(request: PasskeyRequest): Promise<PasskeyOutcome> {
  const id = crypto.randomUUID();
  return new Promise((resolve) => {
    let answered = false;
    const finish = (outcome: PasskeyOutcome) => {
      window.removeEventListener("message", listener);
      clearTimeout(silence);
      clearTimeout(deadline);
      resolve(outcome);
    };
    const listener = (event: MessageEvent) => {
      if (event.source !== window || !isRelayMessage(event.data, id)) return;
      if (event.data.outcome.status === "pending") {
        answered = true;
        return;
      }
      finish(event.data.outcome);
    };
    const silence = setTimeout(() => {
      if (!answered) finish({ status: "fallback" });
    }, RELAY_ANSWER_MILLIS);
    const deadline = setTimeout(() => finish({ status: "fallback" }), APPROVAL_MILLIS);
    window.addEventListener("message", listener);
    window.postMessage({ source: PAGE_SOURCE, id, request }, "*");
  });
}

function adopt<T extends object>(target: T, prototype: object | undefined): T {
  if (prototype) Object.setPrototypeOf(target, prototype);
  return target;
}

function credential(outcome: CreatedPasskey | PasskeyAssertion): Credential {
  const json = credentialJson(outcome);
  const response = outcome.status === "created"
    ? adopt({
        clientDataJSON: fromBase64Url(outcome.clientDataJSON),
        attestationObject: fromBase64Url(outcome.attestationObject),
        getAuthenticatorData: () => fromBase64Url(outcome.authenticatorData),
        getPublicKey: () => fromBase64Url(outcome.publicKey),
        getPublicKeyAlgorithm: () => outcome.algorithm,
        getTransports: () => ["internal"],
      }, globalThis.AuthenticatorAttestationResponse?.prototype)
    : adopt({
        clientDataJSON: fromBase64Url(outcome.clientDataJSON),
        authenticatorData: fromBase64Url(outcome.authenticatorData),
        signature: fromBase64Url(outcome.signature),
        userHandle: outcome.userHandle ? fromBase64Url(outcome.userHandle) : null,
      }, globalThis.AuthenticatorAssertionResponse?.prototype);
  return adopt({
    id: outcome.credentialId,
    rawId: fromBase64Url(outcome.credentialId),
    type: "public-key",
    authenticatorAttachment: "platform",
    response,
    getClientExtensionResults: () => ({}),
    toJSON: () => json,
  }, globalThis.PublicKeyCredential?.prototype) as unknown as Credential;
}

function settle(outcome: PasskeyOutcome, fallback: () => Promise<Credential | null>): Promise<Credential | null> {
  if (outcome.status === "created" || outcome.status === "asserted") return Promise.resolve(credential(outcome));
  if (outcome.status === "excluded") return Promise.reject(new DOMException("The authenticator already holds a credential for this account.", "InvalidStateError"));
  return fallback();
}

const container = navigator.credentials;

if (container && typeof globalThis.PublicKeyCredential !== "undefined") {
  const originalCreate = container.create.bind(container);
  const originalGet = container.get.bind(container);
  container.create = async (options?: CredentialCreationOptions) => {
    const request = options?.signal?.aborted ? null : createRequest(options);
    if (!request) return originalCreate(options);
    return settle(await ask(request), () => originalCreate(options));
  };
  container.get = async (options?: CredentialRequestOptions) => {
    const request = options?.signal?.aborted ? null : getRequest(options);
    if (!request) return originalGet(options);
    return settle(await ask(request), () => originalGet(options));
  };
}
