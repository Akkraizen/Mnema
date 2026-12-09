import { classify, submittedLogin, type FieldAttributes, type FieldKind } from "./fields";
import type { ContentRequest, Credentials, LoginSummary, LoginsResult, PendingSave, TabCommand } from "./messages";
import { Symbols, brandMark, symbol } from "./symbols";
import { PanelVariables, THEME_KEY, parseTheme, themeCss, type AppTheme } from "./theme";
import { ext } from "./platform";
import { BADGE_SIZE, badgeBox, nextIndex, panelPlacement } from "./layout";
import { filterLogins } from "./loginFilter";

const STYLE = `
:host { all: initial; }
.panel { --bg: #f2ecf4; --head: transparent; --text: #1d1b21; --muted: #65606a; --primary: #6f44be; --on-primary: #ffffff;
  --tonal: #eadef8; --on-tonal: #1e182a; --hover: #f1e9f5; --segment: #fef7ff; --outline: #e8e0ec; --danger: #ba1a1a; --ease: cubic-bezier(.05, .7, .1, 1);
  --spring: cubic-bezier(.34, 1.56, .64, 1);
  position: fixed; z-index: 2147483647; min-width: 250px; max-width: 360px; background: var(--bg); color: var(--text);
  border: 0; border-radius: 24px; box-shadow: 0 12px 32px rgba(29, 22, 42, .22), 0 2px 6px rgba(0, 0, 0, .08);
  font: 14px/1.4 system-ui, "Segoe UI", sans-serif; display: flex; flex-direction: column; overflow: hidden; transform-origin: top left;
  animation: open .26s var(--ease) both; }
.body { flex: 1 1 auto; min-height: 0; margin: 0 6px 8px 0; padding-bottom: 6px; overflow-x: hidden; overflow-y: auto; overscroll-behavior: contain;
  scrollbar-width: thin; scrollbar-color: var(--outline) transparent; }
.panel.above { transform-origin: bottom left; }
.panel.corner { transform-origin: top right; animation-name: slide; }
.panel.closing { animation: close .12s ease-in both; }
.panel.settled button.entry { animation: none; }
@media (prefers-color-scheme: dark) {
  .panel { --bg: #211f25; --head: transparent; --text: #e7e0e9; --muted: #b6afbb; --primary: #d3bcfd; --on-primary: #362b4a;
    --tonal: #4b4358; --on-tonal: #eadef8; --hover: #36333a; --segment: #1d1b21; --outline: #36333a; --danger: #ffb4ab; }
}
.head { display: flex; align-items: center; gap: 8px; padding: 8px 12px; font-size: 12px; color: var(--primary); font-weight: 600;
  letter-spacing: .3px; background: var(--bg); flex: none; }
.head svg { flex: none; }
button.entry { display: flex; align-items: center; gap: 12px; width: calc(100% - 6px); margin: 2px 0 0 6px; border-radius: 16px; text-align: left; padding: 8px 10px; border: 0;
  background: var(--segment); color: inherit; font: inherit; cursor: pointer; transition: background-color .12s ease, border-radius .2s var(--spring);
  animation: rise .3s var(--ease) both; animation-delay: calc(var(--i, 0) * 35ms); }
button.entry:hover, button.entry:focus-visible { background: var(--hover); outline: none; }
button.entry.active { background: var(--hover); box-shadow: inset 0 0 0 2px var(--primary); }
button.entry:active { background: var(--tonal); border-radius: 8px; }
.avatar { flex: none; display: inline-flex; align-items: center; justify-content: center; width: 36px; height: 36px; border-radius: 38% 62% 45% 55% / 50% 40% 60% 50%;
  background: color-mix(in srgb, var(--primary) 18%, transparent); color: var(--primary); font-weight: 600; }
.text { min-width: 0; }
.title { display: block; font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.sub { display: block; font-size: 12px; color: var(--muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.note { padding: 10px 12px; animation: rise .3s var(--ease) both; }
.note.danger { color: var(--danger); font-weight: 500; }
.actions { display: flex; gap: 8px; padding: 0 12px 4px; justify-content: flex-end; animation: rise .3s var(--ease) .05s both; }
.actions button { display: inline-flex; align-items: center; gap: 6px; border: 0; border-radius: 999px; padding: 8px 16px; font: inherit; font-weight: 500; cursor: pointer;
  background: var(--tonal); color: var(--on-tonal); transition: border-radius .2s var(--spring), filter .15s ease; }
.actions button:hover { filter: brightness(1.06); }
.actions button:active { border-radius: 10px; }
.actions button.primary { background: var(--primary); color: var(--on-primary); }
@keyframes open { from { opacity: 0; transform: translateY(-6px) scale(.96); } to { opacity: 1; transform: none; } }
@keyframes slide { from { opacity: 0; transform: translateX(24px); } to { opacity: 1; transform: none; } }
@keyframes close { to { opacity: 0; transform: translateY(-4px) scale(.98); } }
@keyframes rise { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: none; } }
@media (prefers-reduced-motion: reduce) {
  .panel, .panel *, .panel.closing { animation-duration: 1ms !important; animation-delay: 0ms !important; transition-duration: 1ms !important; }
}
`;

