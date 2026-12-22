import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../core/auth.service';

/** The signed-in user's Dream List ids. Guests are sent to sign in when they tap a heart. */
@Injectable({ providedIn: 'root' })
export class FavoritesService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  readonly ids = signal<ReadonlySet<number>>(new Set());

  constructor() {
    effect(() => {
      this.ids.set(new Set());
      if (this.auth.loggedIn()) {
        // A missing endpoint or a network error just leaves the list empty.
        this.http.get<number[]>('/api/me/favorites/ids').subscribe({ next: (ids) => this.ids.set(new Set(ids)), error: () => {} });
      }
    });
  }

  has(id: number): boolean {
    return this.ids().has(id);
  }

  /** Optimistic toggle; reverts and rethrows if the API call fails. */
  async toggle(id: number): Promise<void> {
    if (!this.auth.loggedIn()) {
      await this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    const was = this.has(id);
    this.set(id, !was);
    try {
      const url = `/api/me/favorites/${id}`;
      await firstValueFrom(was ? this.http.delete(url) : this.http.put(url, null));
    } catch (e) {
      this.set(id, was);
      throw e;
    }
  }

  /** Removes from the Dream List and updates ids, so hearts elsewhere stay in sync. */
  async remove(id: number): Promise<void> {
    await firstValueFrom(this.http.delete(`/api/me/favorites/${id}`));
    this.set(id, false);
  }

  private set(id: number, on: boolean): void {
    const next = new Set(this.ids());
    if (on) next.add(id);
    else next.delete(id);
    this.ids.set(next);
  }
}
