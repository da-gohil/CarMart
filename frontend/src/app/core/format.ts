const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const num = new Intl.NumberFormat('en-US');

export const formatPrice = (p: number | null | undefined): string => (p == null ? 'Call for price' : usd.format(p));
export const formatMiles = (m: number): string => `${num.format(m)} mi`;
const usdCents = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
/** Dollars and cents, for commissions. */
export const formatMoney = (n: number): string => usdCents.format(n);
export const formatDate = (iso: string): string =>
  new Date(iso).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });

const LABELS: Record<string, string> = {
  SUV: 'SUV', FWD: 'FWD', RWD: 'RWD', AWD: 'AWD', FOUR_WD: '4WD', PLUG_IN_HYBRID: 'Plug-in hybrid',
};

/** Enum constant → human label: PLUG_IN_HYBRID → "Plug-in hybrid", SEDAN → "Sedan". */
export const label = (v: string | null | undefined): string => {
  if (!v) return '';
  if (LABELS[v]) return LABELS[v];
  const s = v.replace(/_/g, ' ').toLowerCase();
  return s.charAt(0).toUpperCase() + s.slice(1);
};

/** Pulls a readable message out of an HttpErrorResponse carrying problem details. */
export const problemMessage = (err: unknown, fallback = 'Something went wrong. Please try again.'): string => {
  const e = err as { status?: number; error?: { detail?: string } };
  if (e?.status === 0) return 'Cannot reach the server. Check your connection and try again.';
  return e?.error?.detail ?? fallback;
};
