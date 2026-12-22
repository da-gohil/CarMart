import { Component, computed, input, linkedSignal, signal } from '@angular/core';
import { monthlyPayment } from './payment';

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const num = (e: Event) => Math.max(0, Number((e.target as HTMLInputElement).value) || 0);

@Component({
  selector: 'app-payment-calculator',
  template: `
    <section class="panel" aria-labelledby="calc-title">
      <h2 id="calc-title">Monthly payment calculator</h2>
      <div class="grid">
        <div class="field"><label for="calc-price">Vehicle price ($)</label>
          <input id="calc-price" type="number" min="0" step="500" [value]="amount()" (input)="amount.set(num($event))"></div>
        <div class="field"><label for="calc-down">Down payment ($)</label>
          <input id="calc-down" type="number" min="0" step="500" [value]="down()" (input)="down.set(num($event))"></div>
        <div class="field"><label for="calc-apr">APR (%)</label>
          <input id="calc-apr" type="number" min="0" max="40" step="0.1" [value]="apr()" (input)="apr.set(num($event))"></div>
        <div class="field"><label for="calc-term">Term</label>
          <select id="calc-term" [value]="term()" (change)="term.set(num($event))">
            @for (t of terms; track t) { <option [value]="t">{{ t }} months</option> }
          </select></div>
      </div>
      <p class="result" aria-live="polite">
        <strong>{{ usd.format(payment()) }}</strong> / month
      </p>
      <p class="muted small">Estimate only: excludes taxes, title and fees. Your actual rate depends on your credit.</p>
    </section>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 .75rem; }
    .result { font-size: 1.1rem; margin: .25rem 0; strong { font-size: 1.6rem; } }
    .small { font-size: .85rem; margin: 0; }
  `,
})
export class PaymentCalculator {
  readonly price = input.required<number>();
  protected readonly amount = linkedSignal(() => this.price());
  protected readonly down = linkedSignal(() => Math.round(this.price() * 0.1));
  protected readonly apr = signal(6.9);
  protected readonly term = signal(60);
  protected readonly payment = computed(() => monthlyPayment(this.amount() - this.down(), this.apr(), this.term()));
  protected readonly terms = [36, 48, 60, 72];
  protected readonly usd = usd;
  protected readonly num = num;
}
