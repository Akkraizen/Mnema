import { test } from "node:test";
import assert from "node:assert/strict";
import { FOLLOW_UP_TTL_MILLIS, TotpFollowUps, siteOf } from "../src/followUp";

test("the site keeps the registrable part of a host", () => {
  assert.equal(siteOf("accounts.example.test"), "example.test");
  assert.equal(siteOf("login.example.co.uk"), "example.co.uk");
  assert.equal(siteOf("example.test"), "example.test");
  assert.equal(siteOf("192.168.1.10"), "192.168.1.10");
});

test("a sign-in offers its code once on the next page of the same site", () => {
  const followUps = new TotpFollowUps();
  followUps.remember(7, "https://login.example.test/signin", "item-1", 1_000);
  assert.equal(followUps.take(7, "https://other.test/2fa", 2_000), null);
  assert.equal(followUps.take(8, "https://login.example.test/2fa", 2_000), null);
  assert.equal(followUps.take(7, "https://verify.example.test/2fa", 2_000), "item-1");
  assert.equal(followUps.take(7, "https://verify.example.test/2fa", 3_000), null);
});

test("a follow-up expires and can be forgotten", () => {
  const followUps = new TotpFollowUps();
  followUps.remember(1, "https://example.test", "a", 0);
  assert.equal(followUps.take(1, "https://example.test", FOLLOW_UP_TTL_MILLIS + 1), null);
  followUps.remember(2, "https://example.test", "b", 0);
  followUps.forget(2);
  assert.equal(followUps.take(2, "https://example.test", 1), null);
});
