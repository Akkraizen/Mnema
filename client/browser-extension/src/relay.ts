import { RELAY_SOURCE, isPageMessage, type PasskeyOutcome } from "./passkeys";
import { ext } from "./platform";

function answer(id: string, outcome: PasskeyOutcome): void {
  window.postMessage({ source: RELAY_SOURCE, id, outcome }, "*");
}

window.addEventListener("message", (event) => {
  if (event.source !== window || !isPageMessage(event.data)) return;
  const { id, request } = event.data;
  answer(id, { status: "pending" });
  (ext.runtime.sendMessage(request) as Promise<PasskeyOutcome | undefined>)
    .then((outcome) => answer(id, outcome ?? { status: "fallback" }), () => answer(id, { status: "fallback" }));
});
