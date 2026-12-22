import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { SalesPage } from './sales';

describe('SalesPage', () => {
  it('renders totals and sale rows', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const fixture = TestBed.createComponent(SalesPage);
    const http = TestBed.inject(HttpTestingController);
    http.expectOne((r) => r.url === '/api/staff/sales/mine').flush({
      sales: {
        content: [{ id: 1, inquiryId: 7, listingId: 3, listingTitle: '2021 Honda Civic', salePrice: 29999,
          commissionRate: 0.025, commissionAmount: 749.98, soldAt: '2026-12-01T10:00:00Z' }],
        page: 0, size: 20, totalElements: 1, totalPages: 1,
      },
      totals: { count: 1, revenue: 29999, commission: 749.98 },
    });
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('2021 Honda Civic');
    expect(text).toContain('$29,999');
    expect(text).toContain('$749.98');
    expect(text).toContain('2.50%');
    http.verify();
  });
});
