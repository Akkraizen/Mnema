import { test } from "node:test";
import assert from "node:assert/strict";
import { createRequest, credentialJson, fromBase64Url, getRequest, isPageMessage, outcomeOf, toBase64Url, PAGE_SOURCE } from "../src/passkeys";

const bytes = (...values: number[]) => new Uint8Array(values);

test("base64url round-trips without padding", () => {
  const encoded = toBase64Url(bytes(0xfb, 0xff, 0x01));
  assert.equal(encoded, "-_8B");
  assert.deepEqual(new Uint8Array(fromBase64Url(encoded)), bytes(0xfb, 0xff, 0x01));
});

test("creation options become a request only when ES256 is accepted on a platform authenticator", () => {
  const options = {
    publicKey: {
      rp: { id: "example.test", name: "Example" },
      user: { id: bytes(1, 2, 3), name: "owner@example.test", displayName: "Owner" },
      challenge: bytes(9, 9, 9, 9),
      pubKeyCredParams: [{ type: "public-key", alg: -8 }, { type: "public-key", alg: -7 }],
      excludeCredentials: [{ type: "public-key", id: bytes(7) }],
    },
  } as unknown as CredentialCreationOptions;
  assert.deepEqual(createRequest(options), {
    kind: "passkeyCreate",
    rpId: "example.test",
    userHandle: "AQID",
    userName: "owner@example.test",
    challenge: "CQkJCQ",
    algorithms: [-8, -7],
    excludeIds: ["Bw"],
  });
  const rsaOnly = { publicKey: { ...options.publicKey, pubKeyCredParams: [{ type: "public-key", alg: -257 }] } } as unknown as CredentialCreationOptions;
  assert.equal(createRequest(rsaOnly), null);
  const roaming = { publicKey: { ...options.publicKey, authenticatorSelection: { authenticatorAttachment: "cross-platform" } } } as unknown as CredentialCreationOptions;
  assert.equal(createRequest(roaming), null);
  assert.equal(createRequest({} as CredentialCreationOptions), null);
});

test("conditional requests are left to the browser", () => {
  const publicKey = { challenge: bytes(1, 2), rpId: "example.test", allowCredentials: [{ type: "public-key", id: bytes(5) }] };
  assert.deepEqual(getRequest({ publicKey } as unknown as CredentialRequestOptions), { kind: "passkeyGet", rpId: "example.test", challenge: "AQI", allowIds: ["BQ"] });
  assert.equal(getRequest({ publicKey, mediation: "conditional" } as unknown as CredentialRequestOptions), null);
});

test("replies map to outcomes and anything unexpected falls back to the browser", () => {
  const asserted = outcomeOf({ type: "passkeyAssertion", credentialId: "Bw", clientDataJSON: "e30", authenticatorData: "AA", signature: "MA", userHandle: "AQID" });
  assert.equal(asserted.status, "asserted");
  assert.deepEqual(outcomeOf({ type: "error", error: "EXCLUDED" }), { status: "excluded" });
  assert.deepEqual(outcomeOf({ type: "error", error: "DECLINED" }), { status: "fallback" });
  assert.deepEqual(outcomeOf({ type: "logins" }), { status: "fallback" });
  if (asserted.status === "asserted") {
    const json = credentialJson(asserted) as { id: string; response: { userHandle: string } };
    assert.equal(json.id, "Bw");
    assert.equal(json.response.userHandle, "AQID");
  }
});

test("only well-formed page messages are relayed", () => {
  assert.ok(isPageMessage({ source: PAGE_SOURCE, id: "1", request: { kind: "passkeyGet", rpId: null, challenge: "AA", allowIds: [] } }));
  assert.ok(!isPageMessage({ source: PAGE_SOURCE, id: "1", request: { kind: "credentials" } }));
  assert.ok(!isPageMessage({ source: "other", id: "1", request: { kind: "passkeyGet" } }));
});
