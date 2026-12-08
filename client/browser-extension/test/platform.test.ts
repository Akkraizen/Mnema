import { strict as assert } from "node:assert";
import { test } from "node:test";
import { browserName, respondWith } from "../src/platform";

test("the browser name comes from the extension API and the user agent", () => {
  assert.equal(browserName("Mozilla/5.0 Firefox/128.0", true), "Firefox");
  assert.equal(browserName("Mozilla/5.0 Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0", false), "Edge");
  assert.equal(browserName("Mozilla/5.0 Chrome/131.0.0.0 Safari/537.36", false), "Chrome");
});

test("asynchronous replies keep the channel open and answer once", async () => {
  const replies: unknown[] = [];
  assert.equal(respondWith(Promise.resolve({ ok: 1 }), (reply) => replies.push(reply)), true);
  assert.equal(respondWith(Promise.reject(new Error("boom")), (reply) => replies.push(reply)), true);
  await new Promise((resolve) => setTimeout(resolve, 0));
  assert.deepEqual(replies, [{ ok: 1 }, undefined]);
});
