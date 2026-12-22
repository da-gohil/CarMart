import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-account-nav',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="subnav" aria-label="My account">
      <a routerLink="/account/dream-list" routerLinkActive="active" ariaCurrentWhenActive="page">Dream list</a>
      <a routerLink="/account/saved-searches" routerLinkActive="active" ariaCurrentWhenActive="page">Saved searches</a>
      <a routerLink="/account/inquiries" routerLinkActive="active" ariaCurrentWhenActive="page">My inquiries</a>
    </nav>
  `,
  styleUrl: '../subnav.scss',
})
export class AccountNav {}
