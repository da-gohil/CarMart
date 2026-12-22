import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatMiles, formatPrice, problemMessage } from '../../core/format';
import { ListingCard } from '../../core/models';
import { FavoritesService } from '../../shared/favorites.service';
import { AccountApi } from './account-api';
import { AccountNav } from './account-nav';

@Component({
  selector: 'app-dream-list',
  imports: [RouterLink, AccountNav],
  template: `
    <section class="container page">
      <app-account-nav />
      <h1>Dream list</h1>
      <p class="sr-only" aria-live="polite">{{ status() }}</p>
      @if (error()) {
        <p class="alert" role="alert">{{ error() }}</p>
      } @else if (cars() === null) {
        <p class="state">Loading your dream list…</p>
      } @else if (cars()!.length === 0) {
        <div class="state">
          <p>No saved cars yet. Tap the heart on any car to keep it here.</p>
          <a class="btn btn-primary" routerLink="/cars">Browse cars</a>
        </div>
      } @else {
        <ul class="grid">
          @for (car of cars(); track car.id) {
            <li class="card fav">
              <a [routerLink]="['/cars', car.id]" class="photo">
                @if (car.photos[0]) {
                  <img [src]="car.photos[0]" [alt]="car.title" loading="lazy" width="640" height="400">
                } @else {
                  <span class="nophoto">No photo</span>
                }
                @if (car.status === 'SOLD') { <span class="badge badge-accent">Sold</span> }
                @if (car.status === 'RESERVED') { <span class="badge badge-warn">Reserved</span> }
              </a>
              <div class="body">
                <h2><a [routerLink]="['/cars', car.id]">{{ car.title }}</a></h2>
                <p class="price">{{ formatPrice(car.price) }}</p>
                <p class="muted">{{ formatMiles(car.mileage) }} · {{ car.city }}, {{ car.state }}</p>
                <button class="btn btn-sm" type="button" (click)="remove(car)" [disabled]="busy() === car.id">
                  Remove <span class="sr-only">{{ car.title }} from dream list</span>
                </button>
              </div>
            </li>
          }
        </ul>
        @if (totalPages() > 1) {
          <nav class="pager" aria-label="Pages">
            <button class="btn btn-sm" type="button" [disabled]="page() === 0" (click)="load(page() - 1)">Previous</button>
            <span>Page {{ page() + 1 }} of {{ totalPages() }}</span>
            <button class="btn btn-sm" type="button" [disabled]="page() + 1 >= totalPages()" (click)="load(page() + 1)">Next</button>
          </nav>
        }
      }
    </section>
  `,
  styles: `
    .grid { list-style: none; padding: 0; margin: 0; display: grid; gap: 1rem; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); }
    .fav { overflow: hidden; display: flex; flex-direction: column; }
    .photo { position: relative; display: block; aspect-ratio: 16 / 10; background: #e9eaee; }
    .photo img { width: 100%; height: 100%; object-fit: cover; }
    .photo .badge { position: absolute; top: .6rem; left: .6rem; }
    .nophoto { display: grid; place-items: center; height: 100%; color: var(--muted); }
    .body { padding: .9rem 1rem 1rem; display: grid; gap: .25rem; }
    h2 { font-size: 1.05rem; margin: 0; a { text-decoration: none; } }
    .price { font-weight: 700; font-size: 1.15rem; margin: 0; }
    .body p { margin: 0; }
    .body .btn { justify-self: start; margin-top: .5rem; }
    .pager { display: flex; gap: 1rem; align-items: center; justify-content: center; margin-top: 1.5rem; }
  `,
})
export class DreamListPage implements OnInit {
  private readonly api = inject(AccountApi);
  private readonly favorites = inject(FavoritesService);
  protected readonly formatPrice = formatPrice;
  protected readonly formatMiles = formatMiles;
  protected readonly cars = signal<ListingCard[] | null>(null);
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly busy = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal('');

  ngOnInit(): void {
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    try {
      const res = await this.api.favorites(page);
      this.cars.set(res.content);
      this.page.set(res.page);
      this.totalPages.set(res.totalPages);
    } catch (e) {
      this.error.set(problemMessage(e));
    }
  }

  async remove(car: ListingCard): Promise<void> {
    this.busy.set(car.id);
    try {
      await this.favorites.remove(car.id);
      this.cars.update((list) => list?.filter((c) => c.id !== car.id) ?? null);
      this.status.set(`${car.title} removed from your dream list.`);
    } catch (e) {
      this.error.set(problemMessage(e));
    } finally {
      this.busy.set(null);
    }
  }
}
