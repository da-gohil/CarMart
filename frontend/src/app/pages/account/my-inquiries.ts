import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Page } from '../../core/models';
import { formatDate, label, problemMessage } from '../../core/format';
import { InquiryApi } from '../staff/inquiry-api';
import { MyInquiry, statusClass } from '../staff/inquiry.models';
import { AccountNav } from './account-nav';

@Component({
  selector: 'app-my-inquiries',
  imports: [RouterLink, AccountNav],
  styles: `
    .list { display: grid; gap: 1rem; padding: 0; list-style: none; }
    .head { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; justify-content: space-between; }
    .head h2 { font-size: 1.1rem; margin: 0; }
    .reply { border-left: 3px solid var(--line); padding-left: .75rem; margin-top: .75rem; white-space: pre-line; }
    .msg { white-space: pre-line; }
    .pager { display: flex; gap: .5rem; align-items: center; justify-content: center; margin-top: 1rem; }
  `,
  template: `
    <section class="container page">
      <app-account-nav />
      <h1>My inquiries</h1>
      @if (loading()) {
        <p class="state" role="status">Loading your inquiries…</p>
      } @else if (error()) {
        <p class="alert" role="alert">{{ error() }} <button class="btn btn-sm" type="button" (click)="load(pageNo())">Retry</button></p>
      } @else if (data(); as d) {
        @if (d.content.length === 0) {
          <div class="state">
            <p>You haven't sent any inquiries yet.</p>
            <a class="btn btn-primary" routerLink="/cars">Browse cars</a>
          </div>
        } @else {
          <ul class="list">
            @for (i of d.content; track i.id) {
              <li class="panel">
                <div class="head">
                  <h2><a [routerLink]="['/cars', i.listingId]">{{ i.listingTitle }}</a></h2>
                  <span class="badge" [class]="statusClass(i.status)">{{ label(i.status) }}</span>
                </div>
                <p class="muted">Sent {{ formatDate(i.createdAt) }}</p>
                <p class="msg">{{ i.message }}</p>
                @for (r of i.replies; track $index) {
                  <div class="reply">
                    <p class="muted"><strong>{{ r.authorName }}</strong> replied {{ formatDate(r.createdAt) }}</p>
                    <p>{{ r.body }}</p>
                  </div>
                } @empty {
                  <p class="muted">No reply yet. An agent will be in touch soon.</p>
                }
              </li>
            }
          </ul>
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
export class MyInquiriesPage {
  private readonly api = inject(InquiryApi);
  protected readonly data = signal<Page<MyInquiry> | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly pageNo = signal(0);
  protected readonly label = label;
  protected readonly formatDate = formatDate;
  protected readonly statusClass = statusClass;

  constructor() {
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    this.pageNo.set(page);
    this.loading.set(true);
    this.error.set(null);
    try {
      this.data.set(await this.api.myInquiries(page));
    } catch (e) {
      this.error.set(problemMessage(e, 'Could not load your inquiries.'));
    } finally {
      this.loading.set(false);
    }
  }
}
