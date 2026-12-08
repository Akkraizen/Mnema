export interface Box {
  left: number;
  top: number;
  width: number;
  height: number;
}

export const BADGE_SIZE = 22;
const BADGE_INSET = 6;
const MIN_FIELD_WIDTH = 96;
const MIN_FIELD_HEIGHT = 20;

export function badgeBox(field: Box): Box | null {
  if (field.width < MIN_FIELD_WIDTH || field.height < MIN_FIELD_HEIGHT) return null;
  return {
    left: field.left + field.width - BADGE_SIZE - BADGE_INSET,
    top: field.top + (field.height - BADGE_SIZE) / 2,
    width: BADGE_SIZE,
    height: BADGE_SIZE,
  };
}

export interface PanelPlacement {
  top: number | null;
  bottom: number | null;
  maxHeight: number;
}

const PANEL_GAP = 6;
const PANEL_MARGIN = 8;
const PANEL_COMFORT_HEIGHT = 240;
const PANEL_CORNER_INSET = 16;

export function panelPlacement(anchor: { top: number; bottom: number } | null, viewportHeight: number): PanelPlacement {
  if (!anchor) {
    return { top: PANEL_CORNER_INSET, bottom: null, maxHeight: Math.max(0, viewportHeight - 2 * PANEL_CORNER_INSET) };
  }
  const below = viewportHeight - anchor.bottom - PANEL_GAP - PANEL_MARGIN;
  const above = anchor.top - PANEL_GAP - PANEL_MARGIN;
  if (below >= PANEL_COMFORT_HEIGHT || below >= above) {
    const top = Math.max(PANEL_MARGIN, Math.min(anchor.bottom + PANEL_GAP, viewportHeight - PANEL_MARGIN));
    return { top, bottom: null, maxHeight: Math.max(0, viewportHeight - top - PANEL_MARGIN) };
  }
  return { top: null, bottom: viewportHeight - anchor.top + PANEL_GAP, maxHeight: above };
}

export function nextIndex(current: number, delta: number, count: number): number {
  if (count === 0) return -1;
  if (current < 0) return delta > 0 ? 0 : count - 1;
  return (current + delta + count) % count;
}
