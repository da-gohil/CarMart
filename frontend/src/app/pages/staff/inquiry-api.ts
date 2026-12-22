import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Page } from '../../core/models';
import { Agent, InquiryDetail, InquiryStatus, MyInquiry, MySales, QueueItem, SaleItem, Scope, Stats } from './inquiry.models';

@Injectable({ providedIn: 'root' })
export class InquiryApi {
  private readonly http = inject(HttpClient);

  myInquiries(page: number): Promise<Page<MyInquiry>> {
    return firstValueFrom(this.http.get<Page<MyInquiry>>('/api/me/inquiries', { params: { page, size: 10 } }));
  }

  queue(scope: Scope, status: InquiryStatus | '', page: number): Promise<Page<QueueItem>> {
    const params: Record<string, string | number> = { scope, page, size: 20 };
    if (status) params['status'] = status;
    return firstValueFrom(this.http.get<Page<QueueItem>>('/api/staff/inquiries', { params }));
  }

  detail(id: number): Promise<InquiryDetail> {
    return firstValueFrom(this.http.get<InquiryDetail>(`/api/staff/inquiries/${id}`));
  }

  claim(id: number): Promise<InquiryDetail> {
    return firstValueFrom(this.http.post<InquiryDetail>(`/api/staff/inquiries/${id}/claim`, {}));
  }

  reply(id: number, body: string): Promise<InquiryDetail> {
    return firstValueFrom(this.http.post<InquiryDetail>(`/api/staff/inquiries/${id}/replies`, { body }));
  }

  setStatus(id: number, status: 'CONTACTED' | 'CLOSED'): Promise<InquiryDetail> {
    return firstValueFrom(this.http.post<InquiryDetail>(`/api/staff/inquiries/${id}/status`, { status }));
  }

  sell(id: number, salePrice: number): Promise<SaleItem> {
    return firstValueFrom(this.http.post<SaleItem>(`/api/staff/inquiries/${id}/sell`, { salePrice }));
  }

  agents(): Promise<Agent[]> {
    return firstValueFrom(this.http.get<Agent[]>('/api/staff/agents'));
  }

  assign(id: number, agentId: number): Promise<InquiryDetail> {
    return firstValueFrom(this.http.post<InquiryDetail>(`/api/admin/inquiries/${id}/assign`, { agentId }));
  }

  mySales(page: number): Promise<MySales> {
    return firstValueFrom(this.http.get<MySales>('/api/staff/sales/mine', { params: { page, size: 20 } }));
  }

  stats(): Promise<Stats> {
    return firstValueFrom(this.http.get<Stats>('/api/admin/stats'));
  }
}
