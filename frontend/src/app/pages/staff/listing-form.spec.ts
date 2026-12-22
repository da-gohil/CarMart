import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { ListingFormPage, splitFeatures, toBody } from './listing-form';

describe('ListingFormPage', () => {
  async function setup(role: 'AGENT' | 'ADMIN' = 'AGENT') {
    TestBed.configureTestingModule({
      imports: [ListingFormPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthService).user.set({ id: 1, email: 'a@b.co', fullName: 'Agent', role });
    const fixture = TestBed.createComponent(ListingFormPage);
    await fixture.whenStable();
    return { fixture, page: fixture.componentInstance, el: fixture.nativeElement as HTMLElement };
  }

  const valid = {
    vin: '1hgcm82633a004352', make: 'Honda', model: 'Accord', year: 2020, mileage: 30000, price: 21000,
    bodyType: 'SEDAN', fuel: 'GASOLINE', drivetrain: 'FWD', state: 'MA', city: 'Boston', features: 'Bluetooth, Sunroof\nHeated seats',
  };

  it('shows linked error messages only after a submit attempt', async () => {
    const { fixture, page, el } = await setup();
    expect(el.querySelector('.error')).toBeNull();
    await page.save();
    fixture.detectChanges();
    const vin = el.querySelector<HTMLInputElement>('#f-vin')!;
    expect(vin.getAttribute('aria-invalid')).toBe('true');
    expect(vin.getAttribute('aria-describedby')).toContain('e-vin');
    expect(el.querySelector('#e-vin')?.textContent).toContain('required');
    TestBed.inject(HttpTestingController).expectNone('/api/staff/listings');
  });

  it('validates VIN, ranges and the feature list', async () => {
    const { page } = await setup();
    page.form.patchValue({ ...valid, vin: 'IOQIOQIOQIOQIOQIO', year: 1900, price: 0, features: Array(41).fill('x').join('\n') });
    page.form.markAllAsTouched();
    expect(page.message('vin')).toContain('17-character VIN');
    expect(page.message('year')).toBe('Must be at least 1950.');
    expect(page.message('price')).toBe('Must be at least 1.');
    expect(page.message('features')).toBe('At most 40 features');
    page.form.patchValue(valid);
    expect(page.form.valid).toBe(true);
  });

  it('tells agents their listing goes to review and posts a clean body', async () => {
    const { page, el } = await setup('AGENT');
    expect(el.textContent).toContain('to an admin for review');
    page.form.patchValue(valid);
    void page.save();
    const req = TestBed.inject(HttpTestingController).expectOne('/api/staff/listings');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toMatchObject({ vin: '1HGCM82633A004352', trim: null, accidentFree: null, features: ['Bluetooth', 'Sunroof', 'Heated seats'] });
  });

  it('hides the review notice for admins', async () => {
    const { el } = await setup('ADMIN');
    expect(el.textContent).not.toContain('to an admin for review');
  });

  it('splits features on commas and newlines', () => {
    expect(splitFeatures(' A ,B\n\nC,')).toEqual(['A', 'B', 'C']);
    expect(toBody).toBeTypeOf('function');
  });
});
