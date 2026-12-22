import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ListingDetail, Page } from '../../core/models';

export const LISTING_STATUSES = ['PENDING', 'PUBLISHED', 'RESERVED', 'SOLD', 'REJECTED', 'REMOVED'] as const;
export type ListingStatus = (typeof LISTING_STATUSES)[number];

export const BODY_TYPES = ['SEDAN', 'SUV', 'COUPE', 'CONVERTIBLE', 'HATCHBACK', 'WAGON', 'PICKUP', 'MINIVAN'];
export const FUELS = ['GASOLINE', 'DIESEL', 'HYBRID', 'PLUG_IN_HYBRID', 'ELECTRIC'];
export const TRANSMISSIONS = ['AUTOMATIC', 'MANUAL'];
export const DRIVETRAINS = ['FWD', 'RWD', 'AWD', 'FOUR_WD'];
export const CONDITIONS = ['USED', 'CERTIFIED', 'NEW'];

/** Mirrors StaffListingView.Row. */
export interface StaffListingRow {
  id: number;
  title: string;
  status: ListingStatus;
  price: number | null;
  rejectionReason: string | null;
  photoCount: number;
  thumb: string | null;
  createdBy: string | null;
  updatedAt: string;
  version: number;
}

/** Mirrors StaffListingView. */
export interface StaffListingView {
  listing: ListingDetail;
  version: number;
  rejectionReason: string | null;
  createdById: number | null;
  createdBy: string | null;
  updatedAt: string;
}

/** Mirrors ListingForm. */
export interface ListingFormBody {
  version: number | null;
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
}

/** Badge class per listing status (global .badge variants). */
export const statusBadge = (s: string): string =>
  ({ PUBLISHED: 'badge-ok', PENDING: 'badge-warn', REJECTED: 'badge-accent', RESERVED: 'badge-warn' })[s] ?? '';

@Injectable({ providedIn: 'root' })
export class ListingApi {
  private readonly http = inject(HttpClient);

  list(status: string, page: number, mine = false): Promise<Page<StaffListingRow>> {
    const params: Record<string, string | number | boolean> = { page, size: 20, mine };
    if (status) params['status'] = status;
    return firstValueFrom(this.http.get<Page<StaffListingRow>>('/api/staff/listings', { params }));
  }
  get(id: number): Promise<StaffListingView> {
    return firstValueFrom(this.http.get<StaffListingView>(`/api/staff/listings/${id}`));
  }
  create(body: ListingFormBody): Promise<StaffListingView> {
    return firstValueFrom(this.http.post<StaffListingView>('/api/staff/listings', body));
  }
  update(id: number, body: ListingFormBody): Promise<StaffListingView> {
    return firstValueFrom(this.http.put<StaffListingView>(`/api/staff/listings/${id}`, body));
  }
  uploadPhoto(id: number, file: File): Promise<StaffListingView> {
    const data = new FormData();
    data.append('file', file);
    return firstValueFrom(this.http.post<StaffListingView>(`/api/staff/listings/${id}/photos`, data));
  }
  deletePhoto(id: number, photoId: number): Promise<StaffListingView> {
    return firstValueFrom(this.http.delete<StaffListingView>(`/api/staff/listings/${id}/photos/${photoId}`));
  }
}
