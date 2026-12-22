import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { formatDate, formatPrice, label, problemMessage } from '../../core/format';
import { Page } from '../../core/models';
import { LISTING_STATUSES, ListingApi, StaffListingRow, statusBadge } from './listing-api';
import { StaffNav } from './staff-nav';

@Component({
  selector: 'app-staff-listings',
  imports: [RouterLink, StaffNav],
  template: `
    <section class="container page">
      <app-staff-nav />
      <div class="head">
        <h1>{{ auth.isAdmin() && !mine() ? 'All listings' : 'My listings' }}</h1>
        <a class="btn btn-primary" routerLink="/staff/listings/new">New listing</a>
      </div>
      <div class="filters">
        <div class="field">
          <label for="status">Status</label>
          <select id="status" (change)="setStatus($any($event.target).value)">
            <option value="" [selected]="!status()">All statuses</option>
            @for (s of statuses; track s) { <option [value]="s" [selected]="s === status()">{{ label(s) }}</option> }
          </select>
        </div>
        @if (auth.isAdmin()) {
          <label class="check"><input type="checkbox" [checked]="mine()" (change)="toggleMine()"> Only mine</label>
        }
      </div>
      @if (error()) {
        <p class="alert" role="alert">{{ error() }}</p>
      } @else if (!data()) {
        <p class="state">Loading listings…</p>
      } @else if (data()!.content.length === 0) {
        <p class="state">No listings here yet.</p>
      } @else {
        <div class="table-wrap">
          <table class="data">
            <caption class="sr-only">Listings, page {{ data()!.page + 1 }} of {{ data()!.totalPages }}</caption>
            <thead><tr><th scope="col">Car</th><th scope="col">Status</th><th scope="col">Price</th><th scope="col">Photos</th><th scope="col">Updated</th><th scope="col"><span class="sr-only">Actions</span></th></tr></thead>
            <tbody>
              @for (row of data()!.content; track row.id) {
                <tr>
                  <td>
                    {{ row.title }}
                    @if (row.status === 'REJECTED' && row.rejectionReason) {
                      <p class="reason">Rejected: {{ row.rejectionReason }}</p>
                    }
                  </td>
                  <td><span class="badge {{ badge(row.status) }}">{{ label(row.status) }}</span></td>
                  <td>{{ formatPrice(row.price) }}</td>
                  <td>{{ row.photoCount }}</td>
                  <td>{{ formatDate(row.updatedAt) }}</td>
                  <td><div class="actions">
                    <a class="btn btn-sm" [routerLink]="['/staff/listings', row.id, 'edit']">Edit <span class="sr-only">{{ row.title }}</span></a>
                    <a class="btn btn-sm" [routerLink]="['/cars', row.id]">View <span class="sr-only">{{ row.title }}</span></a>
                  </div></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (data()!.totalPages > 1) {
          <nav class="pager" aria-label="Pages">
            <button class="btn btn-sm" type="button" [disabled]="data()!.page === 0" (click)="load(data()!.page - 1)">Previous</button>
            <span>Page {{ data()!.page + 1 }} of {{ data()!.totalPages }}</span>
            <button class="btn btn-sm" type="button" [disabled]="data()!.page + 1 >= data()!.totalPages" (click)="load(data()!.page + 1)">Next</button>
          </nav>
        }
      }
    </section>
  `,
  styleUrl: './staff-table.scss',
})
export class StaffListingsPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ListingApi);
  protected readonly statuses = LISTING_STATUSES;
  protected readonly label = label;
  protected readonly formatPrice = formatPrice;
  protected readonly formatDate = formatDate;
  protected readonly badge = statusBadge;
  protected readonly status = signal('');
  protected readonly mine = signal(false);
  protected readonly data = signal<Page<StaffListingRow> | null>(null);
  protected readonly error = signal<string | null>(null);
  private seq = 0;

  ngOnInit(): void {
    void this.load(0);
  }

  setStatus(s: string): void {
    this.status.set(s);
    void this.load(0);
  }

  toggleMine(): void {
    this.mine.update((m) => !m);
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    const n = ++this.seq;
    this.error.set(null);
    try {
      const res = await this.api.list(this.status(), page, this.mine());
      if (n === this.seq) this.data.set(res);
    } catch (e) {
      if (n === this.seq) this.error.set(problemMessage(e));
    }
  }
}
