import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { Session } from './api';

const KEY = 'approval-desk-session';

/** Kept in sessionStorage, so it survives a reload and ends with the tab. */
@Injectable({ providedIn: 'root' })
export class SessionStore {
  readonly current = signal<Session | null>(read());
  readonly isManager = computed(() => this.current()?.role === 'MANAGER');

  start(session: Session) { sessionStorage.setItem(KEY, JSON.stringify(session)); this.current.set(session); }
  end() { sessionStorage.removeItem(KEY); this.current.set(null); }
}

function read(): Session | null {
  try {
    const saved: Session | null = JSON.parse(sessionStorage.getItem(KEY) ?? 'null');
    return saved && new Date(saved.expiresAt) > new Date() ? saved : null;
  } catch { return null; }
}

export const signedIn: CanActivateFn = () => !!inject(SessionStore).current() || inject(Router).parseUrl('/sign-in');
/** Only tidies the interface. The API makes the real decision on every call. */
export const managersOnly: CanActivateFn = () => inject(SessionStore).isManager() || inject(Router).parseUrl('/mine');

export const withToken: HttpInterceptorFn = (request, next) => {
  const store = inject(SessionStore), router = inject(Router), token = store.current()?.token;
  if (!token || !request.url.startsWith('/api/')) return next(request);
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) { store.end(); router.navigateByUrl('/sign-in'); }
      return throwError(() => error);
    }));
};
