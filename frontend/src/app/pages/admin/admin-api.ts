import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Page, Role } from '../../core/models';
import { StaffListingRow, StaffListingView } from '../staff/listing-api';

/** Mirrors AdminUserService.UserRow. commissionRate is a fraction (0.02 = 2%). */
export interface AdminUser {
  id: number;
  email: string;
  fullName: string;
  phone: string | null;
  role: Role;
  commissionRate: number | null;
  enabled: boolean;
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  queue(status: string, page: number): Promise<Page<StaffListingRow>> {
    return firstValueFrom(this.http.get<Page<StaffListingRow>>('/api/admin/listings', { params: { status, page, size: 20 } }));
  }
  /** version: the listing version the admin reviewed; the API answers 409 if it changed since. */
  approve(id: number, version: number): Promise<StaffListingView> {
    return firstValueFrom(this.http.post<StaffListingView>(`/api/admin/listings/${id}/approve`, { version }));
  }
  reject(id: number, reason: string): Promise<StaffListingView> {
    return firstValueFrom(this.http.post<StaffListingView>(`/api/admin/listings/${id}/reject`, { reason }));
  }
  remove(id: number): Promise<StaffListingView> {
    return firstValueFrom(this.http.post<StaffListingView>(`/api/admin/listings/${id}/remove`, null));
  }
  setStatus(id: number, status: 'PUBLISHED' | 'RESERVED'): Promise<StaffListingView> {
    return firstValueFrom(this.http.post<StaffListingView>(`/api/admin/listings/${id}/status`, { status }));
  }
  users(q: string, role: string, page: number): Promise<Page<AdminUser>> {
    const params: Record<string, string | number> = { page, size: 20 };
    if (q.trim()) params['q'] = q.trim();
    if (role) params['role'] = role;
    return firstValueFrom(this.http.get<Page<AdminUser>>('/api/admin/users', { params }));
  }
  updateUser(id: number, body: { role: Role; commissionRate: number | null; enabled: boolean }): Promise<AdminUser> {
    return firstValueFrom(this.http.put<AdminUser>(`/api/admin/users/${id}`, body));
  }
}
