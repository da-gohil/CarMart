import { Component, computed, inject, input, signal } from '@angular/core';
import { FavoritesService } from './favorites.service';

@Component({
  selector: 'app-favorite-button',
  template: `
    <button type="button" class="fav" [attr.aria-pressed]="on()" (click)="toggle()"
            [attr.aria-label]="(on() ? 'Remove from' : 'Save to') + ' Dream List: ' + title()">
      <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
        <path d="M12 21s-7.5-4.6-9.5-9.2C1.2 8.6 3.3 5 6.8 5c2 0 3.4 1.1 4.2 2.3h2C13.8 6.1 15.2 5 17.2 5c3.5 0 5.6 3.6 4.3 6.8C19.5 16.4 12 21 12 21z"/>
      </svg>
    </button>
    @if (failed()) { <span class="sr-only" role="status">Could not update your Dream List.</span> }
  `,
  styles: `
    .fav { display: grid; place-items: center; width: 44px; height: 44px; border-radius: 50%; cursor: pointer;
      border: 1px solid var(--line); background: rgb(255 255 255 / 92%); }
    path { fill: none; stroke: var(--ink); stroke-width: 2; }
    [aria-pressed="true"] path { fill: var(--accent); stroke: var(--accent); }
  `,
})
export class FavoriteButton {
  private readonly favorites = inject(FavoritesService);
  readonly listingId = input.required<number>();
  readonly title = input.required<string>();
  protected readonly on = computed(() => this.favorites.ids().has(this.listingId()));
  protected readonly failed = signal(false);

  async toggle(): Promise<void> {
    this.failed.set(false);
    try {
      await this.favorites.toggle(this.listingId());
    } catch {
      this.failed.set(true);
    }
  }
}
