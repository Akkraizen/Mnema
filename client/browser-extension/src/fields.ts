export type FieldKind = "username" | "password" | "otp" | "other";

export interface FieldAttributes {
  type: string;
  name: string;
  id: string;
  autocomplete: string;
  placeholder: string;
  label: string;
  inputMode: string;
  maxLength: number;
}

const usernameWords = ["user", "login", "email", "e-mail", "mail", "account", "логин", "почт", "телефон", "phone"];
const otpWords = ["otp", "totp", "2fa", "mfa", "one-time", "onetime", "verification", "одноразов", "код подтвержд"];
const ignoredWords = ["search", "captcha", "поиск", "promo", "coupon"];

export function classify(field: FieldAttributes): FieldKind {
  const type = field.type.toLowerCase();
  const autocomplete = field.autocomplete.toLowerCase();
  const text = [field.name, field.id, field.placeholder, field.label].join(" ").toLowerCase();
  if (autocomplete.includes("one-time-code")) return "otp";
  if (type === "password") return "password";
  if (!["text", "email", "tel", "number", ""].includes(type)) return "other";
  if (ignoredWords.some((word) => text.includes(word))) return "other";
  if (autocomplete.includes("username") || autocomplete === "email" || type === "email") return "username";
  if (otpWords.some((word) => text.includes(word)) && (field.maxLength <= 0 || field.maxLength <= 10)) return "otp";
  if (field.inputMode === "numeric" && field.maxLength > 0 && field.maxLength <= 8 && text.includes("code")) return "otp";
  if (usernameWords.some((word) => text.includes(word))) return "username";
  return "other";
}

export interface FilledField {
  kind: FieldKind;
  value: string;
}

export function submittedLogin(fields: FilledField[]): { username: string; password: string } | null {
  const passwords = fields.filter((field) => field.kind === "password" && field.value.length > 0);
  if (passwords.length === 0) return null;
  const password = passwords[passwords.length - 1].value;
  const username = fields.find((field) => field.kind === "username" && field.value.trim().length > 0)?.value.trim() ?? "";
  return { username, password };
}

export function hostOf(url: string): string | null {
  try {
    const parsed = new URL(url);
    if (parsed.protocol !== "https:" && parsed.protocol !== "http:") return null;
    return parsed.hostname.toLowerCase();
  } catch {
    return null;
  }
}
