import { Component, input, linkedSignal } from '@angular/core';
import { ListingPhoto } from '../../core/models';

/** Large photo, thumbnails and prev/next. Arrow keys work while the gallery has focus. */
@Component({
  selector: 'app-gallery',
  template: `
    @let p = photos();
    <section class="gallery" aria-roledescription="carousel" [attr.aria-label]="'Photos of ' + title()"
             tabindex="0" (keydown.arrowleft)="step(-1)" (keydown.arrowright)="step(1)">
      <div class="stage">
        @if (p.length) {
          <img [src]="p[index()].large" [alt]="title() + ', photo ' + (index() + 1) + ' of ' + p.length" width="1600" height="1000">
          @if (p.length > 1) {
            <button type="button" class="nav prev" (click)="step(-1)" aria-label="Previous photo">‹</button>
            <button type="button" class="nav next" (click)="step(1)" aria-label="Next photo">›</button>
            <span class="counter" aria-live="polite">{{ index() + 1 }} / {{ p.length }}</span>
          }
        } @else {
          <div class="none">No photos yet</div>
        }
      </div>
      @if (p.length > 1) {
        <ul class="thumbs">
          @for (ph of p; track ph.id; let i = $index) {
            <li><button type="button" (click)="index.set(i)" [attr.aria-current]="i === index()"
                        [attr.aria-label]="'Show photo ' + (i + 1) + ' of ' + p.length">
              <img [src]="ph.thumb" alt="" width="640" height="400" loading="lazy"></button></li>
          }
        </ul>
      }
    </section>
  `,
  styles: `
    .stage { position: relative; aspect-ratio: 16 / 10; background: #e9eaee; border-radius: var(--radius); overflow: hidden; }
    .stage img, .none { width: 100%; height: 100%; object-fit: cover; }
    /* Sold cars: keep the Sold notice above the fold on laptop screens. */
    :host-context(.sold) .stage { max-height: 35vh; margin-inline: auto; }
    :host-context(.sold) .thumbs { justify-content: safe center; }
    .none { display: grid; place-items: center; color: var(--muted); }
    .nav { position: absolute; top: 50%; translate: 0 -50%; width: 44px; height: 44px; border-radius: 50%; border: 0;
      background: rgb(0 0 0 / 55%); color: #fff; font-size: 1.6rem; cursor: pointer; }
    .prev { left: .6rem; } .next { right: .6rem; }
    .counter { position: absolute; bottom: .6rem; right: .6rem; background: rgb(0 0 0 / 60%); color: #fff;
      padding: .1rem .6rem; border-radius: 999px; font-size: .85rem; }
    .thumbs { display: flex; gap: .4rem; overflow-x: auto; list-style: none; padding: .2rem; margin: .5rem 0 0; }
    .thumbs button { width: 96px; padding: 0; border: 2px solid transparent; border-radius: 8px; overflow: hidden;
      cursor: pointer; background: none; }
    .thumbs img { height: auto; aspect-ratio: 16 / 10; object-fit: cover; }
    .thumbs [aria-current="true"] { border-color: var(--accent); }
  `,
})
export class Gallery {
  readonly photos = input.required<ListingPhoto[]>();
  readonly title = input.required<string>();
  protected readonly index = linkedSignal({ source: this.photos, computation: () => 0 });

  step(d: number): void {
    const n = this.photos().length;
    if (n) this.index.set((this.index() + d + n) % n);
  }
}
