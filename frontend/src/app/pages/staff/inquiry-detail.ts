import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { formatDate, formatMoney, formatPrice, label, problemMessage } from '../../core/format';
import { InquiryApi } from './inquiry-api';
import { InquiryDetail, SaleItem, commissionPreview, formatRate, statusClass } from './inquiry.models';
import { StaffNav } from './staff-nav';

@Component({
  selector: 'app-inquiry-detail',
  imports: [RouterLink, FormsModule, StaffNav],
  styles: `
    .grid { display: grid; gap: 1rem; }
    @media (min-width: 900px) { .grid { grid-template-columns: 2fr 1fr; align-items: start; } }
    .head { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; }
    .msg, .reply p { white-space: pre-line; }
    .reply { border-left: 3px solid var(--line); padding-left: .75rem; margin-block: .75rem; }
    .actions { display: flex; flex-wrap: wrap; gap: .5rem; }
    aside .panel + .panel, .grid > div > .panel + .panel { margin-top: 1rem; }
    dl { display: grid; grid-template-columns: auto 1fr; gap: .25rem .75rem; margin: 0; }
    dt { font-weight: 600; }
    dd { margin: 0; overflow-wrap: anywhere; }
  `,
  template: `
    <section class="container page">
      <app-staff-nav />
      <p><a routerLink="/staff/inquiries">← All inquiries</a></p>
      @if (loading()) {
        <p class="state" role="status">Loading inquiry…</p>
      } @else if (loadError()) {
        <p class="alert" role="alert">{{ loadError() }}</p>
      } @else if (inquiry(); as d) {
        <div class="head">
          <h1>Inquiry about the <a [routerLink]="['/cars', d.summary.listingId]">{{ d.summary.listingTitle }}</a></h1>
          <span class="badge" [class]="statusClass(d.summary.status)">{{ label(d.summary.status) }}</span>
        </div>
        <p class="muted">Received {{ formatDate(d.summary.createdAt) }} · Listed at {{ formatPrice(d.summary.listingPrice) }}
          · Agent: {{ d.summary.agentName ?? 'Unassigned' }}</p>

        <p class="alert alert-ok" role="status" [hidden]="!notice()">{{ notice() }}</p>
        @if (error()) { <p class="alert" role="alert">{{ error() }}</p> }

        <div class="grid">
          <div>
            <div class="panel">
              <h2>Message</h2>
              <p class="msg">{{ d.message }}</p>
            </div>
            <div class="panel">
              <h2>Replies</h2>
              @for (r of d.replies; track $index) {
                <div class="reply">
                  <p class="muted"><strong>{{ r.authorName }}</strong> · {{ formatDate(r.createdAt) }}</p>
                  <p>{{ r.body }}</p>
                </div>
              } @empty {
                <p class="muted">No replies yet.</p>
              }
              @if (canWork()) {
                <form (ngSubmit)="reply()">
                  <div class="field">
                    <label for="reply">Reply to {{ d.summary.customerName }} (sent by email)</label>
                    <textarea id="reply" name="reply" [(ngModel)]="replyText" maxlength="2000" required></textarea>
                  </div>
                  <button class="btn btn-primary" type="submit" [disabled]="busy() || !replyText.trim()">Send reply</button>
                </form>
              }
            </div>
          </div>

          <aside>
            <div class="panel">
              <h2>Customer</h2>
              <dl>
                <dt>Name</dt><dd>{{ d.summary.customerName }}</dd>
                <dt>Email</dt><dd><a [href]="'mailto:' + d.summary.customerEmail">{{ d.summary.customerEmail }}</a></dd>
                @if (d.summary.customerPhone) {
                  <dt>Phone</dt><dd><a [href]="'tel:' + d.summary.customerPhone">{{ d.summary.customerPhone }}</a></dd>
                }
              </dl>
            </div>

            @if (!d.summary.agentId) {
              <div class="panel">
                <p>This inquiry is in the shared queue.</p>
                <button class="btn btn-primary" type="button" [disabled]="busy()" (click)="claim()">Claim it</button>
              </div>
            }

            @if (canWork()) {
              <div class="panel">
                <h2>Status</h2>
                <div class="actions">
                  @if (d.summary.status === 'NEW') {
                    <button class="btn btn-sm" type="button" [disabled]="busy()" (click)="setStatus('CONTACTED')">Mark contacted</button>
                  }
                  @if (open()) {
                    <button class="btn btn-sm" type="button" [disabled]="busy()" (click)="setStatus('CLOSED')">Close</button>
                  }
                  @if (d.summary.status === 'CLOSED' && auth.isAdmin()) {
                    <button class="btn btn-sm" type="button" [disabled]="busy()" (click)="setStatus('CONTACTED')">Reopen</button>
                  }
                </div>
              </div>

              @if (open() && d.summary.agentId) {
                <div class="panel">
                  <h2>Mark as sold</h2>
                  <form (ngSubmit)="confirming.set(true)">
                    <div class="field">
                      <label for="sale-price">Final sale price (USD)</label>
                      <input id="sale-price" name="salePrice" type="number" inputmode="numeric" min="1" max="10000000" step="1"
                             required [ngModel]="salePrice()" (ngModelChange)="salePrice.set($event); confirming.set(false)"
                             aria-describedby="commission-preview">
                    </div>
                    <p id="commission-preview" aria-live="polite">
                      Commission for {{ d.summary.agentName }} at {{ formatRate(d.agentCommissionRate) }}:
                      <strong>{{ formatMoney(commission()) }}</strong>
                    </p>
                    @if (!confirming()) {
                      <button class="btn btn-dark" type="submit" [disabled]="!validPrice()">Mark as sold</button>
                    } @else {
                      <p role="alert">Sell the {{ d.summary.listingTitle }} for {{ formatPrice(salePrice()) }}? The car will be marked SOLD
                        and other open inquiries on it will be closed.</p>
                      <div class="actions">
                        <button class="btn btn-primary" type="button" [disabled]="busy()" (click)="sell()">Confirm sale</button>
                        <button class="btn" type="button" (click)="confirming.set(false)">Cancel</button>
                      </div>
                    }
                  </form>
                </div>
              }
            }

            @if (sale(); as s) {
              <div class="panel">
                <h2>Sale recorded</h2>
                <p>Sold for {{ formatPrice(s.salePrice) }}. Commission: {{ formatMoney(s.commissionAmount) }}
                  ({{ formatRate(s.commissionRate) }}).</p>
                <a class="btn btn-sm" routerLink="/staff/sales">View my sales</a>
              </div>
            }
          </aside>
        </div>
      }
    </section>
  `,
})
export class InquiryDetailPage {
  readonly id = input.required<string>();
  private readonly api = inject(InquiryApi);
  protected readonly auth = inject(AuthService);
  protected readonly inquiry = signal<InquiryDetail | null>(null);
  protected readonly sale = signal<SaleItem | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal('');
  protected readonly busy = signal(false);
  protected readonly confirming = signal(false);
  protected readonly salePrice = signal<number | null>(null);
  protected replyText = '';

