import { HttpClient, httpResource } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, computed, inject, linkedSignal, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NgTemplateOutlet } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom, map } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { label, problemMessage } from '../../core/format';
import { FacetBucket, SearchResult } from '../../core/models';
import { ListingCard } from '../../shared/listing-card';
import { Pagination } from '../../shared/pagination';
import { US_STATES } from '../../shared/us-states';
import {
  ActiveFilter, Criteria, MultiKey, NumberKey, SORTS, activeFilters, clearFilters, fromParams, removeFilter,
  toApiParams, toParams, toggle, withChange,
} from './query';

const CHIP_GROUPS: { key: MultiKey; title: string }[] = [
  { key: 'bodyType', title: 'Body type' },
  { key: 'fuel', title: 'Fuel' },
  { key: 'transmission', title: 'Transmission' },
  { key: 'drivetrain', title: 'Drivetrain' },
  { key: 'condition', title: 'Condition' },
];

@Component({
  selector: 'app-browse',
  imports: [ListingCard, Pagination, NgTemplateOutlet],
  styleUrl: './browse.scss',
  template: `
    @let c = criteria();
    <section class="container page">
      <div class="head">
        <h1>Browse cars</h1>
        <p class="count" aria-live="polite">
          @if (result.hasValue()) { {{ total() }} {{ total() === 1 ? 'car' : 'cars' }} found } @else { &nbsp; }
        </p>
      </div>

      <form class="search" role="search" (submit)="$event.preventDefault(); setText('q', q.value.trim(), 0)">
        <label class="sr-only" for="q">Search by make, model or keyword</label>
        <input id="q" #q type="search" [value]="c.q" placeholder="Search make, model or keyword"
               (input)="setText('q', q.value)">
        <button class="btn btn-dark" type="submit">Search</button>
      </form>

      <div class="toolbar">
        @if (!wide()) {
          <button class="btn" type="button" (click)="openDrawer()" aria-haspopup="dialog">
            Filters ({{ active().length }})</button>
        }
        <div class="sort">
          <label for="sort">Sort by</label>
          <select id="sort" (change)="go(withChange(c, { sort: $any($event.target).value }))">
            @for (s of sorts; track s.value) { <option [value]="s.value" [selected]="s.value === c.sort">{{ s.label }}</option> }
          </select>
        </div>
        <button class="btn btn-sm" type="button" (click)="saveSearch()" [disabled]="saving()">Save this search</button>
      </div>
      @if (saveMsg(); as m) { <p class="alert" [class.alert-ok]="m.ok" role="status">{{ m.text }}</p> }

      @if (active().length) {
        <ul class="active" aria-label="Active filters">
          @for (f of active(); track f.key + f.value) {
            <li><button class="chip" type="button" (click)="remove(f)" [attr.aria-label]="'Remove filter ' + f.text">
              {{ f.text }} <span aria-hidden="true">&nbsp;×</span></button></li>
          }
          <li><button class="btn btn-sm" type="button" (click)="go(clearFilters(c))">Clear all</button></li>
        </ul>
      }

      <div class="layout">
        @if (wide()) {
          <aside class="panel" aria-labelledby="filters-title">
            <h2 id="filters-title">Filters</h2>
            <ng-container [ngTemplateOutlet]="filters" />
          </aside>
        }

        <div class="results">
          @if (result.isLoading()) {
            <ul class="grid" aria-hidden="true">
              @for (i of skeletons; track i) { <li class="skeleton sk"></li> }
            </ul>
          } @else if (result.error()) {
            <div class="state" role="alert">
              <p>We could not load cars right now.</p>
              <button class="btn" type="button" (click)="result.reload()">Try again</button>
            </div>
          } @else if (result.value(); as r) {
            @if (r.content.length) {
              <ul class="grid">
                @for (car of r.content; track car.id) { <li><app-listing-card [car]="car" /></li> }
              </ul>
              <app-pagination [page]="c.page" [total]="r.totalPages" />
            } @else {
              <div class="state">
                <h2>No cars match your search</h2>
                <p>Try removing a filter or searching for something broader.</p>
                <button class="btn btn-primary" type="button" (click)="go(clearFilters(c))">Clear filters</button>
                @if (c.page > 1) { <button class="btn" type="button" (click)="go(withChange(c, {}))">Go to page 1</button> }
              </div>
            }
          }
        </div>
      </div>
    </section>

    <dialog #drawer class="drawer" aria-labelledby="drawer-title" (close)="drawerOpen.set(false)">
      @if (drawerOpen()) {
        <div class="drawer-head">
          <h2 id="drawer-title">Filters</h2>
          <button class="btn btn-sm" type="button" (click)="drawer.close()">Close</button>
        </div>
        <ng-container [ngTemplateOutlet]="filters" />
        <button class="btn btn-primary done" type="button" (click)="drawer.close()">
          Show {{ total() }} {{ total() === 1 ? 'car' : 'cars' }}</button>
      }
    </dialog>

    <ng-template #filters>
      <fieldset>
        <legend>Make</legend>
        <div class="chips">
          @for (o of options('make'); track o.value) {
            <button class="chip" type="button" [attr.aria-pressed]="c.make.includes(o.value)" (click)="go(toggle(c, 'make', o.value))">
              {{ o.value }} <span class="n">{{ o.count }}</span></button>
          }
        </div>
      </fieldset>
      @if (c.make.length) {
        <fieldset>
          <legend>Model</legend>
          <div class="chips">
            @for (o of options('model'); track o.value) {
              <button class="chip" type="button" [attr.aria-pressed]="c.model.includes(o.value)" (click)="go(toggle(c, 'model', o.value))">
                {{ o.value }} <span class="n">{{ o.count }}</span></button>
            }
          </div>
        </fieldset>
      }
      @for (g of chipGroups; track g.key) {
        <fieldset>
          <legend>{{ g.title }}</legend>
          <div class="chips">
            @for (o of options(g.key); track o.value) {
              <button class="chip" type="button" [attr.aria-pressed]="c[g.key].includes(o.value)" (click)="go(toggle(c, g.key, o.value))">
                {{ label(o.value) }} <span class="n">{{ o.count }}</span></button>
            }
          </div>
        </fieldset>
      }
      <fieldset>
        <legend>Price (USD)</legend>
        <div class="pair">
          <div class="field"><label for="priceMin">Min price</label>
            <input id="priceMin" type="number" min="0" step="500" inputmode="numeric" [value]="c.priceMin ?? ''" (input)="setNumber('priceMin', $event)"></div>
          <div class="field"><label for="priceMax">Max price</label>
            <input id="priceMax" type="number" min="0" step="500" inputmode="numeric" [value]="c.priceMax ?? ''" (input)="setNumber('priceMax', $event)"></div>
        </div>
      </fieldset>
      <fieldset>
        <legend>Year</legend>
        <div class="pair">
          <div class="field"><label for="yearMin">From year</label>
            <input id="yearMin" type="number" min="1950" max="2100" inputmode="numeric" [value]="c.yearMin ?? ''" (input)="setNumber('yearMin', $event)"></div>
          <div class="field"><label for="yearMax">To year</label>
            <input id="yearMax" type="number" min="1950" max="2100" inputmode="numeric" [value]="c.yearMax ?? ''" (input)="setNumber('yearMax', $event)"></div>
        </div>
      </fieldset>
      <div class="field">
        <label for="mileageMax">Max mileage (mi)</label>
        <input id="mileageMax" type="number" min="0" step="1000" inputmode="numeric" [value]="c.mileageMax ?? ''" (input)="setNumber('mileageMax', $event)">
      </div>
      <div class="field">
        <label for="state">State</label>
        <select id="state" (change)="go(withChange(c, { state: $any($event.target).value }))">
          <option value="" [selected]="!c.state">Any state</option>
          @for (s of states; track s[0]) { <option [value]="s[0]" [selected]="s[0] === c.state">{{ s[1] }}</option> }
        </select>
      </div>
    </ng-template>
  `,
})
export class BrowsePage {
  private readonly router = inject(Router);
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly drawer = viewChild.required<ElementRef<HTMLDialogElement>>('drawer');

