export interface NativePort {
  postMessage(message: object): void;
  onMessage: { addListener(listener: (message: unknown) => void): void };
  onDisconnect: { addListener(listener: () => void): void };
  disconnect(): void;
}

export type Reply = Record<string, unknown> & { type: string };

export class NativeUnavailable extends Error {}

export class NativeClient {
  private port: NativePort | null = null;
  private counter = 0;
  private readonly waiting = new Map<string, { resolve: (reply: Reply) => void; reject: (error: Error) => void }>();

  constructor(private readonly connect: () => NativePort, private readonly timeoutMillis = 10_000) {}

  request(message: Record<string, unknown>, timeoutMillis = this.timeoutMillis): Promise<Reply> {
    const port = this.ensurePort();
    const id = String(++this.counter);
    return new Promise<Reply>((resolve, reject) => {
      const timer = setTimeout(() => {
        this.waiting.delete(id);
        reject(new NativeUnavailable("timeout"));
      }, timeoutMillis);
      this.waiting.set(id, {
        resolve: (reply) => {
          clearTimeout(timer);
          resolve(reply);
        },
        reject: (error) => {
          clearTimeout(timer);
          reject(error);
        },
      });
      try {
        port.postMessage({ ...message, id });
      } catch {
        this.waiting.delete(id);
        clearTimeout(timer);
        reject(new NativeUnavailable("send"));
      }
    });
  }

  private ensurePort(): NativePort {
    if (this.port) return this.port;
    const port = this.connect();
    port.onMessage.addListener((message) => this.receive(message));
    port.onDisconnect.addListener(() => {
      if (this.port === port) this.port = null;
      const pending = [...this.waiting.values()];
      this.waiting.clear();
      pending.forEach((entry) => entry.reject(new NativeUnavailable("disconnected")));
    });
    this.port = port;
    return port;
  }

  private receive(message: unknown): void {
    if (typeof message !== "object" || message === null) return;
    const reply = message as Reply;
    const id = typeof reply.id === "string" ? reply.id : "";
    const entry = this.waiting.get(id);
    if (!entry) return;
    this.waiting.delete(id);
    entry.resolve(reply);
  }
}
