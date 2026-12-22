// Mirrors backend/src/main/java/com/carmart/{inquiry,sale,stats} DTOs.
import { Page } from '../../core/models';

export type InquiryStatus = 'NEW' | 'CONTACTED' | 'SOLD' | 'CLOSED';
export type Scope = 'unassigned' | 'mine' | 'all';

export interface Reply { authorName: string; body: string; createdAt: string }

export interface MyInquiry {
  id: number;
  listingId: number;
  listingTitle: string;
  message: string;
  status: InquiryStatus;
  createdAt: string;
  replies: Reply[];
}

export interface QueueItem {
  id: number;
  listingId: number;
  listingTitle: string;
  listingPrice: number | null;
  customerName: string;
  customerEmail: string;
  customerPhone: string | null;
  status: InquiryStatus;
  agentId: number | null;
  agentName: string | null;
  createdAt: string;
}

export interface InquiryDetail {
  summary: QueueItem;
  listingStatus: string;
  message: string;
  agentCommissionRate: number | null;
  replies: Reply[];
}

export interface Agent { id: number; fullName: string }

export interface SaleItem {
  id: number;
  inquiryId: number;
  listingId: number;
  listingTitle: string;
  salePrice: number;
  commissionRate: number;
  commissionAmount: number;
  soldAt: string;
}

export interface MySales {
  sales: Page<SaleItem>;
  totals: { count: number; revenue: number; commission: number };
}

export interface Count { label: string; count: number }

export interface Stats {
  listingsByStatus: Record<string, number>;
  topMakes: Count[];
  bodyTypes: Count[];
  sales: { count: number; revenue: number; commission: number; avgDaysToSell: number | null };
  agents: { agentName: string; sales: number; revenue: number; commission: number }[];
  inquiriesByStatus: Record<string, number>;
}

/** Same rule as the server: price × rate, half-up to cents. Integer maths avoids float drift (749.975 → 749.98). */
export const commissionPreview = (price: number, rate: number | null): number => {
  const rateUnits = Math.round((rate ?? 0) * 10_000);
  return Math.round((price * rateUnits) / 100) / 100;
};

const usdCents = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
export const formatMoney = (n: number): string => usdCents.format(n);
export const formatRate = (r: number | null): string => `${((r ?? 0) * 100).toFixed(2)}%`;
export const formatDate = (iso: string): string =>
  new Date(iso).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });

export const statusClass = (s: InquiryStatus): string =>
  ({ NEW: 'badge-accent', CONTACTED: 'badge-warn', SOLD: 'badge-ok', CLOSED: '' })[s];