  protected readonly criteria = toSignal(inject(ActivatedRoute).queryParamMap.pipe(map(fromParams)), { requireSync: true });
  protected readonly result = httpResource<SearchResult>(() => ({ url: '/api/listings', params: toApiParams(this.criteria()) }));
  // value() throws while the resource is in an error state, hence the hasValue() guards.
  protected readonly total = computed(() => (this.result.hasValue() ? this.result.value().totalElements : 0));
  /** Facets from the last good response, so the filter panel does not flicker while a new page loads. */
  private readonly facets = linkedSignal<SearchResult | undefined, Record<string, FacetBucket[]>>({
    source: () => (this.result.hasValue() ? this.result.value() : undefined),
    computation: (r, prev) => r?.facets ?? prev?.value ?? {},
  });
  protected readonly active = computed(() => activeFilters(this.criteria()));

  private readonly media = matchMedia('(min-width: 1024px)');
  protected readonly wide = signal(this.media.matches);
  protected readonly drawerOpen = signal(false);
  protected readonly saving = signal(false);
  protected readonly saveMsg = signal<{ ok: boolean; text: string } | null>(null);

  protected readonly sorts = SORTS;
  protected readonly chipGroups = CHIP_GROUPS;
  protected readonly states = US_STATES;
  protected readonly skeletons = Array.from({ length: 6 }, (_, i) => i);
  protected readonly label = label;
  protected readonly toggle = toggle;
  protected readonly withChange = withChange;
  protected readonly clearFilters = clearFilters;
  private timers: Record<string, ReturnType<typeof setTimeout>> = {};

