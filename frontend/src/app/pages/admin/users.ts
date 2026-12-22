import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { label, problemMessage } from '../../core/format';
import { Page, Role } from '../../core/models';
import { AdminApi, AdminUser } from './admin-api';
import { AdminNav } from './admin-nav';

/** Editable copy of a row; commission is shown in percent. */
interface Draft { role: Role; percent: number | null; enabled: boolean; state: string; error: boolean }

const ROLES: Role[] = ['CUSTOMER', 'AGENT', 'ADMIN'];

@Component({
  selector: 'app-users',
  imports: [FormsModule, AdminNav],
  template: `
    <section class="container page">
      <app-admin-nav />
      <div class="head"><h1>Users</h1></div>
      <form class="filters" role="search" (ngSubmit)="load(0)">
        <div class="field">
          <label for="q">Search name or email</label>
          <input id="q" name="q" type="search" [(ngModel)]="q" maxlength="100">
        </div>
        <div class="field">
          <label for="role">Role</label>
          <select id="role" name="role" [(ngModel)]="role" (ngModelChange)="load(0)">
            <option value="">All roles</option>
            @for (r of roles; track r) { <option [value]="r">{{ label(r) }}</option> }
          </select>
        </div>
        <button class="btn" type="submit">Search</button>
      </form>
      @if (error()) { <p class="alert" role="alert">{{ error() }}</p> }
      @if (!data()) {
        <p class="state">Loading users…</p>
      } @else if (data()!.content.length === 0) {
        <p class="state">No users match.</p>
      } @else {
        <div class="table-wrap">
          <table class="data">
            <caption class="sr-only">Users</caption>
            <thead><tr><th scope="col">User</th><th scope="col">Role</th><th scope="col">Commission</th><th scope="col">Enabled</th><th scope="col"><span class="sr-only">Save</span></th></tr></thead>
            <tbody>
              @for (u of data()!.content; track u.id) {
                @let d = drafts()[u.id];
                @let self = u.id === auth.user()?.id;
                <tr>
                  <td><strong>{{ u.fullName }}</strong><br><span class="muted">{{ u.email }}</span></td>
                  <td>
                    <label class="sr-only" [for]="'role-' + u.id">Role for {{ u.email }}</label>
                    <select [id]="'role-' + u.id" [(ngModel)]="d.role" [disabled]="self">
                      @for (r of roles; track r) { <option [value]="r">{{ label(r) }}</option> }
                    </select>
                  </td>
                  <td>
                    @if (d.role === 'AGENT') {
                      <label class="sr-only" [for]="'rate-' + u.id">Commission percent for {{ u.email }}</label>
                      <span class="pct"><input [id]="'rate-' + u.id" type="number" min="0" max="50" step="0.01" [(ngModel)]="d.percent">%</span>
                    } @else { <span class="muted">n/a</span> }
                  </td>
                  <td>
                    <label class="check"><input type="checkbox" [(ngModel)]="d.enabled" [disabled]="self">
                      <span class="sr-only">Account enabled for {{ u.email }}</span></label>
                  </td>
                  <td>
                    <button class="btn btn-sm" type="button" (click)="save(u)">Save <span class="sr-only">{{ u.email }}</span></button>
                    <span class="row-state" [class.reason]="d.error" aria-live="polite">{{ d.state }}</span>
                  </td>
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
  styleUrl: '../staff/staff-table.scss',
  styles: `
    select { min-width: 130px; }
    .pct { display: inline-flex; align-items: center; gap: .3rem; input { width: 90px; } }
    .row-state { display: block; font-size: .85rem; margin-top: .3rem; }
  `,
})
export class UsersPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(AdminApi);
  protected readonly roles = ROLES;
  protected readonly label = label;
  protected q = '';
  protected role = '';
  protected readonly data = signal<Page<AdminUser> | null>(null);
  protected readonly drafts = signal<Record<number, Draft>>({});
  protected readonly error = signal<string | null>(null);
  private seq = 0;

  ngOnInit(): void {
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    const n = ++this.seq;
    this.error.set(null);
    try {
      const res = await this.api.users(this.q, this.role, page);
      if (n !== this.seq) return;
      this.drafts.set(Object.fromEntries(res.content.map((u) => [u.id, draftOf(u)])));
      this.data.set(res);
    } catch (e) {
      if (n === this.seq) this.error.set(problemMessage(e));
    }
  }

  async save(u: AdminUser): Promise<void> {
    const d = this.drafts()[u.id];
    if (d.role === 'AGENT' && d.percent != null && (d.percent < 0 || d.percent > 50)) {
      this.patch(u.id, { state: 'Commission must be between 0 and 50%.', error: true });
      return;
    }
    this.patch(u.id, { state: 'Saving…', error: false });
    try {
      const saved = await this.api.updateUser(u.id, {
        role: d.role,
        // Percent UI → stored fraction, rounded to the column's 4 decimals.
        commissionRate: d.role === 'AGENT' && d.percent != null ? Math.round(d.percent * 100) / 10000 : null,
        enabled: d.enabled,
      });
      this.patch(u.id, { ...draftOf(saved), state: 'Saved', error: false });
    } catch (e) {
      this.patch(u.id, { state: problemMessage(e), error: true });
    }
  }

  private patch(id: number, p: Partial<Draft>): void {
    this.drafts.update((all) => ({ ...all, [id]: { ...all[id], ...p } }));
  }
}

export const draftOf = (u: AdminUser): Draft => ({
  role: u.role,
  percent: u.commissionRate == null ? null : Math.round(u.commissionRate * 10000) / 100,
  enabled: u.enabled,
  state: '',
  error: false,
});
