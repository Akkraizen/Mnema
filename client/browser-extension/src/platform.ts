type ExtensionApi = typeof browser;

const scope = globalThis as unknown as { browser?: ExtensionApi; chrome?: ExtensionApi };

export const ext: ExtensionApi = (scope.browser ?? scope.chrome) as ExtensionApi;

export function browserName(userAgent: string, firefoxApi: boolean): string {
  if (firefoxApi) return "Firefox";
  if (userAgent.includes("Edg/")) return "Edge";
  return "Chrome";
}

export const currentBrowserName = (): string => browserName(navigator.userAgent, scope.browser !== undefined);

export function respondWith(result: Promise<unknown>, sendResponse: (response?: unknown) => void): true {
  result.then(sendResponse, () => sendResponse(undefined));
  return true;
}
