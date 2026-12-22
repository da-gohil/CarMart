import { HttpErrorResponse, httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { formatMiles, formatPrice, label } from '../../core/format';
import { ListingCard as Card, ListingDetail } from '../../core/models';
import { COMPARE_MAX, CompareService } from '../../shared/compare.service';
import { FavoriteButton } from '../../shared/favorite-button';
import { ListingCard, STATUS_BADGE } from '../../shared/listing-card';
import { Gallery } from './gallery';
import { InquiryForm } from './inquiry-form';
import { PaymentCalculator } from './payment-calculator';

/** Key specs as label/value rows; rows with no value (e.g. MPG for an EV) are left out. */
export function specRows(d: ListingDetail): [string, string][] {
  const rows: [string, string | null][] = [
    ['Year', String(d.year)],
    ['Mileage', formatMiles(d.mileage)],
    ['Condition', label(d.condition)],
    ['Body type', label(d.bodyType)],
    ['Fuel', label(d.fuel)],
    ['Transmission', label(d.transmission)],
    ['Drivetrain', label(d.drivetrain)],
    ['Engine', d.engine],
    ['Horsepower', d.horsepower == null ? null : `${d.horsepower} hp`],
    ['MPG city / hwy', d.mpgCity == null || d.mpgHwy == null ? null : `${d.mpgCity} / ${d.mpgHwy}`],
    ['Seats', d.seats == null ? null : String(d.seats)],
    ['Previous owners', d.owners == null ? null : String(d.owners)],
    ['Accident-free', d.accidentFree == null ? null : d.accidentFree ? 'Yes' : 'No'],
    ['Exterior color', d.exteriorColor],
    ['Interior color', d.interiorColor],
    ['VIN', d.vin],
  ];
  return rows.filter((r): r is [string, string] => !!r[1]);
}

@Component({
  selector: 'app-detail',
  imports: [RouterLink, Gallery, FavoriteButton, InquiryForm, PaymentCalculator, ListingCard],
  styleUrl: './detail.scss',
  template: `
    <div class="container page">
      @if (listing.isLoading()) {
        <div class="skeleton" style="height: 420px" aria-busy="true"><span class="sr-only">Loading car details…</span></div>
      } @else if (notFound()) {
        <section class="state">
          <h1>Car not found</h1>
          <p>This car may have been removed or the link is wrong.</p>
          <a class="btn btn-primary" routerLink="/cars">Browse all cars</a>
        </section>
      } @else if (listing.error()) {
        <section class="state" role="alert">
          <h1>Something went wrong</h1>
          <p>We could not load this car.</p>
          <button class="btn" type="button" (click)="listing.reload()">Try again</button>
        </section>
      } @else if (listing.value(); as d) {
        <nav aria-label="Breadcrumb" class="crumbs muted"><a routerLink="/cars">Browse cars</a> › {{ d.make }}</nav>
        <article class="layout" [class.sold]="d.status === 'SOLD'">
          <div class="main">
            <app-gallery [photos]="d.photos" [title]="d.title" />

            <header class="headline">
              <div class="badges">
                @if (badge(d.status); as b) { <span class="badge badge-warn">{{ b }}</span> }
                @if (d.condition !== 'USED') { <span class="badge badge-ok">{{ label(d.condition) }}</span> }
              </div>
              <h1>{{ d.title }}</h1>
              <p class="price">{{ price(d.price) }}</p>
              <p class="muted">{{ miles(d.mileage) }} · {{ d.city }}, {{ d.state }}</p>
              <div class="actions">
                <app-favorite-button [listingId]="d.id" [title]="d.title" />
                @if (d.status !== 'SOLD' || compare.has(d.id)) {
                <button class="btn" type="button" [attr.aria-pressed]="compare.has(d.id)" (click)="toggleCompare(d.id)">
                  {{ compare.has(d.id) ? 'Remove from compare' : 'Add to compare' }}</button>
                }
                @if (compare.ids().length) { <a class="btn btn-sm" routerLink="/compare">Compare ({{ compare.ids().length }})</a> }
              </div>
              <p class="muted" role="status">{{ compareMsg() }}</p>
            </header>

            @if (d.status === 'SOLD') {
              <p class="alert" role="status"><strong>This car has been sold.</strong> Browse similar cars below.</p>
            }

            <section aria-labelledby="specs-title">
              <h2 id="specs-title">Key specs</h2>
              <dl class="specs">
                @for (r of specs(); track r[0]) { <div><dt>{{ r[0] }}</dt><dd>{{ r[1] }}</dd></div> }
              </dl>
            </section>

            @if (d.features.length) {
              <section aria-labelledby="features-title">
                <h2 id="features-title">Features</h2>
                <ul class="features">@for (f of d.features; track f) { <li>{{ f }}</li> }</ul>
              </section>
            }
            @if (d.description) {
              <section aria-labelledby="desc-title">
                <h2 id="desc-title">Description</h2>
                <p class="desc">{{ d.description }}</p>
              </section>
            }
          </div>

          @if (d.status !== 'SOLD') {
            <aside class="side">
              <app-inquiry-form [listingId]="d.id" [carTitle]="d.title" />
              @if (d.price != null) { <app-payment-calculator [price]="d.price" /> }
            </aside>
          }
        </article>

        @if (similar.hasValue() && similar.value().length) {
          <section aria-labelledby="similar-title" class="similar">
            <h2 id="similar-title">Similar cars</h2>
            <ul class="grid">@for (c of similar.value(); track c.id) { <li><app-listing-card [car]="c" /></li> }</ul>
          </section>
        }
      }
    </div>
  `,
})
export class DetailPage {
  readonly id = input.required<string>();
  protected readonly compare = inject(CompareService);
  protected readonly listing = httpResource<ListingDetail>(() => `/api/listings/${encodeURIComponent(this.id())}`);
  protected readonly similar = httpResource<Card[]>(() => `/api/listings/${encodeURIComponent(this.id())}/similar`);
  protected readonly notFound = computed(() => {
    const e = this.listing.error();
    return e instanceof HttpErrorResponse && (e.status === 404 || e.status === 400);
  });
  protected readonly specs = computed(() => {
    return this.listing.hasValue() ? specRows(this.listing.value()) : [];
  });
  protected readonly compareMsg = signal('');
  protected readonly label = label;
  protected readonly price = formatPrice;
  protected readonly miles = formatMiles;
  protected readonly badge = (s: string) => STATUS_BADGE[s];

  constructor() {
    const title = inject(Title);
    effect(() => {
      if (this.listing.hasValue()) title.setTitle(`${this.listing.value().title} · CarMart`);
    });
  }

  toggleCompare(id: number): void {
    if (this.compare.has(id)) {
      this.compare.remove(id);
      this.compareMsg.set('Removed from compare.');
    } else {
      this.compareMsg.set(this.compare.add(id) ? 'Added to compare.' : `You can compare up to ${COMPARE_MAX} cars. Remove one first.`);
    }
  }
}
