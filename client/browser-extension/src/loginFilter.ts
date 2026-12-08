import type { LoginSummary } from "./messages";

function words(text: string): string[] {
  return text.toLocaleLowerCase().split(/\s+/).filter((word) => word.length > 0);
}

export function filterLogins(logins: LoginSummary[], query: string): LoginSummary[] {
  const wanted = words(query);
  if (wanted.length === 0) return logins;
  const needle = wanted.join(" ");
  const matching = logins.filter((login) => {
    const haystack = `${login.title} ${login.username}`.toLocaleLowerCase();
    return wanted.every((word) => haystack.includes(word));
  });
  const startsWithQuery = (login: LoginSummary) =>
    login.username.toLocaleLowerCase().startsWith(needle) || login.title.toLocaleLowerCase().startsWith(needle);
  return [...matching.filter(startsWithQuery), ...matching.filter((login) => !startsWithQuery(login))];
}
