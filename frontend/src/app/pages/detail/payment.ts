/**
 * Monthly payment for a fixed-rate loan (standard amortization):
 * M = P·r / (1 − (1 + r)^−n), with r = APR / 12 and n = months. With 0% APR it is P / n.
 */
export function monthlyPayment(principal: number, aprPercent: number, months: number): number {
  if (!(principal > 0) || !(months > 0)) return 0;
  const r = Math.max(0, aprPercent) / 100 / 12;
  return r === 0 ? principal / months : (principal * r) / (1 - Math.pow(1 + r, -months));
}
