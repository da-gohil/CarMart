import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  template: `
    <section class="container page state">
      <h1>Page not found</h1>
      <p>The page you were looking for doesn't exist or has moved.</p>
      <a class="btn btn-primary" routerLink="/cars">Browse cars</a>
    </section>`,
})
export class NotFoundPage {}
