import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Me, Role } from './models';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  readonly user = signal<Me | null>(null);
  readonly loggedIn = computed(() => this.user() !== null);
  readonly isStaff = computed(() => ['AGENT', 'ADMIN'].includes(this.user()?.role ?? ''));
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  /** Called once at startup; a 401 simply means "guest". */
  async load(): Promise<void> {
    try {
      this.user.set(await firstValueFrom(this.http.get<Me>('/api/auth/me')));
    } catch {
      this.user.set(null);
    }
  }

  async login(email: string, password: string): Promise<Me> {
    const me = await firstValueFrom(this.http.post<Me>('/api/auth/login', { email, password }));
    this.user.set(me);
    return me;
  }

  async register(body: { email: string; password: string; fullName: string; phone?: string }): Promise<Me> {
    const me = await firstValueFrom(this.http.post<Me>('/api/auth/register', body));
    this.user.set(me);
    return me;
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post('/api/auth/logout', {}));
    } finally {
      this.user.set(null);
    }
  }

  hasRole(...roles: Role[]): boolean {
    const r = this.user()?.role;
    return !!r && roles.includes(r);
  }
}
