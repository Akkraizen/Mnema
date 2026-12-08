import { test } from "node:test";
import assert from "node:assert/strict";
import { NativeClient, NativeUnavailable, type NativePort } from "../src/native";

class FakePort implements NativePort {
  sent: Record<string, unknown>[] = [];
  private messageListeners: ((message: unknown) => void)[] = [];
  private disconnectListeners: (() => void)[] = [];
  onMessage = { addListener: (listener: (message: unknown) => void) => void this.messageListeners.push(listener) };
  onDisconnect = { addListener: (listener: () => void) => void this.disconnectListeners.push(listener) };

  postMessage(message: object): void {
    this.sent.push(message as Record<string, unknown>);
  }

  disconnect(): void {
    this.disconnectListeners.forEach((listener) => listener());
  }

  reply(message: unknown): void {
    this.messageListeners.forEach((listener) => listener(message));
  }
}

test("replies are matched by id and a lost host rejects pending requests", async () => {
  const ports: FakePort[] = [];
  const client = new NativeClient(() => {
    const port = new FakePort();
    ports.push(port);
    return port;
  }, 1_000);
  const first = client.request({ type: "status" });
  const second = client.request({ type: "logins" });
  const port = ports[0];
  assert.deepEqual(port.sent.map((message) => message.id), ["1", "2"]);
  port.reply({ id: "2", type: "logins", logins: [] });
  port.reply({ id: "1", type: "status", paired: true });
  assert.equal((await first).type, "status");
  assert.equal((await second).type, "logins");
  const third = client.request({ type: "status" });
  port.disconnect();
  await assert.rejects(third, NativeUnavailable);
  void client.request({ type: "status" }).catch(() => undefined);
  assert.equal(ports.length, 2);
});
