import { Component, inject, signal } from '@angular/core';
import { formatMoney, formatPrice, label, problemMessage } from '../../core/format';
import { InquiryApi } from '../staff/inquiry-api';
import { Count, Stats } from '../staff/inquiry.models';
import { AdminNav } from './admin-nav';

/** Record → rows for the bar lists, largest first. */
const rows = (r: Record<string, number>): Count[] =>
  Object.entries(r).map(([k, v]) => ({ label: label(k), count: v })).sort((a, b) => b.count - a.count);

@Component({
  selector: 'app-stats',
  imports: [AdminNav],
  styles: `
    .cards { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr)); margin-bottom: 1.25rem; }
    .cards p { margin: 0; }
    .value { font-size: 1.6rem; font-weight: 700; }
    .grid { display: grid; gap: 1rem; }
    @media (min-width: 900px) { .grid { grid-template-columns: 1fr 1fr; } }
    .bars { list-style: none; padding: 0; margin: 0; display: grid; gap: .5rem; }
    .bar { display: grid; grid-template-columns: 8rem 1fr 3rem; gap: .5rem; align-items: center; }
    .track { background: var(--bg); border-radius: 4px; height: .9rem; overflow: hidden; }
    .fill { display: block; background: var(--accent); height: 100%; }
    .bar .n { text-align: right; font-variant-numeric: tabular-nums; }
    td.num, th.num { text-align: right; }
    h2 { font-size: 1.1rem; }
  `,
  template: `
    <section class="container page">
      <app-admin-nav />
      <h1>Inventory stats</h1>
      @if (loading()) {
        <p class="state" role="status">Loading stats…</p>
      } @else if (error()) {
        <p class="alert" role="alert">{{ error() }} <button class="btn btn-sm" type="button" (click)="load()">Retry</button></p>
      } @else if (stats(); as s) {
        <div class="cards">
          <div class="panel"><p class="muted">Cars for sale</p><p class="value">{{ (s.listingsByStatus['PUBLISHED'] ?? 0) + (s.listingsByStatus['RESERVED'] ?? 0) }}</p></div>
          <div class="panel"><p class="muted">Cars sold</p><p class="value">{{ s.sales.count }}</p></div>
          <div class="panel"><p class="muted">Revenue</p><p class="value">{{ formatPrice(s.sales.revenue) }}</p></div>
          <div class="panel"><p class="muted">Commission paid</p><p class="value">{{ formatMoney(s.sales.commission) }}</p></div>
          <div class="panel"><p class="muted">Average days to sell</p>
            <p class="value">{{ s.sales.avgDaysToSell == null ? '–' : s.sales.avgDaysToSell.toFixed(1) }}</p></div>
        </div>

        <div class="grid">
          @for (group of groups(s); track group.title) {
            <div class="panel">
              <h2>{{ group.title }}</h2>
              @if (group.items.length === 0) {
                <p class="muted">No data yet.</p>
              } @else {
                <ul class="bars">
                  @for (c of group.items; track c.label) {
                    <li class="bar">
                      <span>{{ c.label }}</span>
                      <span class="track" aria-hidden="true"><span class="fill" [style.width.%]="(c.count / max(group.items)) * 100"></span></span>
                      <span class="n">{{ c.count }}</span>
                    </li>
                  }
                </ul>
              }
            </div>
          }

          <div class="panel">
            <h2>Sales by agent</h2>
            @if (s.agents.length === 0) {
              <p class="muted">No sales yet.</p>
            } @else {
              <div class="table-wrap">
                <table class="data">
                  <thead><tr><th scope="col">Agent</th><th scope="col" class="num">Sales</th>
                    <th scope="col" class="num">Revenue</th><th scope="col" class="num">Commission</th></tr></thead>
                  <tbody>
                    @for (a of s.agents; track a.agentName) {
                      <tr><td>{{ a.agentName }}</td><td class="num">{{ a.sales }}</td>
                        <td class="num">{{ formatPrice(a.revenue) }}</td><td class="num">{{ formatMoney(a.commission) }}</td></tr>
                    }
                  </tbody>
                </table>
              </div>
            }
          </div>
        </div>
      }
    </section>
  `,
})
export class StatsPage {
  private readonly api = inject(InquiryApi);
  protected readonly stats = signal<Stats | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly formatPrice = formatPrice;
  protected readonly formatMoney = formatMoney;

  constructor() {
    void this.load();
  }

  protected groups(s: Stats): { title: string; items: Count[] }[] {
    return [
      { title: 'Listings by status', items: rows(s.listingsByStatus) },
      { title: 'Top makes (for sale)', items: s.topMakes },
      { title: 'Body types (for sale)', items: s.bodyTypes.map((c) => ({ ...c, label: label(c.label) })) },
      { title: 'Inquiries by status', items: rows(s.inquiriesByStatus) },
    ];
  }

  protected max(items: Count[]): number {
    return Math.max(1, ...items.map((c) => c.count));
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    try {
      this.stats.set(await this.api.stats());
    } catch (e) {
      this.error.set(problemMessage(e, 'Could not load stats.'));
    } finally {
      this.loading.set(false);
    }
  }
}
