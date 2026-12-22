import { Component, OnInit, inject, input, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { label, problemMessage } from '../../core/format';
import { ListingDetail, Problem } from '../../core/models';
import {
  BODY_TYPES, CONDITIONS, DRIVETRAINS, FUELS, ListingApi, ListingFormBody, StaffListingView, TRANSMISSIONS, statusBadge,
} from './listing-api';
import { StaffNav } from './staff-nav';

const US_STATES = ['AL', 'AK', 'AZ', 'AR', 'CA', 'CO', 'CT', 'DE', 'DC', 'FL', 'GA', 'HI', 'ID', 'IL', 'IN', 'IA', 'KS',
  'KY', 'LA', 'ME', 'MD', 'MA', 'MI', 'MN', 'MS', 'MO', 'MT', 'NE', 'NV', 'NH', 'NJ', 'NM', 'NY', 'NC', 'ND', 'OH', 'OK',
  'OR', 'PA', 'RI', 'SC', 'SD', 'TN', 'TX', 'UT', 'VT', 'VA', 'WA', 'WV', 'WI', 'WY'];
const MAX_YEAR = new Date().getFullYear() + 1;

export const splitFeatures = (text: string): string[] =>
  text.split(/[\n,]/).map((f) => f.trim()).filter((f) => f.length > 0);

/** At most 40 features, each at most 60 characters (mirrors ListingForm). */
const featuresValidator = (c: AbstractControl): ValidationErrors | null => {
  const items = splitFeatures(c.value ?? '');
  if (items.length > 40) return { features: 'At most 40 features' };
  const long = items.find((f) => f.length > 60);
  return long ? { features: `“${long.slice(0, 20)}…” is longer than 60 characters` } : null;
};

type Kind = 'text' | 'number' | 'select' | 'textarea';
interface FieldDef { name: string; label: string; kind: Kind; options?: string[]; hint?: string; wide?: boolean }

/** Rendered in this order; validators live on the form controls below. */
const FIELDS: FieldDef[] = [
  { name: 'vin', label: 'VIN', kind: 'text', hint: '17 characters, no I, O or Q; cannot be changed later' },
  { name: 'make', label: 'Make', kind: 'text' },
  { name: 'model', label: 'Model', kind: 'text' },
  { name: 'trim', label: 'Trim (optional)', kind: 'text' },
  { name: 'year', label: 'Year', kind: 'number' },
  { name: 'mileage', label: 'Mileage (mi)', kind: 'number' },
  { name: 'price', label: 'Price (USD)', kind: 'number', hint: 'Leave empty for “Call for price”' },
  { name: 'condition', label: 'Condition', kind: 'select', options: CONDITIONS },
  { name: 'bodyType', label: 'Body type', kind: 'select', options: BODY_TYPES },
  { name: 'fuel', label: 'Fuel', kind: 'select', options: FUELS },
  { name: 'transmission', label: 'Transmission', kind: 'select', options: TRANSMISSIONS },
  { name: 'drivetrain', label: 'Drivetrain', kind: 'select', options: DRIVETRAINS },
  { name: 'exteriorColor', label: 'Exterior color', kind: 'text' },
  { name: 'interiorColor', label: 'Interior color', kind: 'text' },
  { name: 'engine', label: 'Engine', kind: 'text' },
  { name: 'horsepower', label: 'Horsepower', kind: 'number' },
  { name: 'mpgCity', label: 'MPG city', kind: 'number' },
  { name: 'mpgHwy', label: 'MPG highway', kind: 'number' },
  { name: 'seats', label: 'Seats', kind: 'number' },
  { name: 'owners', label: 'Previous owners', kind: 'number' },
  { name: 'accidentFree', label: 'Accident history', kind: 'select', options: ['true', 'false'] },
  { name: 'state', label: 'State', kind: 'select', options: US_STATES },
  { name: 'city', label: 'City', kind: 'text' },
  { name: 'description', label: 'Description', kind: 'textarea', wide: true },
  { name: 'features', label: 'Features', kind: 'textarea', wide: true, hint: 'One per line or comma separated; up to 40' },
];

interface Upload { name: string; state: 'waiting' | 'uploading' | 'done' | 'error'; message?: string }

@Component({
  selector: 'app-listing-form',
  imports: [ReactiveFormsModule, RouterLink, StaffNav],
  template: `
    <section class="container page">
      <app-staff-nav />
      <p><a routerLink="/staff/listings">← All listings</a></p>
      <h1>{{ id() ? 'Edit listing' : 'New listing' }}</h1>
      @if (view(); as v) {
        <p>
          <span class="badge {{ badge(v.listing.status) }}">{{ label(v.listing.status) }}</span>
          <a [routerLink]="['/cars', v.listing.id]">Preview</a>
        </p>
        @if (v.listing.status === 'REJECTED' && v.rejectionReason) {
          <p class="alert">Rejected: {{ v.rejectionReason }}</p>
        }
      }
      @if (!auth.isAdmin()) {
        <p class="alert alert-ok">Saving will send this listing to an admin for review; it is hidden from buyers until approved.</p>
      }
      @if (error()) {
        <div class="alert" role="alert">
          {{ error() }}
          @if (conflict()) { <button class="btn btn-sm" type="button" (click)="reload()">Reload latest version</button> }
        </div>
      }
      <p class="sr-only" aria-live="polite">{{ status() }}</p>

      @if (loading()) {
        <p class="state">Loading listing…</p>
      } @else {
        <form [formGroup]="form" (ngSubmit)="save()" novalidate class="panel">
          <div class="grid">
            @for (f of fields; track f.name) {
              <div class="field" [class.wide]="f.wide">
                <label [for]="'f-' + f.name">{{ f.label }}</label>
                @switch (f.kind) {
                  @case ('select') {
                    <select [id]="'f-' + f.name" [formControlName]="f.name" [attr.aria-invalid]="!!message(f.name)"
                            [attr.aria-describedby]="describedBy(f)">
                      <option value="">{{ f.name === 'accidentFree' ? 'Unknown' : 'Choose…' }}</option>
                      @for (o of f.options; track o) { <option [value]="o">{{ optionLabel(f.name, o) }}</option> }
                    </select>
                  }
                  @case ('textarea') {
                    <textarea [id]="'f-' + f.name" [formControlName]="f.name" [attr.aria-invalid]="!!message(f.name)"
                              [attr.aria-describedby]="describedBy(f)"></textarea>
                  }
                  @default {
                    <input [id]="'f-' + f.name" [type]="f.kind" [formControlName]="f.name" [attr.aria-invalid]="!!message(f.name)"
                           [attr.aria-describedby]="describedBy(f)" [attr.inputmode]="f.kind === 'number' ? 'numeric' : null">
                  }
                }
                @if (f.hint) { <small class="muted" [id]="'h-' + f.name">{{ f.hint }}</small> }
                @if (message(f.name); as m) { <span class="error" [id]="'e-' + f.name">{{ m }}</span> }
              </div>
            }
          </div>
          <button class="btn btn-primary" type="submit" [disabled]="saving()">
            {{ saving() ? 'Saving…' : id() ? 'Save changes' : 'Create listing' }}
          </button>
        </form>

        @if (view(); as v) {
          <section class="panel photos" aria-labelledby="photos-h">
            <h2 id="photos-h">Photos ({{ v.listing.photos.length }}/20)</h2>
            <div class="field">
              <label for="photo-input">Add photos (JPEG or PNG, up to 10 MB each)</label>
              <input id="photo-input" type="file" accept="image/jpeg,image/png" multiple (change)="upload($event)"
                     [disabled]="uploading() || v.listing.photos.length >= 20">
            </div>
            @if (uploads().length) {
              <ul class="uploads" aria-live="polite">
                @for (u of uploads(); track $index) {
                  <li>{{ u.name }}: {{ u.state === 'error' ? u.message : u.state }}</li>
                }
              </ul>
            }
            @if (v.listing.photos.length === 0) {
              <p class="muted">No photos yet. Listings with photos get far more inquiries.</p>
            } @else {
              <ul class="thumbs">
                @for (p of v.listing.photos; track p.id; let i = $index) {
                  <li>
                    <img [src]="p.thumb" [alt]="'Photo ' + (i + 1) + ' of ' + v.listing.title" width="160" height="100">
                    <button class="btn btn-sm" type="button" (click)="deletePhoto(p.id, i)" [disabled]="uploading()">
                      Delete <span class="sr-only">photo {{ i + 1 }}</span>
                    </button>
                  </li>
                }
              </ul>
            }
          </section>
        }
      }
    </section>
  `,
  styles: `
    .grid { display: grid; gap: 0 1rem; grid-template-columns: 1fr; }
    @media (min-width: 720px) { .grid { grid-template-columns: repeat(2, 1fr); } .wide { grid-column: 1 / -1; } }
    @media (min-width: 1024px) { .grid { grid-template-columns: repeat(3, 1fr); } }
    .alert .btn { margin-left: .75rem; }
    .photos { margin-top: 1.5rem; }
    .uploads { margin: 0 0 1rem; padding-left: 1.2rem; font-size: .9rem; }
    .thumbs { list-style: none; padding: 0; margin: 0; display: grid; gap: .75rem; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
      li { display: grid; gap: .4rem; } img { width: 100%; aspect-ratio: 16 / 10; object-fit: cover; border-radius: 8px; } }
  `,
})
export class ListingFormPage implements OnInit {
  /** Route param (component input binding); absent on /staff/listings/new. */
  readonly id = input<string>();

  protected readonly auth = inject(AuthService);
  private readonly api = inject(ListingApi);
  private readonly router = inject(Router);
  protected readonly fields = FIELDS;
  protected readonly label = label;
  protected readonly badge = statusBadge;

  protected readonly view = signal<StaffListingView | null>(null);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly uploading = signal(false);
  protected readonly uploads = signal<Upload[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly conflict = signal(false);
  protected readonly status = signal('');
  protected readonly submitted = signal(false);

  private readonly fb = inject(FormBuilder).nonNullable;
  readonly form = this.fb.group({
    vin: ['', [Validators.required, Validators.pattern(/^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$/)]],
    make: ['', [Validators.required, Validators.maxLength(40)]],
    model: ['', [Validators.required, Validators.maxLength(60)]],
    trim: ['', Validators.maxLength(80)],
    year: this.fb.control<number | null>(null, [Validators.required, Validators.min(1950), Validators.max(MAX_YEAR)]),
    mileage: this.fb.control<number | null>(null, [Validators.required, Validators.min(0), Validators.max(2_000_000)]),
    price: this.fb.control<number | null>(null, [Validators.min(1), Validators.max(10_000_000)]),
    condition: ['USED', Validators.required],
    bodyType: ['', Validators.required],
    fuel: ['', Validators.required],
    transmission: ['AUTOMATIC', Validators.required],
    drivetrain: ['', Validators.required],
    exteriorColor: ['', Validators.maxLength(30)],
    interiorColor: ['', Validators.maxLength(30)],
    engine: ['', Validators.maxLength(80)],
    horsepower: this.fb.control<number | null>(null, [Validators.min(1), Validators.max(2000)]),
    mpgCity: this.fb.control<number | null>(null, [Validators.min(1), Validators.max(300)]),
    mpgHwy: this.fb.control<number | null>(null, [Validators.min(1), Validators.max(300)]),
    seats: this.fb.control<number | null>(null, [Validators.min(1), Validators.max(15)]),
    owners: this.fb.control<number | null>(null, [Validators.min(0), Validators.max(30)]),
    accidentFree: [''],
    state: ['', Validators.required],
    city: ['', [Validators.required, Validators.maxLength(60)]],
    description: ['', Validators.maxLength(5000)],
    features: ['', featuresValidator],
  });

  ngOnInit(): void {
    if (this.id()) void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    this.conflict.set(false);
    try {
      const v = await this.api.get(Number(this.id()));
      this.view.set(v);
      this.form.reset(toFormValue(v.listing));
      this.form.controls.vin.disable(); // the VIN is fixed once a listing exists
    } catch (e) {
      this.error.set(problemMessage(e, 'Could not load this listing.'));
    } finally {
      this.loading.set(false);
    }
  }

  /** Error text for a field once the user has touched it or tried to submit. */
  message(name: string): string | null {
    const c = this.form.get(name);
    if (!c || !c.errors || !(c.touched || this.submitted())) return null;
    const e = c.errors;
    if (e['required']) return 'This field is required.';
    if (e['pattern']) return 'Enter a valid 17-character VIN (letters I, O and Q are not used).';
    if (e['maxlength']) return `Use at most ${e['maxlength'].requiredLength} characters.`;
    if (e['min']) return `Must be at least ${e['min'].min}.`;
    if (e['max']) return `Must be at most ${e['max'].max}.`;
    return e['features'] ?? e['server'] ?? 'This value is not valid.';
  }

  protected describedBy(f: FieldDef): string | null {
    const ids = [f.hint ? 'h-' + f.name : '', this.message(f.name) ? 'e-' + f.name : ''].filter(Boolean).join(' ');
    return ids || null;
  }

  protected optionLabel(field: string, o: string): string {
    if (field === 'accidentFree') return o === 'true' ? 'No accidents reported' : 'Has accident history';
    return field === 'state' ? o : label(o);
  }

  async save(): Promise<void> {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.status.set('Please fix the highlighted fields.');
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.conflict.set(false);
    const body = toBody(this.form.getRawValue(), this.view()?.version ?? null);
    try {
      if (this.id()) {
        const v = await this.api.update(Number(this.id()), body);
        this.view.set(v);
        this.status.set(this.auth.isAdmin() ? 'Changes saved.' : 'Changes saved and sent for review.');
      } else {
        const v = await this.api.create(body);
        await this.router.navigate(['/staff/listings', v.listing.id, 'edit'], { replaceUrl: true });
      }
    } catch (e) {
      this.showProblem(e);
    } finally {
      this.saving.set(false);
    }
  }

  async upload(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';
    if (!files.length || !this.view()) return;
    this.uploading.set(true);
    this.uploads.set(files.map((f) => ({ name: f.name, state: 'waiting' })));
    // Sequential: keeps photo order and avoids racing the listing's version.
    for (const [i, file] of files.entries()) {
      this.setUpload(i, { state: 'uploading' });
      try {
        this.view.set(await this.api.uploadPhoto(this.view()!.listing.id, file));
        this.setUpload(i, { state: 'done' });
      } catch (e) {
        this.setUpload(i, { state: 'error', message: problemMessage(e, 'Upload failed') });
      }
    }
    this.uploading.set(false);
    this.status.set('Uploads finished.');
  }

  async deletePhoto(photoId: number, index: number): Promise<void> {
    this.uploading.set(true);
    try {
      this.view.set(await this.api.deletePhoto(this.view()!.listing.id, photoId));
      this.status.set(`Photo ${index + 1} deleted.`);
    } catch (e) {
      this.showProblem(e);
    } finally {
      this.uploading.set(false);
    }
  }

  private setUpload(i: number, patch: Partial<Upload>): void {
    this.uploads.update((list) => list.map((u, j) => (j === i ? { ...u, ...patch } : u)));
  }

  private showProblem(e: unknown): void {
    const err = e as { status?: number; error?: Problem };
    this.conflict.set(err.status === 409 && !!this.id());
    this.error.set(problemMessage(e) + (this.conflict() ? ' Reload to get the latest version; your unsaved edits will be lost.' : ''));
    for (const [field, msg] of Object.entries(err.error?.errors ?? {})) {
      const name = field === 'stateValid' ? 'state' : field === 'yearValid' ? 'year' : field.replace(/\[\d+\]$/, '');
      this.form.get(name)?.setErrors({ server: msg });
    }
  }
}

type FormValue = ReturnType<ListingFormPage['form']['getRawValue']>;

const text = (s: string): string | null => (s.trim() ? s.trim() : null);

export const toBody = (v: FormValue, version: number | null): ListingFormBody => ({
  version,
  vin: v.vin.trim().toUpperCase(),
  make: v.make.trim(),
  model: v.model.trim(),
  trim: text(v.trim),
  bodyType: v.bodyType,
  fuel: v.fuel,
  transmission: v.transmission,
  drivetrain: v.drivetrain,
  year: v.year!,
  mileage: v.mileage!,
  price: v.price,
  condition: v.condition,
  exteriorColor: text(v.exteriorColor),
  interiorColor: text(v.interiorColor),
  engine: text(v.engine),
  horsepower: v.horsepower,
  mpgCity: v.mpgCity,
  mpgHwy: v.mpgHwy,
  seats: v.seats,
  owners: v.owners,
  accidentFree: v.accidentFree === '' ? null : v.accidentFree === 'true',
  state: v.state,
  city: v.city.trim(),
  description: text(v.description),
  features: splitFeatures(v.features),
});

const toFormValue = (l: ListingDetail): FormValue => ({
  vin: l.vin,
  make: l.make,
  model: l.model,
  trim: l.trim ?? '',
  year: l.year,
  mileage: l.mileage,
  price: l.price,
  condition: l.condition,
  bodyType: l.bodyType,
  fuel: l.fuel,
  transmission: l.transmission,
  drivetrain: l.drivetrain,
  exteriorColor: l.exteriorColor ?? '',
  interiorColor: l.interiorColor ?? '',
  engine: l.engine ?? '',
  horsepower: l.horsepower,
  mpgCity: l.mpgCity,
  mpgHwy: l.mpgHwy,
  seats: l.seats,
  owners: l.owners,
  accidentFree: l.accidentFree == null ? '' : String(l.accidentFree),
  state: l.state,
  city: l.city,
  description: l.description ?? '',
  features: l.features.join('\n'),
});
