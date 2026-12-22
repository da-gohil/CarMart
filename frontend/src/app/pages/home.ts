import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { label } from '../core/format';
import { SearchResult } from '../core/models';
import { ListingCard } from '../shared/listing-card';

@Component({
  selector: 'app-home',
  imports: [RouterLink, ListingCard],
  template: `
    <section class="hero">
      <div class="container">
        <h1>Find your next car</h1>
        <p>Inspected pre-owned cars with clear prices. Browse, compare, and talk to our sales team.</p>
        <form role="search" (submit)="$event.preventDefault(); search(q.value)">
          <label class="sr-only" for="home-q">Search by make, model or body type</label>
          <input id="home-q" #q type="search" placeholder="Search make, model or body type">
          <button class="btn btn-primary" type="submit">Search</button>
        </form>
      </div>
    </section>

    <section class="container page">
      <h2>Shop by body type</h2>
      <ul class="tiles">
        @for (b of bodyTypes; track b) {
          <li><a class="panel" routerLink="/cars" [queryParams]="{ bodyType: b }">{{ label(b) }}</a></li>
        }
      </ul>

      <div class="row">
        <h2>Recently added</h2>
        <a routerLink="/cars" [queryParams]="{ sort: 'newest' }">See all cars</a>
      </div>
      @if (recent.isLoading()) {
        <ul class="grid" aria-hidden="true">@for (i of [1, 2, 3, 4]; track i) { <li class="skeleton sk"></li> }</ul>
      } @else if (recent.error()) {
        <div class="state" role="alert">
          <p>We could not load the latest cars.</p>
          <button class="btn" type="button" (click)="recent.reload()">Try again</button>
        </div>
      } @else {
        <ul class="grid">
          @for (car of recent.value()?.content; track car.id) { <li><app-listing-card [car]="car" /></li> }
        </ul>
      }
    </section>
  `,
  styles: `
    .hero { background: var(--brand); color: #fff; padding: 3rem 0; }
    .hero h1 { font-size: clamp(1.8rem, 5vw, 3rem); }
    .hero p { color: #c9ccd3; max-width: 40rem; }
    form { display: flex; gap: .5rem; max-width: 40rem; margin-top: 1.25rem; }
    ul { list-style: none; padding: 0; margin: 0 0 2rem; }
    .tiles { display: grid; gap: .6rem; grid-template-columns: repeat(auto-fill, minmax(140px, 1fr)); }
    .tiles a { display: block; text-align: center; font-weight: 600; text-decoration: none; padding: 1rem; }
    .tiles a:hover { border-color: var(--ink); }
    .row { display: flex; justify-content: space-between; align-items: baseline; gap: 1rem; }
    .grid { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); }
    .sk { height: 340px; }
  `,
})
export class HomePage {
  private readonly router = inject(Router);
  protected readonly recent = httpResource<SearchResult>(() => ({ url: '/api/listings', params: { sort: 'newest', size: 8 } }));
  protected readonly bodyTypes = ['SUV', 'SEDAN', 'PICKUP', 'COUPE', 'CONVERTIBLE', 'HATCHBACK', 'WAGON', 'MINIVAN'];
  protected readonly label = label;

  search(q: string): void {
    void this.router.navigate(['/cars'], { queryParams: q.trim() ? { q: q.trim() } : {} });
  }
}
