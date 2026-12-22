import { Component, computed, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatMiles, formatPrice, label } from '../core/format';
import { ListingCard as Card } from '../core/models';
import { FavoriteButton } from './favorite-button';

export const STATUS_BADGE: Record<string, string> = { RESERVED: 'Reserved', SOLD: 'Sold' };

@Component({
  selector: 'app-listing-card',
  imports: [RouterLink, FavoriteButton],
  template: `
    @let c = car();
    <article class="card">
      <div class="photo">
        @if (c.photos.length) {
          <img [src]="c.photos[index()]" [alt]="c.title" width="640" height="400" loading="lazy">
        } @else {
          <div class="none" role="img" [attr.aria-label]="c.title + ' (no photo yet)'">No photo yet</div>
        }
        <div class="badges">
          @if (statusBadge()) { <span class="badge badge-warn">{{ statusBadge() }}</span> }
          @if (c.condition !== 'USED') { <span class="badge badge-ok">{{ label(c.condition) }}</span> }
        </div>
        <app-favorite-button class="fav" [listingId]="c.id" [title]="c.title" />
        @if (c.photos.length > 1) {
          <div class="carousel">
            <button type="button" (click)="step(-1)" [attr.aria-label]="'Previous photo of ' + c.title">‹</button>
            <span>{{ index() + 1 }} / {{ c.photos.length }}</span>
            <button type="button" (click)="step(1)" [attr.aria-label]="'Next photo of ' + c.title">›</button>
          </div>
        }
      </div>
      <div class="body">
        <p class="muted year">{{ c.year }}</p>
        <h3><a [routerLink]="['/cars', c.id]">{{ c.title }}</a></h3>
        <p class="price">{{ price() }}</p>
        <ul class="facts muted">
          <li>{{ miles(c.mileage) }}</li><li>{{ label(c.fuel) }}</li><li>{{ label(c.transmission) }}</li>
          <li>{{ c.city }}, {{ c.state }}</li>
        </ul>
      </div>
    </article>
  `,
  styles: `
    article { position: relative; overflow: hidden; height: 100%; }
    .photo { position: relative; aspect-ratio: 16 / 10; background: #e9eaee; }
    img, .none { width: 100%; height: 100%; object-fit: cover; }
    .none { display: grid; place-items: center; color: var(--muted); }
    .badges { position: absolute; top: .6rem; left: .6rem; display: flex; gap: .3rem; }
    .fav, .carousel { position: absolute; z-index: 2; }
    .fav { top: .4rem; right: .4rem; }
    .carousel { bottom: .5rem; right: .5rem; display: flex; align-items: center; gap: .2rem; padding: 0 .2rem;
      background: rgb(0 0 0 / 60%); color: #fff; border-radius: 999px; font-size: .8rem; }
    .carousel button { width: 36px; height: 36px; border: 0; background: none; color: #fff; font-size: 1.3rem; cursor: pointer; }
    .body { padding: .8rem 1rem 1rem; }
    .year { margin: 0; font-size: .85rem; }
    h3 { font-size: 1.05rem; margin: 0 0 .3rem; }
    h3 a { text-decoration: none; }
    /* The title link covers the whole card; the buttons above sit on top of it. */
    h3 a::after { content: ''; position: absolute; inset: 0; z-index: 1; }
    h3 a:focus-visible { box-shadow: none; }
    article:has(h3 a:focus-visible) { box-shadow: var(--focus); }
    .price { font-size: 1.2rem; font-weight: 800; margin: 0 0 .4rem; }
    .facts { display: flex; flex-wrap: wrap; gap: .2rem .9rem; list-style: none; padding: 0; margin: 0; font-size: .85rem; }
  `,
})
export class ListingCard {
  readonly car = input.required<Card>();
  protected readonly index = signal(0);
  protected readonly price = computed(() => formatPrice(this.car().price));
  protected readonly statusBadge = computed(() => STATUS_BADGE[this.car().status]);
  protected readonly label = label;
  protected readonly miles = formatMiles;

  step(d: number): void {
    const n = this.car().photos.length;
    this.index.set((this.index() + d + n) % n);
  }
}