const BADGE_STYLE = `
:host { all: initial; }
button { position: fixed; z-index: 2147483646; display: inline-flex; align-items: center; justify-content: center; width: ${BADGE_SIZE}px; height: ${BADGE_SIZE}px;
  padding: 0; border: 0; border-radius: 50%; background: transparent; cursor: pointer; opacity: .85;
  transition: opacity .12s ease, transform .2s cubic-bezier(.34, 1.56, .64, 1); }
button:hover, button:focus-visible { opacity: 1; transform: scale(1.12); outline: 2px solid #6f44be; outline-offset: 1px; }
@media (prefers-reduced-motion: reduce) { button { transition-duration: 1ms; } }
`;

function send<T>(request: ContentRequest): Promise<T> {
  return ext.runtime.sendMessage(request) as Promise<T>;
}

function attributes(input: HTMLInputElement): FieldAttributes {
  const label = input.labels?.[0]?.textContent ?? input.getAttribute("aria-label") ?? "";
  return {
    type: input.type,
    name: input.name,
    id: input.id,
    autocomplete: input.getAttribute("autocomplete") ?? "",
    placeholder: input.placeholder,
    label,
    inputMode: input.inputMode,
    maxLength: input.maxLength,
  };
}

function kindOf(element: EventTarget | null): FieldKind {
  if (!(element instanceof HTMLInputElement) || element.disabled || element.readOnly) return "other";
  return classify(attributes(element));
}

function scopeOf(input: HTMLInputElement): ParentNode {
  return input.form ?? input.closest("form, [role=form], dialog") ?? document;
}

function inputsIn(scope: ParentNode): HTMLInputElement[] {
  return [...scope.querySelectorAll("input")].filter((input) => input.offsetParent !== null || input === document.activeElement);
}

function setValue(input: HTMLInputElement, value: string): void {
  const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value")?.set;
  input.focus();
  if (setter) setter.call(input, value);
  else input.value = value;
  input.dispatchEvent(new Event("input", { bubbles: true }));
  input.dispatchEvent(new Event("change", { bubbles: true }));
}

function fill(anchor: HTMLInputElement | null, credentials: Credentials): void {
  closePanel();
  const scope = anchor ? scopeOf(anchor) : document;
  const inputs = inputsIn(scope);
  const username = inputs.find((input) => kindOf(input) === "username");
  const password = inputs.find((input) => kindOf(input) === "password");
  if (username && credentials.username) setValue(username, credentials.username);
  if (password && credentials.password !== null) setValue(password, credentials.password);
}

const CLOSE_MILLIS = 120;
const SCAN_DELAY_MILLIS = 400;

