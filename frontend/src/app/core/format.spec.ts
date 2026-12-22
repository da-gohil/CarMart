import { formatMiles, formatPrice, label } from './format';

describe('format', () => {
  it('formats prices in USD and handles call-for-price', () => {
    expect(formatPrice(48500)).toBe('$48,500');
    expect(formatPrice(null)).toBe('Call for price');
  });
  it('formats miles and enum labels', () => {
    expect(formatMiles(12345)).toBe('12,345 mi');
    expect(label('PLUG_IN_HYBRID')).toBe('Plug-in hybrid');
    expect(label('FOUR_WD')).toBe('4WD');
    expect(label('SEDAN')).toBe('Sedan');
  });
});
