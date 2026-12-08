import { test } from "node:test";
import assert from "node:assert/strict";
import { filterLogins } from "../src/loginFilter";
import type { LoginSummary } from "../src/messages";

const login = (id: string, title: string, username: string): LoginSummary => ({ id, title, username, hasTotp: false });

const logins = [
  login("1", "work.box@gmail.com", "work.box@gmail.com"),
  login("2", "Личная почта", "anna.test@gmail.com"),
  login("3", "Google Ads", "ads-owner@corp.example"),
];

test("an empty query keeps every login in its order", () => {
  assert.deepEqual(filterLogins(logins, "  "), logins);
});

test("the query narrows the list by username and title, ignoring case", () => {
  assert.deepEqual(filterLogins(logins, "ANNA").map((item) => item.id), ["2"]);
  assert.deepEqual(filterLogins(logins, "личная").map((item) => item.id), ["2"]);
  assert.deepEqual(filterLogins(logins, "nobody"), []);
});

test("every word must match, in any order", () => {
  assert.deepEqual(filterLogins(logins, "ads corp").map((item) => item.id), ["3"]);
  assert.deepEqual(filterLogins(logins, "gmail work").map((item) => item.id), ["1"]);
});

test("logins that start with the query come first", () => {
  assert.deepEqual(filterLogins(logins, "a").map((item) => item.id), ["2", "3", "1"]);
});
