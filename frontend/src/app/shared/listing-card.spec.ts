import { provideHttpClient } from '@angular/common/http';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ListingCard as Card } from '../core/models';
import { ListingCard } from './listing-card';

const car: Card = {
  id: 7, title: '2021 Toyota Camry SE', make: 'Toyota', model: 'Camry', trim: 'SE', year: 2021, mileage: 30500,
  price: 21500, bodyType: 'SEDAN', fuel: 'GASOLINE', transmission: 'AUTOMATIC', drivetrain: 'FWD', condition: 'CERTIFIED',
  city: 'Austin', state: 'TX', status: 'PUBLISHED', photos: ['/media/a.jpg', '/media/b.jpg'],
};

function render(c: Card): HTMLElement {
  const f = TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] }).createComponent(ListingCard);
  f.componentRef.setInput('car', c);
  f.detectChanges();
  return f.nativeElement as HTMLElement;
}

describe('ListingCard', () => {
  it('renders title link, price, facts, alt text and condition badge', () => {
    const el = render(car);
    expect(el.querySelector('h3 a')?.getAttribute('href')).toBe('/cars/7');
    expect(el.querySelector('.price')?.textContent).toContain('$21,500');
    expect(el.textContent).toContain('30,500 mi');
    expect(el.textContent).toContain('Austin, TX');
    expect(el.querySelector('img')?.getAttribute('alt')).toBe(car.title);
    expect(el.querySelector('img')?.getAttribute('loading')).toBe('lazy');
    expect(el.querySelector('.badge')?.textContent).toContain('Certified');
    expect(el.textContent).toContain('1 / 2');
  });

  it('shows "Call for price" and the Reserved badge', () => {
    const el = render({ ...car, price: null, status: 'RESERVED', condition: 'USED' });
    expect(el.querySelector('.price')?.textContent).toContain('Call for price');
    expect(el.querySelector('.badge')?.textContent).toContain('Reserved');
  });

  it('steps through photos', async () => {
    const el = render(car);
    (el.querySelector('[aria-label^="Next photo"]') as HTMLButtonElement).click();
    await TestBed.inject(ApplicationRef).whenStable();
    expect(el.querySelector('img')?.getAttribute('src')).toBe('/media/b.jpg');
    expect(el.textContent).toContain('2 / 2');
  });
});
