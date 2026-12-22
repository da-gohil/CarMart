// Mirrors the API DTOs in backend/src/main/java/com/carmart/**.

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface FacetBucket { value: string; count: number }

export interface ListingCard {
  id: number;
  title: string;
  make: string;
  model: string;
  trim: string | null;
  year: number;
  mileage: number;
  price: number | null;
  bodyType: string;
  fuel: string;
  transmission: string;
  drivetrain: string;
  condition: string;
  city: string;
  state: string;
  status: 'PUBLISHED' | 'RESERVED' | 'SOLD' | string;
  photos: string[];
}

export interface SearchResult extends Page<ListingCard> {
  facets: Record<string, FacetBucket[]>;
}

export interface ListingPhoto { id: number; thumb: string; large: string }

export interface ListingDetail {
  id: number;
  title: string;
  vin: string;
  make: string;
  model: string;
  trim: string | null;
  bodyType: string;
  fuel: string;
  transmission: string;
  drivetrain: string;
  year: number;
  mileage: number;
  price: number | null;
  condition: string;
  exteriorColor: string | null;
  interiorColor: string | null;
  engine: string | null;
  horsepower: number | null;
  mpgCity: number | null;
  mpgHwy: number | null;
  seats: number | null;
  owners: number | null;
  accidentFree: boolean | null;
  state: string;
  city: string;
  description: string | null;
  features: string[];
  status: string;
  publishedAt: string | null;
  photos: ListingPhoto[];
}

export type Role = 'CUSTOMER' | 'AGENT' | 'ADMIN';

export interface Me { id: number; email: string; fullName: string; role: Role }

/** RFC 7807 problem details as returned by the API. */
export interface Problem { status: number; title?: string; detail?: string; errors?: Record<string, string> }