let theme: AppTheme | null = null;
let themeLoaded = false;

async function refreshTheme(): Promise<void> {
  if (themeLoaded) return;
  themeLoaded = true;
  const stored = await ext.storage.local.get(THEME_KEY).catch(() => ({} as Record<string, unknown>));
  theme = parseTheme(stored[THEME_KEY]);
  theme = await send<AppTheme | null>({ kind: "theme" }).catch(() => theme);
}

class Panel {
  private host: HTMLElement | null = null;
  private root: ShadowRoot | null = null;
  private entries: HTMLButtonElement[] = [];
  private highlighted = -1;

  get open(): boolean {
    return this.host !== null;
  }

  move(delta: number): boolean {
    if (this.entries.length === 0) return false;
    this.entries[this.highlighted]?.classList.remove("active");
    this.entries[this.highlighted]?.setAttribute("aria-selected", "false");
    this.highlighted = nextIndex(this.highlighted, delta, this.entries.length);
    const current = this.entries[this.highlighted];
    if (!current) return false;
    current.classList.add("active");
    current.setAttribute("aria-selected", "true");
    current.scrollIntoView({ block: "nearest" });
    return true;
  }

  activate(): boolean {
    const current = this.entries[this.highlighted];
    if (!current) return false;
    current.click();
    return true;
  }

  show(anchor: DOMRect | null, build: (panel: HTMLElement) => void): void {
    this.hide();
    const host = document.createElement("mnema-panel");
    const root = host.attachShadow({ mode: "closed" });
    const style = document.createElement("style");
    style.textContent = STYLE;
    const panel = document.createElement("div");
    panel.className = "panel";
    const placement = panelPlacement(anchor, window.innerHeight);
    if (placement.top !== null) panel.style.top = `${placement.top}px`;
    if (placement.bottom !== null) {
      panel.style.bottom = `${placement.bottom}px`;
      panel.classList.add("above");
    }
    panel.style.maxHeight = `${placement.maxHeight}px`;
    if (anchor) {
      panel.style.left = `${Math.max(4, Math.min(anchor.left, window.innerWidth - 260))}px`;
    } else {
      panel.classList.add("corner");
      panel.style.right = "16px";
    }
    compose(panel, build);
    this.register(panel);
    const themed = document.createElement("style");
    themed.textContent = theme ? themeCss(theme, ".panel", PanelVariables) : "";
    root.append(style, themed, panel);
    void refreshTheme().then(() => {
      themed.textContent = theme ? themeCss(theme, ".panel", PanelVariables) : "";
    });
    document.documentElement.append(host);
    this.host = host;
    this.root = root;
  }

  refill(build: (panel: HTMLElement) => void): boolean {
    const panel = this.root?.querySelector<HTMLElement>(".panel");
    if (!panel || panel.classList.contains("closing")) return false;
    panel.classList.add("settled");
    compose(panel, build);
    this.register(panel);
    return true;
  }

  private register(panel: HTMLElement): void {
    this.entries = [...panel.querySelectorAll<HTMLButtonElement>("button.entry")];
    this.highlighted = -1;
    if (this.entries.length > 0) panel.setAttribute("role", "listbox");
    else panel.removeAttribute("role");
    this.entries.forEach((entry) => {
      entry.setAttribute("role", "option");
      entry.setAttribute("aria-selected", "false");
    });
  }

  hide(): void {
    const host = this.host;
    const panel = this.root?.querySelector(".panel");
    this.host = null;
    this.root = null;
    this.entries = [];
    this.highlighted = -1;
    if (!host) return;
    if (!panel) return host.remove();
    panel.classList.add("closing");
    setTimeout(() => host.remove(), CLOSE_MILLIS);
  }

  contains(target: EventTarget | null): boolean {
    return target === this.host || (this.root !== null && target instanceof Node && this.root.contains(target));
  }
}

