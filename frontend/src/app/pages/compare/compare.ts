import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatMiles, formatPrice, label } from '../../core/format';
import { ListingDetail } from '../../core/models';
import { CompareService } from '../../shared/compare.service';

const opt = (v: number | string | null, suffix = '') => (v == null ? '—' : `${v}${suffix}`);

const ROWS: [string, (d: ListingDetail) => string][] = [
  ['Price', (d) => formatPrice(d.price)],
  ['Year', (d) => String(d.year)],
  ['Mileage', (d) => formatMiles(d.mileage)],
  ['Condition', (d) => label(d.condition)],
  ['Body type', (d) => label(d.bodyType)],
  ['Fuel', (d) => label(d.fuel)],
  ['Transmission', (d) => label(d.transmission)],
  ['Drivetrain', (d) => label(d.drivetrain)],
  ['Engine', (d) => opt(d.engine)],
  ['Horsepower', (d) => opt(d.horsepower, ' hp')],
  ['MPG city / hwy', (d) => (d.mpgCity == null || d.mpgHwy == null ? '—' : `${d.mpgCity} / ${d.mpgHwy}`)],
  ['Seats', (d) => opt(d.seats)],
  ['Previous owners', (d) => opt(d.owners)],
  ['Accident-free', (d) => (d.accidentFree == null ? '—' : d.accidentFree ? 'Yes' : 'No')],
  ['Location', (d) => `${d.city}, ${d.state}`],
  ['Features', (d) => String(d.features.length)],
];

@Component({
  selector: 'app-compare',
  imports: [RouterLink],
  template: `
    <section class="container page">
      <h1>Compare cars</h1>
      @if (!compare.ids().length) {
        <div class="state">
          <p>Your compare list is empty. Open a car and choose “Add to compare” (up to 3 cars).</p>
          <a class="btn btn-primary" routerLink="/cars">Browse cars</a>
        </div>
      } @else if (cars.isLoading()) {
        <div class="skeleton" style="height: 400px"><span class="sr-only">Loading…</span></div>
      } @else if (cars.error()) {
        <div class="state" role="alert">
          <p>We could not load these cars. One of them may no longer be available.</p>
          <button class="btn" type="button" (click)="cars.reload()">Try again</button>
          <button class="btn" type="button" (click)="compare.clear()">Clear compare list</button>
        </div>
      } @else if (cars.value(); as list) {
        <div class="table-wrap">
          <table class="data">
            <caption class="sr-only">Side-by-side comparison of {{ list.length }} cars</caption>
            <thead>
              <tr>
                <td></td>
                @for (d of list; track d.id) {
                  <th scope="col">
                    @if (d.photos.length) {
                      <img [src]="d.photos[0].thumb" [alt]="d.title" width="640" height="400" loading="lazy">
                    }
                    <a [routerLink]="['/cars', d.id]">{{ d.title }}</a>
                    <button class="btn btn-sm" type="button" (click)="compare.remove(d.id)"
                            [attr.aria-label]="'Remove ' + d.title + ' from compare'">Remove</button>
                  </th>
                }
              </tr>
            </thead>
            <tbody>
              @for (r of rows; track r[0]) {
                <tr>
                  <th scope="row">{{ r[0] }}</th>
                  @for (d of list; track d.id) { <td>{{ r[1](d) }}</td> }
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (list.length < 3) { <p><a routerLink="/cars">Add another car</a></p> }
      }
    </section>
  `,
  styles: `
    table { min-width: 640px; }
    thead th { min-width: 200px; text-transform: none; letter-spacing: 0; font-size: 1rem; color: var(--ink); }
    thead img { width: 100%; max-width: 280px; height: auto; aspect-ratio: 16 / 10; object-fit: cover; border-radius: 8px; margin-bottom: .4rem; }
    thead a { display: block; font-weight: 700; margin-bottom: .4rem; }
    tbody th, thead td { position: sticky; left: 0; background: var(--surface); z-index: 1; min-width: 130px; }
  `,
})
export class ComparePage {
  protected readonly compare = inject(CompareService);
  protected readonly cars = httpResource<ListingDetail[]>(() => {
    const ids = this.compare.ids();
    return ids.length ? { url: '/api/listings/compare', params: { ids } } : undefined;
  });
  protected readonly rows = ROWS;
}
