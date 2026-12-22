import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Page numbers to show, with null for a gap: 1 … 4 5 6 … 20. */
export function pageWindow(page: number, total: number): (number | null)[] {
  const out: (number | null)[] = [];
  for (let p = 1; p <= total; p++) {
    if (p === 1 || p === total || Math.abs(p - page) <= 1) out.push(p);
    else if (out[out.length - 1] !== null) out.push(null);
  }
  return out;
}

/** Numbered pages as links that set ?page= (1-based) and keep the other query params. */
@Component({
  selector: 'app-pagination',
  imports: [RouterLink],
  template: `
    @if (total() > 1) {
      <nav aria-label="Pagination">
        <ul>
          @if (page() > 1) {
            <li><a class="btn btn-sm" [routerLink]="[]" [queryParams]="{ page: page() - 1 }" queryParamsHandling="merge">
              Previous</a></li>
          }
          @for (p of pages(); track $index) {
            <li>
              @if (p === null) { <span aria-hidden="true">…</span> }
              @else {
                <a class="btn btn-sm" [class.current]="p === page()" [attr.aria-current]="p === page() ? 'page' : null"
                   [routerLink]="[]" [queryParams]="{ page: p === 1 ? null : p }" queryParamsHandling="merge">
                  <span class="sr-only">Page </span>{{ p }}</a>
              }
            </li>
          }
          @if (page() < total()) {
            <li><a class="btn btn-sm" [routerLink]="[]" [queryParams]="{ page: page() + 1 }" queryParamsHandling="merge">
              Next</a></li>
          }
        </ul>
      </nav>
    }
  `,
  styles: `
    ul { display: flex; flex-wrap: wrap; justify-content: center; gap: .35rem; list-style: none; padding: 0; margin: 2rem 0 0; }
    li { display: flex; align-items: center; }
    .current { background: var(--brand); color: #fff; border-color: var(--brand); }
  `,
})
export class Pagination {
  readonly page = input.required<number>();
  readonly total = input.required<number>();
  protected readonly pages = computed(() => pageWindow(this.page(), this.total()));
}