function compose(panel: HTMLElement, build: (panel: HTMLElement) => void): void {
  const body = element("div", "body");
  build(body);
  const head = body.querySelector<HTMLElement>(":scope > .head");
  panel.replaceChildren(...(head ? [head, body] : [body]));
}

function element<K extends keyof HTMLElementTagNameMap>(tag: K, className: string, text = ""): HTMLElementTagNameMap[K] {
  const created = document.createElement(tag);
  created.className = className;
  created.textContent = text;
  return created;
}

function heading(text: string): HTMLElement {
  const head = element("div", "head");
  head.append(brandMark(20), text);
  return head;
}

function entry(title: string, subtitle: string, index: number, icon: string, onClick: () => void): HTMLButtonElement {
  const button = element("button", "entry");
  button.type = "button";
  button.style.setProperty("--i", String(index));
  const text = element("span", "text");
  text.append(element("span", "title", title), element("span", "sub", subtitle));
  const avatar = element("span", "avatar");
  avatar.append(symbol(icon));
  button.append(avatar, text);
  button.addEventListener("mousedown", (event) => event.preventDefault());
  button.addEventListener("click", onClick);
  return button;
}

const panel = new Panel();
let activeInput: HTMLInputElement | null = null;

class FieldBadges {
  private readonly badges = new Map<HTMLInputElement, { host: HTMLElement; button: HTMLButtonElement }>();
  private frame = 0;
  private enabled: Promise<boolean> | null = null;

  constructor(private readonly onPress: (input: HTMLInputElement) => void) {}

  async scan(): Promise<void> {
    const fields = inputsIn(document).filter((input) => !this.badges.has(input) && kindOf(input) !== "other");
    if (fields.length === 0) return this.schedule();
    this.enabled ??= send<LoginsResult>({ kind: "logins" }).then((result) => result.availability === "ready" || result.availability === "locked").catch(() => false);
    if (!(await this.enabled)) return;
    fields.filter((input) => !this.badges.has(input)).forEach((input) => this.attach(input));
    this.schedule();
  }

  schedule(): void {
    if (this.frame !== 0 || this.badges.size === 0) return;
    this.frame = requestAnimationFrame(() => {
      this.frame = 0;
      this.place();
    });
  }

  contains(target: EventTarget | null): boolean {
    return target instanceof Element && target.localName === "mnema-badge";
  }

  private attach(input: HTMLInputElement): void {
    const host = document.createElement("mnema-badge");
    const root = host.attachShadow({ mode: "closed" });
    const style = document.createElement("style");
    style.textContent = BADGE_STYLE;
    const button = document.createElement("button");
    button.type = "button";
    button.tabIndex = -1;
    button.title = "Mnema";
    button.setAttribute("aria-label", "Заполнить из Mnema");
    button.append(brandMark(BADGE_SIZE - 4));
    button.addEventListener("mousedown", (event) => {
      event.preventDefault();
      event.stopPropagation();
    });
    button.addEventListener("click", (event) => {
      event.preventDefault();
      event.stopPropagation();
      this.onPress(input);
    });
    root.append(style, button);
    document.documentElement.append(host);
    this.badges.set(input, { host, button });
  }

  private place(): void {
    for (const [input, badge] of this.badges) {
      if (!input.isConnected) {
        badge.host.remove();
        this.badges.delete(input);
        continue;
      }
      const box = input.offsetParent === null ? null : badgeBox(input.getBoundingClientRect());
      if (!box || box.top + box.height < 0 || box.top > window.innerHeight) {
        badge.button.style.display = "none";
        continue;
      }
      badge.button.style.display = "";
      badge.button.style.left = `${box.left}px`;
      badge.button.style.top = `${box.top}px`;
    }
  }
}

const badges = new FieldBadges((input) => {
  if (document.activeElement === input) void onFieldFocus(input, kindOf(input));
  else input.focus();
});

