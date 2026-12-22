import { convertToParamMap } from '@angular/router';
import { activeFilters, clearFilters, emptyCriteria, fromParams, removeFilter, toApiParams, toParams, toggle, withChange } from './query';
import { pageWindow } from '../../shared/pagination';

describe('browse query mapping', () => {
  it('round-trips params → criteria → params, with repeated multi values', () => {
    const params = { q: 'gti', make: ['BMW', 'Audi'], bodyType: ['SUV'], priceMax: '30000', state: 'NY', sort: 'price_asc', page: '3' };
    const c = fromParams(convertToParamMap(params));
    expect(c.make).toEqual(['BMW', 'Audi']);
    expect(c.priceMax).toBe(30000);
    expect(c.page).toBe(3);
    expect(toParams(c)).toEqual({ ...params, priceMax: 30000, page: 3 });
  });

  it('drops invalid and default values', () => {
    const c = fromParams(convertToParamMap({ priceMin: '-5', yearMin: 'abc', state: 'new york', sort: 'bogus', page: '0' }));
    expect(c).toEqual(emptyCriteria());
    expect(toParams(c)).toEqual({});
  });

  it('builds 0-based API params with the page size', () => {
    const c = { ...emptyCriteria(), make: ['BMW'], page: 2 };
    expect(toApiParams(c)).toEqual({ make: ['BMW'], page: 1, size: 24 });
  });

  it('keeps the typed keyword in the URL but trims it for the API', () => {
    const c = fromParams(convertToParamMap({ q: 'honda ' }));
    expect(c.q).toBe('honda ');
    expect(toParams(c)).toEqual({ q: 'honda ' });
    expect(toApiParams(c)).toEqual({ q: 'honda', page: 0, size: 24 });
    expect(toApiParams({ ...emptyCriteria(), q: '   ' })).toEqual({ page: 0, size: 24 });
    expect(activeFilters({ ...emptyCriteria(), q: '  ' })).toEqual([]);
  });

  it('resets to page 1 when a filter or the sort changes', () => {
    const c = { ...emptyCriteria(), page: 4 };
    expect(toggle(c, 'fuel', 'ELECTRIC')).toMatchObject({ fuel: ['ELECTRIC'], page: 1 });
    expect(withChange(c, { sort: 'newest' }).page).toBe(1);
  });

  it('toggles multi values and clears models when no make is left', () => {
    let c = toggle(emptyCriteria(), 'make', 'BMW');
    c = toggle(c, 'model', 'X5');
    expect(c).toMatchObject({ make: ['BMW'], model: ['X5'] });
    expect(toggle(c, 'make', 'BMW')).toMatchObject({ make: [], model: [] });
  });

  it('lists and removes active filters; clear all keeps the sort', () => {
    const c = { ...emptyCriteria(), q: 'red', bodyType: ['SUV'], mileageMax: 50000, sort: 'newest' };
    const active = activeFilters(c);
    expect(active.map((f) => f.text)).toEqual(['“red”', 'SUV', 'Under 50,000 mi']);
    expect(removeFilter(c, active[2]).mileageMax).toBeNull();
    expect(removeFilter(c, active[1]).bodyType).toEqual([]);
    expect(clearFilters(c)).toEqual({ ...emptyCriteria(), sort: 'newest' });
  });

  it('windows page numbers with gaps', () => {
    expect(pageWindow(1, 1)).toEqual([1]);
    expect(pageWindow(5, 10)).toEqual([1, null, 4, 5, 6, null, 10]);
    expect(pageWindow(2, 4)).toEqual([1, 2, 3, 4]);
  });
});
