import { Routes } from '@angular/router';
import { managersOnly, signedIn } from './session';

const list = () => import('./request-list').then(m => m.RequestList);

export const routes: Routes = [
  { path: 'sign-in', title: 'Sign in, Approval Desk', loadComponent: () => import('./sign-in').then(m => m.SignIn) },
  {
    path: '', canActivate: [signedIn], loadComponent: () => import('./shell').then(m => m.Shell),
    children: [
      { path: 'queue', title: 'Waiting for a decision', canActivate: [managersOnly], data: { view: 'queue' }, loadComponent: list },
      { path: 'all', title: 'All requests', canActivate: [managersOnly], data: { view: 'all' }, loadComponent: list },
      { path: 'mine', title: 'My requests', data: { view: 'mine' }, loadComponent: list },
      { path: 'new', title: 'New request', loadComponent: () => import('./new-request').then(m => m.NewRequestForm) },
      { path: 'overview', title: 'Overview', canActivate: [managersOnly], loadComponent: () => import('./overview').then(m => m.Overview) },
      { path: '', pathMatch: 'full', redirectTo: 'queue' },
    ],
  },
  { path: '**', redirectTo: '' },
];
