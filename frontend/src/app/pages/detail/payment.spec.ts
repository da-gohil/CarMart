import { monthlyPayment } from './payment';

describe('monthlyPayment', () => {
  it('uses the standard amortization formula', () => {
    // $20,000 at 6% APR over 60 months is $386.66 a month.
    expect(monthlyPayment(20000, 6, 60)).toBeCloseTo(386.66, 2);
  });
  it('splits the principal evenly at 0% APR', () => {
    expect(monthlyPayment(12000, 0, 48)).toBe(250);
  });
  it('returns 0 when nothing is financed', () => {
    expect(monthlyPayment(0, 5, 36)).toBe(0);
    expect(monthlyPayment(-500, 5, 36)).toBe(0);
  });
});
