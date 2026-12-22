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
  favoriteIds(): Promise<number[]> {
    return firstValueFrom(this.http.get<number[]>('/api/me/favorites/ids'));
  }
  addFavorite(id: number): Promise<unknown> {
    return firstValueFrom(this.http.put(`/api/me/favorites/${id}`, null));
  }
  removeFavorite(id: number): Promise<unknown> {
    return firstValueFrom(this.http.delete(`/api/me/favorites/${id}`));
  }
  savedSearches(): Promise<SavedSearch[]> {
    return firstValueFrom(this.http.get<SavedSearch[]>('/api/me/saved-searches'));
  }
  saveSearch(name: string, query: string): Promise<SavedSearch> {
    return firstValueFrom(this.http.post<SavedSearch>('/api/me/saved-searches', { name, query }));
  }
  deleteSearch(id: number): Promise<unknown> {
    return firstValueFrom(this.http.delete(`/api/me/saved-searches/${id}`));
  }
}
