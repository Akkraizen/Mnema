import { hostOf } from "./fields";

export const FOLLOW_UP_TTL_MILLIS = 3 * 60_000;

interface FollowUp {
  site: string;
  itemId: string;
  createdAt: number;
}

export function siteOf(host: string): string {
  const labels = host.toLowerCase().split(".").filter((label) => label.length > 0);
  if (labels.length <= 2 || /^\d+$/.test(labels[labels.length - 1])) return labels.join(".");
  const secondLevel = labels[labels.length - 2];
  const keep = secondLevel.length <= 3 && labels.length >= 3 ? 3 : 2;
  return labels.slice(-keep).join(".");
}

export class TotpFollowUps {
  private readonly byTab = new Map<number, FollowUp>();

  remember(tabId: number, url: string, itemId: string, now: number): void {
    const host = hostOf(url);
    if (!host) return;
    this.byTab.set(tabId, { site: siteOf(host), itemId, createdAt: now });
  }

  take(tabId: number, url: string, now: number): string | null {
    const followUp = this.byTab.get(tabId);
    const host = hostOf(url);
    if (!followUp || !host) return null;
    if (now - followUp.createdAt > FOLLOW_UP_TTL_MILLIS) {
      this.byTab.delete(tabId);
      return null;
    }
    if (siteOf(host) !== followUp.site) return null;
    this.byTab.delete(tabId);
    return followUp.itemId;
  }

  forget(tabId: number): void {
    this.byTab.delete(tabId);
  }
}
