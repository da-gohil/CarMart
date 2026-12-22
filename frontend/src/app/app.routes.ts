import { Routes } from '@angular/router';
import { roleGuard } from './core/guards';

const t = (s: string) => `${s} · CarMart`;

export const routes: Routes = [
  { path: '', pathMatch: 'full', loadComponent: () => import('./pages/home').then((m) => m.HomePage), title: 'CarMart: Quality pre-owned cars' },
  { path: 'cars', loadComponent: () => import('./pages/browse/browse').then((m) => m.BrowsePage), title: t('Browse cars') },
  { path: 'cars/:id', loadComponent: () => import('./pages/detail/detail').then((m) => m.DetailPage), title: t('Car details') },
  { path: 'compare', loadComponent: () => import('./pages/compare/compare').then((m) => m.ComparePage), title: t('Compare cars') },
  { path: 'login', loadComponent: () => import('./pages/auth/login').then((m) => m.LoginPage), title: t('Sign in') },
  { path: 'register', loadComponent: () => import('./pages/auth/register').then((m) => m.RegisterPage), title: t('Create account') },
  {
    path: 'account',
    canActivate: [roleGuard('CUSTOMER', 'AGENT', 'ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dream-list' },
      { path: 'dream-list', loadComponent: () => import('./pages/account/dream-list').then((m) => m.DreamListPage), title: t('Dream list') },
      { path: 'saved-searches', loadComponent: () => import('./pages/account/saved-searches').then((m) => m.SavedSearchesPage), title: t('Saved searches') },
      { path: 'inquiries', loadComponent: () => import('./pages/account/my-inquiries').then((m) => m.MyInquiriesPage), title: t('My inquiries') },
    ],
  },
  {
    path: 'staff',
    canActivate: [roleGuard('AGENT', 'ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inquiries' },
      { path: 'inquiries', loadComponent: () => import('./pages/staff/inquiries').then((m) => m.StaffInquiriesPage), title: t('Inquiries') },
      { path: 'inquiries/:id', loadComponent: () => import('./pages/staff/inquiry-detail').then((m) => m.InquiryDetailPage), title: t('Inquiry') },
      { path: 'sales', loadComponent: () => import('./pages/staff/sales').then((m) => m.SalesPage), title: t('My sales') },
      { path: 'listings', loadComponent: () => import('./pages/staff/listings').then((m) => m.StaffListingsPage), title: t('Listings') },
      { path: 'listings/new', loadComponent: () => import('./pages/staff/listing-form').then((m) => m.ListingFormPage), title: t('New listing') },
      { path: 'listings/:id/edit', loadComponent: () => import('./pages/staff/listing-form').then((m) => m.ListingFormPage), title: t('Edit listing') },
    ],
  },
  {
    path: 'admin',
    canActivate: [roleGuard('ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'moderation' },
      { path: 'moderation', loadComponent: () => import('./pages/admin/moderation').then((m) => m.ModerationPage), title: t('Moderation') },
      { path: 'users', loadComponent: () => import('./pages/admin/users').then((m) => m.UsersPage), title: t('Users') },
      { path: 'stats', loadComponent: () => import('./pages/admin/stats').then((m) => m.StatsPage), title: t('Inventory stats') },
    ],
  },
  { path: '**', loadComponent: () => import('./pages/not-found').then((m) => m.NotFoundPage), title: t('Not found') },
];
