import { safeReturnUrl } from './login';

describe('safeReturnUrl', () => {
  it('allows in-app paths only', () => {
    expect(safeReturnUrl('/cars?make=BMW')).toBe('/cars?make=BMW');
    expect(safeReturnUrl('//evil.example')).toBe('/');
    expect(safeReturnUrl('https://evil.example')).toBe('/');
    expect(safeReturnUrl(null)).toBe('/');
  });
});
