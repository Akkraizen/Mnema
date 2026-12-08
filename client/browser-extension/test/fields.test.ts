import { test } from "node:test";
import assert from "node:assert/strict";
import { classify, hostOf, submittedLogin, type FieldAttributes } from "../src/fields";

function field(overrides: Partial<FieldAttributes>): FieldAttributes {
  return { type: "text", name: "", id: "", autocomplete: "", placeholder: "", label: "", inputMode: "", maxLength: -1, ...overrides };
}

test("fields are classified", () => {
  assert.equal(classify(field({ type: "password" })), "password");
  assert.equal(classify(field({ type: "email" })), "username");
  assert.equal(classify(field({ autocomplete: "username" })), "username");
  assert.equal(classify(field({ name: "login" })), "username");
  assert.equal(classify(field({ placeholder: "Логин или почта" })), "username");
  assert.equal(classify(field({ autocomplete: "one-time-code" })), "otp");
  assert.equal(classify(field({ name: "totp", maxLength: 6 })), "otp");
  assert.equal(classify(field({ name: "q", placeholder: "Search" })), "other");
  assert.equal(classify(field({ type: "checkbox", name: "remember-login" })), "other");
});

test("the submitted login takes the new password of a change form", () => {
  assert.deepEqual(
    submittedLogin([
      { kind: "username", value: " nick " },
      { kind: "password", value: "old" },
      { kind: "password", value: "new" },
    ]),
    { username: "nick", password: "new" },
  );
  assert.equal(submittedLogin([{ kind: "username", value: "nick" }]), null);
});

test("hosts come only from web addresses", () => {
  assert.equal(hostOf("https://Mail.Example.test/inbox"), "mail.example.test");
  assert.equal(hostOf("about:blank"), null);
  assert.equal(hostOf("not a url"), null);
});
