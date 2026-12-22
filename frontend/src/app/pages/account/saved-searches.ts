import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Params, RouterLink } from '@angular/router';
import { problemMessage } from '../../core/format';
import { AccountApi, SavedSearch } from './account-api';
import { AccountNav } from './account-nav';

/** "make=BMW&make=Audi&priceMax=30000" → { make: ['BMW', 'Audi'], priceMax: '30000' } for routerLink. */
export const toQueryParams = (query: string): Params => {
  const params: Record<string, string | string[]> = {};
  new URLSearchParams(query).forEach((value, key) => {
    const prev = params[key];
    params[key] = prev === undefined ? value : ([] as string[]).concat(prev, value);
  });
  return params;
};

@Component({
  selector: 'app-saved-searches',
  imports: [RouterLink, AccountNav],
  template: `
    <section class="container page">
      <app-account-nav />
      <h1>Saved searches</h1>
      <p class="sr-only" aria-live="polite">{{ status() }}</p>
      @if (error()) {
        <p class="alert" role="alert">{{ error() }}</p>
      } @else if (searches() === null) {
        <p class="state">Loading saved searches…</p>
      } @else if (searches()!.length === 0) {
        <div class="state">
          <p>No saved searches yet. Set filters on the browse page and choose “Save search”.</p>
          <a class="btn btn-primary" routerLink="/cars">Browse cars</a>
        </div>
      } @else {
        <ul class="list">
          @for (s of rows(); track s.id) {
            <li class="panel row">
              <div>
                <a class="name" routerLink="/cars" [queryParams]="s.params">{{ s.name }}</a>
                <p class="muted">Saved {{ s.createdAt.slice(0, 10) }}</p>
              </div>
              <button class="btn btn-sm" type="button" (click)="remove(s)" [disabled]="busy() === s.id">
                Delete <span class="sr-only">saved search {{ s.name }}</span>
              </button>
            </li>
          }
        </ul>
      }
    </section>
  `,
  styles: `
    .list { list-style: none; margin: 0; padding: 0; display: grid; gap: .75rem; }
    .row { display: flex; justify-content: space-between; align-items: center; gap: 1rem; padding: 1rem; }
    .row p { margin: 0; font-size: .85rem; }
    .name { font-weight: 700; font-size: 1.05rem; }
  `,
})
export class SavedSearchesPage implements OnInit {
  private readonly api = inject(AccountApi);
  protected readonly searches = signal<SavedSearch[] | null>(null);
  protected readonly busy = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal('');
  /** Params are built once per list, not per change detection (routerLink compares by reference). */
  protected readonly rows = computed(() => this.searches()?.map((s) => ({ ...s, params: toQueryParams(s.query) })) ?? []);

  async ngOnInit(): Promise<void> {
    try {
      this.searches.set(await this.api.savedSearches());
    } catch (e) {
      this.error.set(problemMessage(e));
    }
  }

  async remove(s: SavedSearch): Promise<void> {
    this.busy.set(s.id);
    try {
      await this.api.deleteSearch(s.id);
      this.searches.update((list) => list?.filter((x) => x.id !== s.id) ?? null);
      this.status.set(`Deleted saved search ${s.name}.`);
    } catch (e) {
      this.error.set(problemMessage(e));
    } finally {
      this.busy.set(null);
    }
  }
}
