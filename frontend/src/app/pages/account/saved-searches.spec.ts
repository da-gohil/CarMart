import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AccountApi, SavedSearch } from './account-api';
import { SavedSearchesPage, toQueryParams } from './saved-searches';

describe('SavedSearchesPage', () => {
  it('turns a stored query string into router query params', () => {
    expect(toQueryParams('make=BMW&make=Audi&priceMax=30000')).toEqual({ make: ['BMW', 'Audi'], priceMax: '30000' });
    expect(toQueryParams('')).toEqual({});
  });

  it('lists searches as links to /cars and deletes one', async () => {
    const saved: SavedSearch[] = [{ id: 7, name: 'Cheap SUVs', query: 'bodyType=SUV&priceMax=20000', createdAt: '2026-12-01T10:00:00Z' }];
    const api = { savedSearches: vi.fn(async () => saved), deleteSearch: vi.fn(async () => null) };
    TestBed.configureTestingModule({
      imports: [SavedSearchesPage],
      providers: [provideRouter([]), { provide: AccountApi, useValue: api }],
    });
    const fixture = TestBed.createComponent(SavedSearchesPage);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const link = el.querySelector<HTMLAnchorElement>('a.name')!;
    expect(link.textContent).toContain('Cheap SUVs');
    expect(link.getAttribute('href')).toBe('/cars?bodyType=SUV&priceMax=20000');

    el.querySelector<HTMLButtonElement>('li button')!.click();
    await fixture.whenStable();
    expect(api.deleteSearch).toHaveBeenCalledWith(7);
    expect(el.textContent).toContain('No saved searches yet');
  });
});
