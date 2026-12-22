import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { formatDate, formatPrice, label, problemMessage } from '../../core/format';
import { Page } from '../../core/models';
import { LISTING_STATUSES, StaffListingRow, statusBadge } from '../staff/listing-api';
import { AdminApi } from './admin-api';
import { AdminNav } from './admin-nav';

@Component({
  selector: 'app-moderation',
  imports: [RouterLink, FormsModule, AdminNav],
  template: `
    <section class="container page">
      <app-admin-nav />
      <div class="head"><h1>Moderation</h1></div>
      <div class="filters">
        <div class="field">
          <label for="status">Status</label>
          <select id="status" (change)="setStatus($any($event.target).value)">
            @for (s of statuses; track s) { <option [value]="s" [selected]="s === status()">{{ label(s) }}</option> }
          </select>
        </div>
      </div>
      @if (notice()) { <p class="alert alert-ok" role="status">{{ notice() }}</p> }
      @if (error()) { <p class="alert" role="alert">{{ error() }}</p> }
      @if (!data()) {
        <p class="state">Loading…</p>
      } @else if (data()!.content.length === 0) {
        <p class="state">{{ status() === 'PENDING' ? 'Nothing waiting for review.' : 'No listings with this status.' }}</p>
      } @else {
        <ul class="queue">
          @for (row of data()!.content; track row.id) {
            <li class="panel item">
              @if (row.thumb) { <img class="thumb" [src]="row.thumb" alt="" width="96" height="60"> }
              @else { <span class="thumb" aria-hidden="true"></span> }
              <div class="info">
                <h2><a [routerLink]="['/cars', row.id]">{{ row.title }}</a></h2>
                <p class="muted">
                  <span class="badge {{ badge(row.status) }}">{{ label(row.status) }}</span>
                  {{ formatPrice(row.price) }} · {{ row.photoCount }} photos · by {{ row.createdBy ?? 'Unknown' }} · {{ formatDate(row.updatedAt) }}
                </p>
                @if (row.rejectionReason) { <p class="reason">Rejected: {{ row.rejectionReason }}</p> }
                @if (rejecting() === row.id) {
                  <form class="reject" (ngSubmit)="reject(row)">
                    <div class="field">
                      <label [for]="'reason-' + row.id">Reason for rejection (shown to the agent)</label>
                      <textarea [id]="'reason-' + row.id" name="reason" [(ngModel)]="reason" required maxlength="500"
                                [attr.aria-describedby]="reasonError() ? 'reason-err-' + row.id : null"></textarea>
                      @if (reasonError()) { <span class="error" [id]="'reason-err-' + row.id">{{ reasonError() }}</span> }
                    </div>
                    <div class="actions">
                      <button class="btn btn-sm btn-primary" type="submit" [disabled]="busy()">Reject listing</button>
                      <button class="btn btn-sm" type="button" (click)="rejecting.set(null)">Cancel</button>
                    </div>
                  </form>
                } @else {
                  <div class="actions">
                    @if (row.status === 'PENDING') {
                      <button class="btn btn-sm btn-dark" type="button" (click)="act(row, 'approve')" [disabled]="busy()">Approve</button>
                      <button class="btn btn-sm" type="button" (click)="startReject(row)" [disabled]="busy()">Reject</button>
                    }
                    @if (row.status === 'PUBLISHED') {
                      <button class="btn btn-sm" type="button" (click)="act(row, 'reserve')" [disabled]="busy()">Mark reserved</button>
                    }
                    @if (row.status === 'RESERVED') {
                      <button class="btn btn-sm" type="button" (click)="act(row, 'publish')" [disabled]="busy()">Make available</button>
                    }
                    @if (row.status !== 'REMOVED') {
                      <button class="btn btn-sm" type="button" (click)="act(row, 'remove')" [disabled]="busy()">Remove</button>
                    }
                  </div>
                }
              </div>
            </li>
          }
        </ul>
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
  styleUrl: '../staff/staff-table.scss',
  styles: `
    .queue { list-style: none; margin: 0; padding: 0; display: grid; gap: .75rem; }
    .item { display: flex; gap: 1rem; align-items: flex-start; padding: 1rem; }
    .thumb { flex: none; display: block; }
    .info { flex: 1; min-width: 0; display: grid; gap: .4rem; }
    .info p { margin: 0; }
    h2 { font-size: 1.05rem; margin: 0; }
    .reject { margin-top: .25rem; }
  `,
})
export class ModerationPage implements OnInit {
  private readonly api = inject(AdminApi);
  protected readonly statuses = LISTING_STATUSES;
  protected readonly label = label;
  protected readonly formatPrice = formatPrice;
  protected readonly formatDate = formatDate;
  protected readonly badge = statusBadge;
  protected readonly status = signal('PENDING');
  protected readonly data = signal<Page<StaffListingRow> | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly rejecting = signal<number | null>(null);
  protected readonly reasonError = signal<string | null>(null);
  protected reason = '';
  private seq = 0;

  ngOnInit(): void {
    void this.load(0);
  }

  setStatus(s: string): void {
    this.status.set(s);
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    const n = ++this.seq;
    this.error.set(null);
    try {
      const res = await this.api.queue(this.status(), page);
      if (n === this.seq) this.data.set(res);
    } catch (e) {
      if (n === this.seq) this.error.set(problemMessage(e));
    }
  }

  startReject(row: StaffListingRow): void {
    this.reason = '';
    this.reasonError.set(null);
    this.rejecting.set(row.id);
  }

  async reject(row: StaffListingRow): Promise<void> {
    if (!this.reason.trim()) {
      this.reasonError.set('Please give the agent a reason.');
      return;
    }
    await this.run(row, () => this.api.reject(row.id, this.reason.trim()), 'rejected');
    this.rejecting.set(null);
  }

  act(row: StaffListingRow, action: 'approve' | 'reserve' | 'publish' | 'remove'): Promise<void> {
    const calls = {
      approve: () => this.api.approve(row.id, row.version),
      reserve: () => this.api.setStatus(row.id, 'RESERVED'),
      publish: () => this.api.setStatus(row.id, 'PUBLISHED'),
      remove: () => this.api.remove(row.id),
    };
    const done = { approve: 'approved', reserve: 'marked reserved', publish: 'made available', remove: 'removed' };
    return this.run(row, calls[action], done[action]);
  }

  private async run(row: StaffListingRow, call: () => Promise<unknown>, done: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await call();
      this.notice.set(`${row.title} ${done}.`);
      await this.load(this.data()?.page ?? 0);
    } catch (e) {
      // 409: the listing changed since this queue loaded; show the fresh copy (load clears error, so set it after).
      if ((e as { status?: number }).status === 409) await this.load(this.data()?.page ?? 0);
      this.error.set(problemMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
