import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-staff-nav',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="subnav" aria-label="Staff">
      <a routerLink="/staff/inquiries" routerLinkActive="active" ariaCurrentWhenActive="page">Inquiries</a>
      <a routerLink="/staff/listings" routerLinkActive="active" ariaCurrentWhenActive="page">Listings</a>
      <a routerLink="/staff/sales" routerLinkActive="active" ariaCurrentWhenActive="page">My sales</a>
    </nav>
  `,
  styleUrl: '../subnav.scss',
})
export class StaffNav {}
