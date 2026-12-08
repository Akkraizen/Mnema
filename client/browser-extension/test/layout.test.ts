import { test } from "node:test";
import assert from "node:assert/strict";
import { BADGE_SIZE, badgeBox, nextIndex, panelPlacement } from "../src/layout";

test("the panel opens below a field and never runs past the bottom of the window", () => {
  assert.deepEqual(panelPlacement({ top: 100, bottom: 130 }, 800), { top: 136, bottom: null, maxHeight: 800 - 136 - 8 });
});

test("the panel opens above a field near the bottom of the window", () => {
  assert.deepEqual(panelPlacement({ top: 700, bottom: 730 }, 800), { top: null, bottom: 800 - 700 + 6, maxHeight: 700 - 6 - 8 });
});

test("the panel stays below a field when there is more room below than above", () => {
  const placement = panelPlacement({ top: 60, bottom: 600 }, 800);
  assert.equal(placement.bottom, null);
  assert.equal(placement.maxHeight, 800 - 606 - 8);
});

test("the corner panel fits the window height", () => {
  assert.deepEqual(panelPlacement(null, 500), { top: 16, bottom: null, maxHeight: 468 });
});

test("the badge sits inside the right end of a field and skips tiny fields", () => {
  const box = badgeBox({ left: 100, top: 50, width: 200, height: 40 });
  assert.deepEqual(box, { left: 100 + 200 - BADGE_SIZE - 6, top: 50 + (40 - BADGE_SIZE) / 2, width: BADGE_SIZE, height: BADGE_SIZE });
  assert.equal(badgeBox({ left: 0, top: 0, width: 60, height: 40 }), null);
  assert.equal(badgeBox({ left: 0, top: 0, width: 200, height: 12 }), null);
});

test("arrow keys wrap around the entries", () => {
  assert.equal(nextIndex(-1, 1, 3), 0);
  assert.equal(nextIndex(-1, -1, 3), 2);
  assert.equal(nextIndex(2, 1, 3), 0);
  assert.equal(nextIndex(0, -1, 3), 2);
  assert.equal(nextIndex(0, 1, 0), -1);
});
