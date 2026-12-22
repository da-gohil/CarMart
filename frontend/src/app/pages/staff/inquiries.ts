import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { Page } from '../../core/models';
import { formatDate, formatPrice, label, problemMessage } from '../../core/format';
import { InquiryApi } from './inquiry-api';
import { Agent, InquiryStatus, QueueItem, Scope, statusClass } from './inquiry.models';
import { StaffNav } from './staff-nav';

@Component({
  selector: 'app-staff-inquiries',
  imports: [RouterLink, FormsModule, StaffNav],
  styles: `
    .toolbar { display: flex; flex-wrap: wrap; gap: .75rem; align-items: end; justify-content: space-between; margin-bottom: 1rem; }
    .tabs { display: flex; gap: .5rem; flex-wrap: wrap; }
    .toolbar .field { margin: 0; min-width: 12rem; }
    .pager { display: flex; gap: .5rem; align-items: center; justify-content: center; margin-top: 1rem; }
    td select { min-width: 10rem; }
  `,
  template: `
    <section class="container page">
      <app-staff-nav />
      <h1>Inquiries</h1>
      <div class="toolbar">
        <div class="tabs" role="group" aria-label="Which inquiries">
          @for (s of scopes(); track s.value) {
            <button class="chip" type="button" [attr.aria-pressed]="scope() === s.value" (click)="setScope(s.value)">{{ s.label }}</button>
          }
        </div>
        <div class="field">
          <label for="status-filter">Status</label>
          <select id="status-filter" [ngModel]="status()" (ngModelChange)="setStatus($event)">
            <option value="">All statuses</option>
            @for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }
          </select>
        </div>
      </div>

      <p class="alert alert-ok" role="status" [hidden]="!notice()">{{ notice() }}</p>
      @if (actionError()) { <p class="alert" role="alert">{{ actionError() }}</p> }

      @if (loading()) {
        <p class="state" role="status">Loading inquiries…</p>
      } @else if (error()) {
        <p class="alert" role="alert">{{ error() }} <button class="btn btn-sm" type="button" (click)="load(pageNo())">Retry</button></p>
      } @else if (data(); as d) {
        @if (d.content.length === 0) {
          <p class="state">No inquiries here right now.</p>
        } @else {
          <div class="table-wrap">
            <table class="data">
              <caption class="sr-only">Inquiries, newest first</caption>
              <thead>
                <tr><th scope="col">Car</th><th scope="col">Customer</th><th scope="col">Status</th>
                    <th scope="col">Agent</th><th scope="col">Received</th><th scope="col"><span class="sr-only">Actions</span></th></tr>
              </thead>
              <tbody>
                @for (i of d.content; track i.id) {
                  <tr>
                    <td><a [routerLink]="['/staff/inquiries', i.id]">{{ i.listingTitle }}</a><br><span class="muted">{{ formatPrice(i.listingPrice) }}</span></td>
                    <td>{{ i.customerName }}<br><span class="muted">{{ i.customerEmail }}</span>
                      @if (i.customerPhone) { <br><span class="muted">{{ i.customerPhone }}</span> }</td>
                    <td><span class="badge" [class]="statusClass(i.status)">{{ label(i.status) }}</span></td>
                    <td>
                      @if (scope() === 'all' && i.status !== 'SOLD') {
                        <label class="sr-only" [for]="'assign-' + i.id">Assign inquiry {{ i.id }} to</label>
                        <select #sel [id]="'assign-' + i.id" (change)="assign(i, sel)" [disabled]="busyId() === i.id">
                          <option value="" disabled [selected]="i.agentId == null">Unassigned</option>
                          @for (a of agents(); track a.id) { <option [value]="a.id" [selected]="a.id === i.agentId">{{ a.fullName }}</option> }
                        </select>
                      } @else {
                        {{ i.agentName ?? 'Unassigned' }}
                      }
                    </td>
                    <td>{{ formatDate(i.createdAt) }}</td>
                    <td>
                      @if (!i.agentId) {
                        <button class="btn btn-sm btn-primary" type="button" [disabled]="busyId() === i.id" (click)="claim(i)">Claim</button>
                      } @else {
                        <a class="btn btn-sm" [routerLink]="['/staff/inquiries', i.id]">Open</a>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (d.totalPages > 1) {
            <nav class="pager" aria-label="Pages">
              <button class="btn btn-sm" type="button" [disabled]="d.page === 0" (click)="load(d.page - 1)">Previous</button>
              <span>Page {{ d.page + 1 }} of {{ d.totalPages }}</span>
              <button class="btn btn-sm" type="button" [disabled]="d.page + 1 >= d.totalPages" (click)="load(d.page + 1)">Next</button>
            </nav>
          }
        }
      }
    </section>
  `,
})
export class StaffInquiriesPage {
  private readonly api = inject(InquiryApi);
  private readonly auth = inject(AuthService);
  protected readonly statuses: InquiryStatus[] = ['NEW', 'CONTACTED', 'SOLD', 'CLOSED'];
  protected readonly scope = signal<Scope>('unassigned');
  protected readonly status = signal<InquiryStatus | ''>('');
  protected readonly pageNo = signal(0);
  protected readonly data = signal<Page<QueueItem> | null>(null);
  protected readonly agents = signal<Agent[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly notice = signal('');
  protected readonly busyId = signal<number | null>(null);
  private seq = 0;
  protected readonly label = label;
  protected readonly formatPrice = formatPrice;
  protected readonly formatDate = formatDate;
  protected readonly statusClass = statusClass;

  protected scopes() {
    const tabs: { value: Scope; label: string }[] = [{ value: 'unassigned', label: 'Unassigned' }, { value: 'mine', label: 'Mine' }];
    if (this.auth.isAdmin()) tabs.push({ value: 'all', label: 'All' });
    return tabs;
  }

  constructor() {
    void this.load(0);
  }

  setScope(s: Scope): void {
    this.scope.set(s);
    if (s === 'all' && this.agents().length === 0) {
      this.api.agents().then((a) => this.agents.set(a), (e) => this.actionError.set(problemMessage(e)));
    }
    void this.load(0);
  }

  setStatus(s: InquiryStatus | ''): void {
    this.status.set(s);
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    const n = ++this.seq;
    this.pageNo.set(page);
    this.loading.set(true);
    this.error.set(null);
    try {
      const res = await this.api.queue(this.scope(), this.status(), page);
      if (n === this.seq) this.data.set(res);
    } catch (e) {
      if (n === this.seq) this.error.set(problemMessage(e, 'Could not load inquiries.'));
    } finally {
      if (n === this.seq) this.loading.set(false);
    }
  }

  async claim(i: QueueItem): Promise<void> {
    await this.act(i, () => this.api.claim(i.id), `You claimed the inquiry about the ${i.listingTitle}.`);
  }

  async assign(i: QueueItem, sel: HTMLSelectElement): Promise<void> {
    const agentId = Number(sel.value);
    const name = this.agents().find((a) => a.id === agentId)?.fullName ?? 'the agent';
    // On failure the row may be reused unchanged, so put the select back by hand.
    if (!(await this.act(i, () => this.api.assign(i.id, agentId), `Assigned to ${name}.`))) sel.value = String(i.agentId ?? '');
  }

  private async act(i: QueueItem, call: () => Promise<unknown>, success: string): Promise<boolean> {
    this.busyId.set(i.id);
    this.actionError.set(null);
    this.notice.set('');
    try {
      await call();
      this.notice.set(success);
      return true;
    } catch (e) {
      this.actionError.set(problemMessage(e));
      return false;
    } finally {
      this.busyId.set(null);
      await this.load(this.pageNo());
    }
  }
}