async function onFieldFocus(input: HTMLInputElement, kind: FieldKind): Promise<void> {
  activeInput = input;
  if (kind === "otp") {
    const code = await send<string | null>({ kind: "followUpTotp" }).catch(() => null);
    if (activeInput !== input) return;
    if (code) {
      closePanel();
      setValue(input, code);
      return;
    }
  }
  await suggest(input, kind);
}

function availabilityNote(target: HTMLElement, result: Exclude<LoginsResult, { availability: "ready" }>): void {
  const text = {
    locked: "Хранилище Mnema заблокировано",
    unpaired: "Подключите Mnema в меню расширения",
    offline: "Mnema не запущен",
  }[result.availability];
  target.append(element("div", "note", text));
  if (result.availability === "locked") {
    target.append(entry("Открыть Mnema", "Разблокируйте и снова нажмите на поле", 1, Symbols.lockOpen, () => {
      void send({ kind: "showApp" });
      closePanel();
    }));
  }
}

interface Suggestion {
  input: HTMLInputElement;
  kind: FieldKind;
  logins: LoginSummary[];
}

let suggestion: Suggestion | null = null;

function closePanel(): void {
  suggestion = null;
  panel.hide();
}

function visibleLogins(current: Suggestion): LoginSummary[] {
  return current.kind === "username" ? filterLogins(current.logins, current.input.value) : current.logins;
}

function showSuggestion(current: Suggestion): void {
  const logins = visibleLogins(current);
  if (logins.length === 0) return panel.hide();
  const build = (target: HTMLElement) => {
    target.append(heading(current.kind === "otp" ? "Mnema · одноразовый код" : "Mnema"));
    logins.forEach((login: LoginSummary, index: number) => {
      target.append(entry(login.title, login.username || "без имени пользователя", index, current.kind === "otp" ? Symbols.pin : Symbols.key, () => void choose(current.input, current.kind, login)));
    });
  };
  if (panel.open && panel.refill(build)) return;
  panel.show(current.input.getBoundingClientRect(), build);
}

async function suggest(input: HTMLInputElement, kind: FieldKind): Promise<void> {
  suggestion = null;
  const result = await send<LoginsResult>({ kind: "logins" }).catch(() => null);
  if (!result || activeInput !== input) return;
  if (result.availability === "ready") {
    if (result.lookalike !== null) {
      const imitated = result.lookalike;
      panel.show(input.getBoundingClientRect(), (target) => {
        target.append(heading("Mnema"));
        target.append(element("div", "note danger", `Сайт похож на ${imitated}, но это другой адрес. Возможно, это подделка: не вводите здесь пароль.`));
      });
      return;
    }
    const logins = kind === "otp" ? result.logins.filter((login) => login.hasTotp) : result.logins;
    if (logins.length === 0) return closePanel();
    suggestion = { input, kind, logins };
    showSuggestion(suggestion);
  } else {
    if (result.availability === "offline") return;
    panel.show(input.getBoundingClientRect(), (target) => {
      target.append(heading("Mnema"));
      availabilityNote(target, result);
    });
  }
}

async function choose(input: HTMLInputElement, kind: FieldKind, login: LoginSummary): Promise<void> {
  closePanel();
  if (kind === "otp") {
    const code = await send<string>({ kind: "totp", itemId: login.id });
    setValue(input, code);
    return;
  }
  fill(input, await send<Credentials>({ kind: "fill", itemId: login.id }));
}

async function fillFirst(): Promise<void> {
  const result = await send<LoginsResult>({ kind: "logins" }).catch(() => null);
  if (result?.availability !== "ready" || result.logins.length === 0) return;
  const anchor = activeInput ?? inputsIn(document).find((input) => kindOf(input) === "password") ?? null;
  fill(anchor, await send<Credentials>({ kind: "fill", itemId: result.logins[0].id }));
}

