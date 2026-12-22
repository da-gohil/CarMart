import { commissionPreview, formatRate } from './inquiry.models';

describe('commissionPreview', () => {
  it('matches the server rounding (half-up to cents)', () => {
    expect(commissionPreview(48500, 0.02)).toBe(970);
    expect(commissionPreview(29999, 0.025)).toBe(749.98); // 749.975
    expect(commissionPreview(12345, 0.025)).toBe(308.63); // 308.625
    expect(commissionPreview(30000, null)).toBe(0);
  });
  it('formats rates as percentages', () => {
    expect(formatRate(0.025)).toBe('2.50%');
  });
});
