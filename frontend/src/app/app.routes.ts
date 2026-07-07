import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./pages/login.component').then(m => m.LoginComponent) },
  { path: '', canActivate: [authGuard], loadComponent: () => import('./pages/dashboard.component').then(m => m.DashboardComponent) },
  { path: 'schemes', canActivate: [authGuard], loadComponent: () => import('./pages/schemes.component').then(m => m.SchemesComponent) },
  { path: 'apply/:serviceId', canActivate: [authGuard], loadComponent: () => import('./pages/apply.component').then(m => m.ApplyComponent) },
  { path: 'vault', canActivate: [authGuard], loadComponent: () => import('./pages/vault.component').then(m => m.VaultComponent) },
  { path: 'track', canActivate: [authGuard], loadComponent: () => import('./pages/track.component').then(m => m.TrackComponent) },
  { path: '**', redirectTo: '' },
];
