import type { LoginSummary, PopupRequest, PopupState } from "./messages";
import { Symbols, brandMark, symbol } from "./symbols";
import { PopupVariables, THEME_KEY, parseTheme, themeCss, type AppTheme } from "./theme";
import { ext } from "./platform";

const content = document.getElementById("content") as HTMLElement;
let order = 0;
let shownState = "";

function call<T>(request: PopupRequest): Promise<T> {
  return ext.runtime.sendMessage(request) as Promise<T>;
}

function node<K extends keyof HTMLElementTagNameMap>(tag: K, className: string, text = ""): HTMLElementTagNameMap[K] {
  const created = document.createElement(tag);
  created.className = className;
  created.textContent = text;
  return created;
}

function staggered<T extends HTMLElement>(element: T): T {
  element.style.setProperty("--i", String(order++));
  return element;
}

function note(text: string, className = ""): HTMLElement {
  return staggered(node("div", `note ${className}`.trim(), text));
}

function button(text: string, className: string, onClick: () => void, icon?: string): HTMLButtonElement {
  const created = node("button", className);
  if (icon) created.append(symbol(icon, 18));
  created.append(text);
  created.addEventListener("click", onClick);
  return created;
}

function iconButton(icon: string, label: string, onClick: (target: HTMLButtonElement) => void): HTMLButtonElement {
  const created = node("button", "icon");
  created.title = label;
  created.setAttribute("aria-label", label);
  created.append(symbol(icon));
  created.addEventListener("click", () => onClick(created));
  return created;
}

function lookalikeWarning(imitated: string): string {
  return `Этот сайт похож на ${imitated}, но это другой адрес. Возможно, это подделка: Mnema не подставит и не сохранит здесь пароль.`;
}

function status(icon: string, text: string): HTMLElement {
  const container = staggered(node("div", "status"));
  const badge = node("span", "badge");
  badge.append(symbol(icon, 28));
  container.append(badge, node("div", "", text));
  return container;
}

function row(...children: HTMLElement[]): HTMLElement {
  const created = staggered(node("div", "row"));
  created.append(...children);
  return created;
}

function pairingCode(code: string): HTMLElement {
  const container = node("div", "code");
  [...code].forEach((digit, index) => {
    if (index === Math.floor(code.length / 2)) container.append(node("span", "gap"));
    const cell = node("span", "", digit);
    cell.style.setProperty("--i", String(index));
    container.append(cell);
  });
  return container;
}

function showLoading(): void {
  shownState = "";
  content.replaceChildren(node("div", "spinner"));
}

async function render(): Promise<void> {
  const [tab] = await ext.tabs.query({ active: true, currentWindow: true });
  const tabId = tab?.id ?? -1;
  const url = tab?.url ?? "";
  let state: PopupState;
  try {
    state = await call<PopupState>({ kind: "popupState", tabId, url });
  } catch {
    order = 0;
    shownState = "";
    content.replaceChildren(note("Не удалось связаться с Mnema."));
    return;
  }
  const fingerprint = JSON.stringify(state);
  if (state.pairing.phase === "waiting") setTimeout(() => void render(), 1_500);
  if (fingerprint === shownState) return;
  shownState = fingerprint;
  order = 0;
  content.replaceChildren();
  const pairing = state.pairing;
  if (pairing.phase === "waiting") {
    content.append(note("Подтвердите подключение в окне Mnema. Код должен совпадать:", "strong"), pairingCode(pairing.code), note("Ожидание подтверждения…", "pulse"));
    return;
  }
  if (pairing.phase !== "paired" || state.logins.availability === "unpaired") {
    if (state.logins.availability === "offline") {
      content.append(status(Symbols.cloudOff, "Mnema не запущен или посредник не установлен. См. docs/BROWSER.md."));
      return;
    }
    if (pairing.phase === "denied") content.append(note("Подключение отклонено в Mnema."));
    content.append(status(Symbols.addLink, "Расширение ещё не подключено к Mnema."));
    content.append(row(button("Подключить", "primary", async () => {
      showLoading();
      await call({ kind: "pair" });
      void render();
    }, Symbols.addLink)));
    return;
  }
  if (state.pendingSave) {
    const save = state.pendingSave;
    content.append(note(save.update ? `Обновить пароль для ${save.username || save.host}?` : `Сохранить логин для ${save.host}?`, "strong"));
    content.append(row(
      button("Не сейчас", "", async () => {
        await call({ kind: "dismissSave", tabId });
        void render();
      }),
      button(save.update ? "Обновить" : "Сохранить", "primary", async () => {
        await call({ kind: "confirmSave", tabId });
        void render();
      }, Symbols.save),
    ));
  }
  const logins = state.logins;
  if (logins.availability === "locked") {
    content.append(status(Symbols.lock, "Хранилище Mnema заблокировано."));
    content.append(row(button("Открыть Mnema", "primary", () => void call({ kind: "showApp" }), Symbols.lockOpen)));
  } else if (logins.availability === "offline") {
    content.append(status(Symbols.cloudOff, "Mnema не запущен."));
  } else if (logins.availability === "ready") {
    if (logins.lookalike !== null) {
      const warning = status(Symbols.warning, lookalikeWarning(logins.lookalike));
      warning.classList.add("danger");
      content.append(warning);
    } else if (logins.logins.length === 0) {
      content.append(status(Symbols.key, "Для этого сайта логинов нет."));
    } else {
      const card = staggered(node("div", "list"));
      logins.logins.forEach((login: LoginSummary) => card.append(loginRow(login, tabId, url)));
      content.append(card);
    }
  }
  const footer = node("div", "footer");
  footer.append(row(button("Отключить расширение", "quiet", async () => {
    await call({ kind: "forget" });
    applyTheme(null);
    void render();
  }, Symbols.linkOff)));
  content.append(footer);
}

function loginRow(login: LoginSummary, tabId: number, url: string): HTMLElement {
  const container = node("div", "login");
  const avatar = node("span", "avatar");
  avatar.append(symbol(Symbols.key));
  const text = node("div", "text");
  const subtitle = node("div", "sub", login.username || "без имени пользователя");
  text.append(node("div", "title", login.title), subtitle);
  container.append(avatar, text);
  if (login.hasTotp) {
    container.append(iconButton(Symbols.pin, "Скопировать одноразовый код", async (target) => {
      const code = await call<string>({ kind: "popupTotp", url, itemId: login.id });
      await navigator.clipboard.writeText(code);
      subtitle.textContent = "Код скопирован";
      subtitle.classList.add("done");
      target.replaceChildren(symbol(Symbols.checkCircle));
      target.classList.add("done");
    }));
  }
  container.append(button("Заполнить", "primary", async () => {
    await call({ kind: "popupFill", tabId, url, itemId: login.id });
    window.close();
  }));
  return container;
}

const themeStyle = document.createElement("style");
document.head.append(themeStyle);

function applyTheme(theme: AppTheme | null): void {
  themeStyle.textContent = theme ? themeCss(theme, ":root", PopupVariables) : "";
}

async function loadTheme(): Promise<void> {
  const stored = await ext.storage.local.get(THEME_KEY).catch(() => ({} as Record<string, unknown>));
  applyTheme(parseTheme(stored[THEME_KEY]));
  applyTheme(await call<AppTheme | null>({ kind: "theme" }).catch(() => parseTheme(stored[THEME_KEY])));
}

document.querySelector("header")?.prepend(brandMark(28));
void loadTheme();
showLoading();
void render();