function captureSubmission(scope: ParentNode): void {
  const inputs = inputsIn(scope).map((input) => ({ kind: kindOf(input), value: input.value }));
  const login = submittedLogin(inputs);
  if (!login) return;
  void send({ kind: "submitted", username: login.username, password: login.password }).then(() => setTimeout(() => void offerSave(), 1_500));
}

async function offerSave(): Promise<void> {
  const save = await send<PendingSave | null>({ kind: "pendingSave" }).catch(() => null);
  if (!save || window.top !== window) return;
  suggestion = null;
  panel.show(null, (target) => {
    target.append(heading("Mnema"));
    const question = save.update ? `Обновить пароль для ${save.username || save.host}?` : `Сохранить логин для ${save.host}?`;
    target.append(element("div", "note", question));
    const actions = element("div", "actions");
    const later = element("button", "", "Не сейчас");
    const confirm = element("button", "primary");
    confirm.append(symbol(Symbols.save, 18), save.update ? "Обновить" : "Сохранить");
    later.addEventListener("click", () => {
      void send({ kind: "dismissSave" });
      closePanel();
    });
    confirm.addEventListener("click", () => {
      void send({ kind: "confirmSave" });
      closePanel();
    });
    actions.append(later, confirm);
    target.append(actions);
  });
}

document.addEventListener("focusin", (event) => {
  if (panel.contains(event.target)) return;
  const kind = kindOf(event.target);
  if (kind === "other") {
    activeInput = null;
    closePanel();
    return;
  }
  void onFieldFocus(event.target as HTMLInputElement, kind);
  void badges.scan();
}, true);

document.addEventListener("mousedown", (event) => {
  if (!panel.contains(event.target) && !badges.contains(event.target) && event.target !== activeInput) closePanel();
}, true);

document.addEventListener("keydown", (event) => {
  if (panel.open && (event.key === "ArrowDown" || event.key === "ArrowUp") && panel.move(event.key === "ArrowDown" ? 1 : -1)) {
    event.preventDefault();
    event.stopPropagation();
    return;
  }
  if (panel.open && event.key === "Enter" && panel.activate()) {
    event.preventDefault();
    event.stopPropagation();
    return;
  }
  if (event.key === "Escape") closePanel();
  if (event.key === "Enter" && kindOf(event.target) === "password") captureSubmission(scopeOf(event.target as HTMLInputElement));
}, true);

document.addEventListener("input", (event) => {
  if (suggestion && event.target === suggestion.input && suggestion.kind === "username") showSuggestion(suggestion);
}, true);

document.addEventListener("submit", (event) => {
  if (event.target instanceof HTMLFormElement) captureSubmission(event.target);
}, true);

document.addEventListener("click", (event) => {
  const button = (event.target as Element | null)?.closest?.("button, input[type=submit]");
  if (!button) return;
  const form = (button as HTMLButtonElement).form ?? button.closest("form");
  if (form && inputsIn(form).some((input) => kindOf(input) === "password")) captureSubmission(form);
}, true);

ext.runtime.onMessage.addListener((message: unknown) => {
  const command = message as TabCommand;
  if (command.kind === "fillWith") fill(activeInput, command.credentials);
  if (command.kind === "fillFirst") void fillFirst();
  return undefined;
});

if (window.top === window) void offerSave();

let scanTimer: ReturnType<typeof setTimeout> | null = null;

function scheduleScan(): void {
  if (scanTimer !== null) return;
  scanTimer = setTimeout(() => {
    scanTimer = null;
    void badges.scan();
  }, SCAN_DELAY_MILLIS);
}


new MutationObserver(scheduleScan).observe(document.documentElement, { childList: true, subtree: true });
window.addEventListener("scroll", () => badges.schedule(), { capture: true, passive: true });
window.addEventListener("resize", () => badges.schedule(), { passive: true });
void badges.scan();

const focused = document.activeElement;
if (focused instanceof HTMLInputElement && kindOf(focused) !== "other") void onFieldFocus(focused, kindOf(focused));
