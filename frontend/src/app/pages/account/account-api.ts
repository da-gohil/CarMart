import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ListingCard, Page } from '../../core/models';

export interface SavedSearch { id: number; name: string; query: string; createdAt: string }

/** Dream list and saved searches (/api/me). */
@Injectable({ providedIn: 'root' })
export class AccountApi {
  private readonly http = inject(HttpClient);

  favorites(page = 0): Promise<Page<ListingCard>> {
    return firstValueFrom(this.http.get<Page<ListingCard>>('/api/me/favorites', { params: { page, size: 24 } }));
  }
  savedSearches(): Promise<SavedSearch[]> {
    return firstValueFrom(this.http.get<SavedSearch[]>('/api/me/saved-searches'));
  }
  deleteSearch(id: number): Promise<unknown> {
    return firstValueFrom(this.http.delete(`/api/me/saved-searches/${id}`));
  }
}
