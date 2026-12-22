import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatDate, formatMoney, formatPrice, problemMessage } from '../../core/format';
import { InquiryApi } from './inquiry-api';
import { MySales, formatRate } from './inquiry.models';
import { StaffNav } from './staff-nav';

@Component({
  selector: 'app-sales',
  imports: [RouterLink, StaffNav],
  styles: `
    .cards { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr)); margin-bottom: 1.25rem; }
    .cards .panel p { margin: 0; }
    .value { font-size: 1.6rem; font-weight: 700; }
    td.num, th.num { text-align: right; }
    .pager { display: flex; gap: .5rem; align-items: center; justify-content: center; margin-top: 1rem; }
  `,
  template: `
    <section class="container page">
      <app-staff-nav />
      <h1>My sales</h1>
      @if (loading()) {
        <p class="state" role="status">Loading your sales…</p>
      } @else if (error()) {
        <p class="alert" role="alert">{{ error() }} <button class="btn btn-sm" type="button" (click)="load(pageNo())">Retry</button></p>
      } @else if (data(); as d) {
        <div class="cards">
          <div class="panel"><p class="muted">Cars sold</p><p class="value">{{ d.totals.count }}</p></div>
          <div class="panel"><p class="muted">Revenue</p><p class="value">{{ formatPrice(d.totals.revenue) }}</p></div>
          <div class="panel"><p class="muted">Commission earned</p><p class="value">{{ formatMoney(d.totals.commission) }}</p></div>
        </div>
        @if (d.sales.content.length === 0) {
          <div class="state">
            <p>No sales yet. Close a deal from one of your inquiries to see it here.</p>
            <a class="btn" routerLink="/staff/inquiries">Go to inquiries</a>
          </div>
        } @else {
          <div class="table-wrap">
            <table class="data">
              <caption class="sr-only">My sales, newest first</caption>
              <thead>
                <tr><th scope="col">Car</th><th scope="col">Sold</th><th scope="col" class="num">Price</th>
                    <th scope="col" class="num">Rate</th><th scope="col" class="num">Commission</th></tr>
              </thead>
              <tbody>
                @for (s of d.sales.content; track s.id) {
                  <tr>
                    <td><a [routerLink]="['/staff/inquiries', s.inquiryId]">{{ s.listingTitle }}</a></td>
                    <td>{{ formatDate(s.soldAt) }}</td>
                    <td class="num">{{ formatPrice(s.salePrice) }}</td>
                    <td class="num">{{ formatRate(s.commissionRate) }}</td>
                    <td class="num">{{ formatMoney(s.commissionAmount) }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (d.sales.totalPages > 1) {
            <nav class="pager" aria-label="Pages">
              <button class="btn btn-sm" type="button" [disabled]="d.sales.page === 0" (click)="load(d.sales.page - 1)">Previous</button>
              <span>Page {{ d.sales.page + 1 }} of {{ d.sales.totalPages }}</span>
              <button class="btn btn-sm" type="button" [disabled]="d.sales.page + 1 >= d.sales.totalPages" (click)="load(d.sales.page + 1)">Next</button>
            </nav>
          }
        }
      }
    </section>
  `,
})
export class SalesPage {
  private readonly api = inject(InquiryApi);
  protected readonly data = signal<MySales | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly pageNo = signal(0);
  protected readonly formatPrice = formatPrice;
  protected readonly formatMoney = formatMoney;
  protected readonly formatRate = formatRate;
  protected readonly formatDate = formatDate;

  constructor() {
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    this.pageNo.set(page);
    this.loading.set(true);
    this.error.set(null);
    try {
      this.data.set(await this.api.mySales(page));
    } catch (e) {
      this.error.set(problemMessage(e, 'Could not load your sales.'));
    } finally {
      this.loading.set(false);
    }
  }
}
