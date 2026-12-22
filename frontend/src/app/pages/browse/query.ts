import { ParamMap, Params } from '@angular/router';
import { formatMiles, formatPrice, label } from '../../core/format';

/** Browse state <-> URL query params <-> API params. The URL is the single source of truth. */

export const MULTI = ['make', 'model', 'bodyType', 'fuel', 'transmission', 'drivetrain', 'condition'] as const;
export const NUMBERS = ['priceMin', 'priceMax', 'yearMin', 'yearMax', 'mileageMax'] as const;
export type MultiKey = (typeof MULTI)[number];
export type NumberKey = (typeof NUMBERS)[number];

export const SORTS = [
  { value: 'relevance', label: 'Best match' },
  { value: 'newest', label: 'Newest listings' },
  { value: 'price_asc', label: 'Price: low to high' },
  { value: 'price_desc', label: 'Price: high to low' },
  { value: 'mileage_asc', label: 'Lowest mileage' },
  { value: 'year_desc', label: 'Newest year' },
];
export const PAGE_SIZE = 24;

export type Criteria = Record<MultiKey, string[]> & Record<NumberKey, number | null> & {
  q: string;
  state: string;
  sort: string;
  /** 1-based, as shown to people; the API is 0-based. */
  page: number;
};

export const emptyCriteria = (): Criteria => ({
  q: '', state: '', sort: 'relevance', page: 1,
  make: [], model: [], bodyType: [], fuel: [], transmission: [], drivetrain: [], condition: [],
  priceMin: null, priceMax: null, yearMin: null, yearMax: null, mileageMax: null,
});

const toInt = (v: string | null): number | null => {
  const n = v == null || v === '' ? NaN : Number(v);
  return Number.isInteger(n) && n >= 0 ? n : null;
};

export function fromParams(p: ParamMap): Criteria {
  const c = emptyCriteria();
  c.q = p.get('q') ?? ''; // kept as typed; trimmed in toApiParams
  const state = p.get('state') ?? '';
  c.state = /^[A-Z]{2}$/.test(state) ? state : '';
  const sort = p.get('sort') ?? '';
  c.sort = SORTS.some((s) => s.value === sort) ? sort : 'relevance';
  c.page = Math.max(1, toInt(p.get('page')) ?? 1);
  for (const k of MULTI) c[k] = [...new Set(p.getAll(k).filter(Boolean))];
  for (const k of NUMBERS) c[k] = toInt(p.get(k));
  return c;
}

/** URL query params; empty and default values are left out so URLs stay short. */
export function toParams(c: Criteria): Params {
  const out: Params = {};
  if (c.q) out['q'] = c.q;
  for (const k of MULTI) if (c[k].length) out[k] = c[k];
  for (const k of NUMBERS) if (c[k] != null) out[k] = c[k];
  if (c.state) out['state'] = c.state;
  if (c.sort !== 'relevance') out['sort'] = c.sort;
  if (c.page > 1) out['page'] = c.page;
  return out;
}

export function toApiParams(c: Criteria): Params {
  const { page, ...rest } = toParams({ ...c, q: c.q.trim() });
  return { ...rest, page: c.page - 1, size: PAGE_SIZE };
}

/** Any change to filters or sort goes back to page 1. */
export const withChange = (c: Criteria, patch: Partial<Criteria>): Criteria => ({ ...c, ...patch, page: 1 });

export function toggle(c: Criteria, key: MultiKey, value: string): Criteria {
  const list = c[key].includes(value) ? c[key].filter((v) => v !== value) : [...c[key], value];
  // Models only make sense for a selected make: clearing all makes clears the models too.
  return withChange(c, key === 'make' && !list.length ? { make: list, model: [] } : { [key]: list });
}

export interface ActiveFilter { key: keyof Criteria; value: string; text: string }

const NUMBER_TEXT: Record<NumberKey, (n: number) => string> = {
  priceMin: (n) => `From ${formatPrice(n)}`,
  priceMax: (n) => `Up to ${formatPrice(n)}`,
  yearMin: (n) => `${n} or newer`,
  yearMax: (n) => `${n} or older`,
  mileageMax: (n) => `Under ${formatMiles(n)}`,
};

export function activeFilters(c: Criteria): ActiveFilter[] {
  const out: ActiveFilter[] = [];
  if (c.q.trim()) out.push({ key: 'q', value: c.q, text: `“${c.q.trim()}”` });
  // Makes and models are proper names (BMW, CR-V); the other facets are enum constants.
  for (const k of MULTI) for (const v of c[k]) out.push({ key: k, value: v, text: k === 'make' || k === 'model' ? v : label(v) });
  for (const k of NUMBERS) {
    const n = c[k];
    if (n != null) out.push({ key: k, value: String(n), text: NUMBER_TEXT[k](n) });
  }
  if (c.state) out.push({ key: 'state', value: c.state, text: c.state });
  return out;
}

export function removeFilter(c: Criteria, f: ActiveFilter): Criteria {
  if ((MULTI as readonly string[]).includes(f.key)) return toggle(c, f.key as MultiKey, f.value);
  const empty = emptyCriteria();
  return withChange(c, { [f.key]: empty[f.key] });
}

/** "Clear all": drops the keyword and every filter, keeps the sort. */
export const clearFilters = (c: Criteria): Criteria => ({ ...emptyCriteria(), sort: c.sort });