  constructor() {
    const onChange = (e: MediaQueryListEvent) => {
      this.wide.set(e.matches);
      if (e.matches) this.drawer().nativeElement.close();
    };
    this.media.addEventListener('change', onChange);
    inject(DestroyRef).onDestroy(() => {
      this.media.removeEventListener('change', onChange);
      Object.values(this.timers).forEach(clearTimeout);
    });
  }

  go(c: Criteria): void {
    void this.router.navigate([], { queryParams: toParams(c) });
  }

  /** Facet options plus any selected value the facets no longer list, so it can still be deselected. */
  options(key: MultiKey): FacetBucket[] {
    const buckets = this.facets()[key] ?? [];
    const missing = this.criteria()[key].filter((v) => !buckets.some((b) => b.value === v));
    return [...buckets, ...missing.map((value) => ({ value, count: 0 }))];
  }

  setText(key: 'q', value: string, delay = 400): void {
    // Not trimmed here: the URL feeds the input back, and trimming mid-typing eats the space ("honda " → "honda").
    this.debounce(key, delay, () => this.go(withChange(this.criteria(), { [key]: value })));
  }

  setNumber(key: NumberKey, e: Event): void {
    const v = (e.target as HTMLInputElement).value;
    const n = v === '' ? null : Math.max(0, Math.floor(Number(v)));
    this.debounce(key, 500, () => this.go(withChange(this.criteria(), { [key]: Number.isFinite(n) ? n : null })));
  }

  remove(f: ActiveFilter): void {
    this.go(removeFilter(this.criteria(), f));
  }

  openDrawer(): void {
    this.drawerOpen.set(true);
    this.drawer().nativeElement.showModal();
  }

  async saveSearch(): Promise<void> {
    const c = this.criteria();
    // Criteria, not the current page: a saved search always opens on page 1.
    const tree = this.router.createUrlTree(['/cars'], { queryParams: toParams({ ...c, q: c.q.trim(), page: 1 }) });
    const query = this.router.serializeUrl(tree).split('?')[1] ?? '';
    if (!this.auth.loggedIn()) {
      await this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    const name = (this.active().map((f) => f.text).join(', ') || 'All cars').slice(0, 80);
    this.saving.set(true);
    this.saveMsg.set(null);
    try {
      await firstValueFrom(this.http.post('/api/me/saved-searches', { name, query }));
      this.saveMsg.set({ ok: true, text: `Search saved as “${name}”. Find it under My account.` });
    } catch (e) {
      this.saveMsg.set({ ok: false, text: problemMessage(e, 'Could not save this search. Please try again.') });
    } finally {
      this.saving.set(false);
    }
  }

  private debounce(key: string, delay: number, fn: () => void): void {
    clearTimeout(this.timers[key]);
    this.timers[key] = setTimeout(fn, delay);
  }
}