  protected readonly canWork = computed(() => {
    const d = this.inquiry();
    return !!d && (this.auth.isAdmin() || d.summary.agentId === this.auth.user()?.id);
  });
  protected readonly open = computed(() => ['NEW', 'CONTACTED'].includes(this.inquiry()?.summary.status ?? ''));
  protected readonly validPrice = computed(() => {
    const p = this.salePrice();
    return p != null && Number.isInteger(p) && p > 0 && p <= 10_000_000;
  });
  protected readonly commission = computed(() =>
    this.validPrice() ? commissionPreview(this.salePrice()!, this.inquiry()?.agentCommissionRate ?? null) : 0);

  protected readonly label = label;
  protected readonly formatPrice = formatPrice;
  protected readonly formatMoney = formatMoney;
  protected readonly formatRate = formatRate;
  protected readonly formatDate = formatDate;
  protected readonly statusClass = statusClass;

  constructor() {
    effect(() => void this.load(Number(this.id())));
  }

  private async load(id: number): Promise<void> {
    this.loading.set(true);
    try {
      this.show(await this.api.detail(id));
    } catch (e) {
      this.loadError.set(problemMessage(e, 'Could not load this inquiry.'));
    } finally {
      this.loading.set(false);
    }
  }

  private show(d: InquiryDetail): void {
    this.inquiry.set(d);
    if (this.salePrice() == null) this.salePrice.set(d.summary.listingPrice);
  }

  claim(): Promise<void> {
    return this.act(() => this.api.claim(this.inquiryId()), 'You claimed this inquiry.');
  }

  setStatus(status: 'CONTACTED' | 'CLOSED'): Promise<void> {
    return this.act(() => this.api.setStatus(this.inquiryId(), status), `Marked ${label(status).toLowerCase()}.`);
  }

  async reply(): Promise<void> {
    const body = this.replyText.trim();
    if (!body) return;
    await this.act(() => this.api.reply(this.inquiryId(), body), 'Reply sent. The customer will get it by email.');
    if (!this.error()) this.replyText = '';
  }

  async sell(): Promise<void> {
    if (!this.validPrice()) return;
    await this.act(async () => {
      this.sale.set(await this.api.sell(this.inquiryId(), this.salePrice()!));
      return this.api.detail(this.inquiryId());
    }, 'Sale recorded. The car is now marked as sold.');
    this.confirming.set(false);
  }

  private inquiryId(): number {
    return this.inquiry()!.summary.id;
  }

  private async act(call: () => Promise<InquiryDetail>, success: string): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set('');
    try {
      this.show(await call());
      this.notice.set(success);
    } catch (e) {
      this.error.set(problemMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
