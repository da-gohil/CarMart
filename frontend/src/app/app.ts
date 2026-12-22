import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styleUrl: './app.scss',
  template: `
    <a class="skip" href="#main">Skip to content</a>
    <header class="site-header">
      <div class="container bar">
        <a class="logo" routerLink="/" aria-label="CarMart home">Car<span>Mart</span></a>
        <button class="menu-toggle" type="button" [attr.aria-expanded]="menuOpen()" aria-controls="main-nav"
                (click)="menuOpen.set(!menuOpen())">Menu</button>
        <nav id="main-nav" aria-label="Main" [class.open]="menuOpen()" (click)="menuOpen.set(false)">
          <a routerLink="/cars" routerLinkActive="active">Browse cars</a>
          <a routerLink="/compare" routerLinkActive="active">Compare</a>
          @if (auth.user(); as user) {
            <a routerLink="/account" routerLinkActive="active">My account</a>
            @if (auth.isStaff()) {
              <a routerLink="/staff" routerLinkActive="active">Staff</a>
            }
            @if (auth.isAdmin()) {
              <a routerLink="/admin" routerLinkActive="active">Admin</a>
            }
            <button type="button" (click)="logout()">Sign out <span class="sr-only">{{ user.fullName }}</span></button>
          } @else {
            <a routerLink="/login" routerLinkActive="active">Sign in</a>
            <a class="cta" routerLink="/register">Create account</a>
          }
        </nav>
      </div>
    </header>
    <main id="main" tabindex="-1"><router-outlet /></main>
    <footer class="site-footer">
      <div class="container">
        <p><strong>CarMart</strong>: inspected pre-owned cars, honest prices.</p>
        <p class="muted">&copy; {{ year }} CarMart demo project. Vehicle data and photos are generated placeholders.</p>
      </div>
    </footer>
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly year = new Date().getFullYear();
  protected readonly menuOpen = signal(false);

  async logout(): Promise<void> {
    await this.auth.logout();
    await this.router.navigateByUrl('/');
  }
}
