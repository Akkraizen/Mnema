import checkCircle from "@material-symbols/svg-400/rounded/check_circle-fill.svg";
import cloudOff from "@material-symbols/svg-400/rounded/cloud_off.svg";
import contentCopy from "@material-symbols/svg-400/rounded/content_copy.svg";
import key from "@material-symbols/svg-400/rounded/key-fill.svg";
import keyVertical from "@material-symbols/svg-400/rounded/key_vertical-fill.svg";
import addLink from "@material-symbols/svg-400/rounded/add_link.svg";
import linkOff from "@material-symbols/svg-400/rounded/link_off.svg";
import lock from "@material-symbols/svg-400/rounded/lock-fill.svg";
import lockOpen from "@material-symbols/svg-400/rounded/lock_open.svg";
import pin from "@material-symbols/svg-400/rounded/pin-fill.svg";
import save from "@material-symbols/svg-400/rounded/save.svg";
import warning from "@material-symbols/svg-400/rounded/warning-fill.svg";

const SVG_NAMESPACE = "http://www.w3.org/2000/svg";

export const Symbols = { addLink, checkCircle, cloudOff, contentCopy, key, linkOff, lock, lockOpen, pin, save, warning } as const;

export function symbol(source: string, size = 20): SVGSVGElement {
  const svg = document.createElementNS(SVG_NAMESPACE, "svg");
  svg.setAttribute("viewBox", "0 -960 960 960");
  svg.setAttribute("width", String(size));
  svg.setAttribute("height", String(size));
  svg.setAttribute("fill", "currentColor");
  svg.setAttribute("aria-hidden", "true");
  const path = document.createElementNS(SVG_NAMESPACE, "path");
  path.setAttribute("d", /<path d="([^"]+)"/.exec(source)?.[1] ?? "");
  svg.append(path);
  return svg;
}

const BRAND_LOBES = 9;
const BRAND_DEPTH = 0.1;
const BRAND_STEPS = 180;

function cookiePath(): string {
  const points: string[] = [];
  for (let step = 0; step < BRAND_STEPS; step++) {
    const angle = (2 * Math.PI * step) / BRAND_STEPS;
    const radius = 480 * (1 - (BRAND_DEPTH * (1 - Math.cos(BRAND_LOBES * angle))) / 2);
    points.push(`${(480 + radius * Math.sin(angle)).toFixed(1)},${(-480 - radius * Math.cos(angle)).toFixed(1)}`);
  }
  return `M${points.join(" L")} Z`;
}

export function brandMark(size: number): SVGSVGElement {
  const svg = symbol(keyVertical, size);
  const glyph = svg.firstElementChild as SVGPathElement;
  glyph.setAttribute("transform", "translate(202 -202) scale(0.58)");
  glyph.style.fill = "var(--brand-on, #ebddff)";
  const shape = document.createElementNS(SVG_NAMESPACE, "path");
  shape.setAttribute("d", cookiePath());
  shape.style.fill = "var(--brand, #6f44be)";
  svg.prepend(shape);
  return svg;
}
