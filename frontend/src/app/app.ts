import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styleUrl: './app.scss',
  template: `
    <a class="skip" href="#main">Skip to content</a>
    <header class="site-header">
      <div class="container bar">
        <a class="logo" routerLink="/" aria-label="CarMart home">Car<span>Mart</span></a>
        <nav aria-label="Main">
          <a routerLink="/cars" routerLinkActive="active">Browse cars</a>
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
  protected readonly year = new Date().getFullYear();
}
