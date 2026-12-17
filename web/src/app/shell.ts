import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Icon, IconName } from './icon';
import { SessionStore } from './session';
import { Toast } from './toast';

interface Link { to: string; label: string; short: string; icon: IconName }
const MANAGER: Link[] = [
  { to: '/queue', label: 'Waiting', short: 'Waiting', icon: 'inbox' }, { to: '/all', label: 'All requests', short: 'All', icon: 'list' }, { to: '/overview', label: 'Overview', short: 'Overview', icon: 'chart' }];
const EVERYONE: Link[] = [{ to: '/mine', label: 'My requests', short: 'Mine', icon: 'user' }, { to: '/new', label: 'New request', short: 'New', icon: 'plus' }];

@Component({
  selector: 'app-shell',
  imports: [Icon, RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (session.current(); as me) {
      <aside>
        <div class="brand"><span class="mark"><app-icon name="check" /></span><div><strong>Approval Desk</strong><small>{{ me.company }}</small></div></div>
        <nav aria-label="Main">
          @for (link of links(); track link.to) {
            <a [routerLink]="link.to" routerLinkActive="on" ariaCurrentWhenActive="page"><app-icon [name]="link.icon" /><span class="long">{{ link.label }}</span><span class="short">{{ link.short }}</span></a>
          }
        </nav>
        <div class="me"><div><strong>{{ me.name }}</strong><small>{{ session.isManager() ? 'Manager' : 'Employee' }}</small></div>
          <button type="button" class="round" (click)="signOut()" aria-label="Sign out" title="Sign out"><app-icon name="exit" /></button></div>
      </aside>
      <main><router-outlet /></main>
      <div class="toasts" role="status">@if (toast.message(); as message) { <p><app-icon name="check" />{{ message }}</p> }</div>
    }`,
})
export class Shell {
  protected session = inject(SessionStore);
  protected toast = inject(Toast);
  private router = inject(Router);
  protected links = computed(() => this.session.isManager() ? [...MANAGER, ...EVERYONE] : EVERYONE);
  signOut() { this.session.end(); this.router.navigateByUrl('/sign-in'); }
}
