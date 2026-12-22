import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-admin-nav',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="subnav" aria-label="Admin">
      <a routerLink="/admin/moderation" routerLinkActive="active" ariaCurrentWhenActive="page">Moderation</a>
      <a routerLink="/admin/users" routerLinkActive="active" ariaCurrentWhenActive="page">Users</a>
      <a routerLink="/admin/stats" routerLinkActive="active" ariaCurrentWhenActive="page">Stats</a>
    </nav>
  `,
  styleUrl: '../subnav.scss',
})
export class AdminNav {}
