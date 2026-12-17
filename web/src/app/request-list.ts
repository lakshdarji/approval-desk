import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Api, ApprovalRequest, Page, Status, problem } from './api';
import { Icon } from './icon';
import { SessionStore } from './session';
import { Toast } from './toast';

const DONE = { approve: 'approved', reject: 'rejected', cancel: 'cancelled' };
type View = 'queue' | 'all' | 'mine';
const TITLES: Record<View, string> = { queue: 'Waiting for a decision', all: 'All requests', mine: 'My requests' };

@Component({
  selector: 'app-request-list',
  imports: [CurrencyPipe, DatePipe, Icon, RouterLink],
  template: `
    <div class="top">
      <div><h1>{{ title() }}</h1>
        <p class="sub">@if (result(); as found) { {{ found.total }} {{ found.total === 1 ? 'request' : 'requests' }} } @else { &nbsp; }</p></div>
      @if (view() !== 'queue') {
        <div class="tabs" role="group" aria-label="Show">
          @for (f of filters; track f.value) {
            <button type="button" [class.on]="status() === f.value" [attr.aria-pressed]="status() === f.value" (click)="filter(f.value)">{{ f.label }}</button>
          }
        </div>
      }
    </div>
    @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    @if (result(); as found) {
      <ul class="rows">
        @for (r of found.items; track r.id) {
          <li [animate.leave]="exit()">
            <span class="kind" [class]="r.type"><app-icon [name]="r.type === 'LEAVE' ? 'calendar' : 'receipt'" /></span>
            <div class="what">
              <h2>{{ r.title }}</h2>
              <p>{{ r.requester.name }} <span class="date">{{ r.createdAt | date: 'd MMM y' }}</span></p>
              @if (r.details) { <p>{{ r.details }}</p> }
              @if (r.decisionNote) { <p class="quote">{{ r.decidedBy?.name }}: “{{ r.decisionNote }}”</p> }
            </div>
            <b class="size">
              @if (r.type === 'EXPENSE') { {{ r.amount | currency: 'CAD' : 'symbol-narrow' }} }
              @else { {{ r.startDate | date: 'd MMM' }}@if (r.endDate !== r.startDate) {<span> to {{ r.endDate | date: 'd MMM' }}</span>} }
            </b>
            <div class="act">
              @if (r.status !== 'PENDING') { <span class="pill" [class]="r.status">{{ r.status.toLowerCase() }}</span> }
              @else if (r.requester.id === me()) {
                @if (view() === 'queue') { <small>Another manager decides</small> } @else { <span class="pill PENDING">pending</span> }
                <button type="button" class="quiet" [disabled]="busy() === r.id" (click)="act(r, 'cancel')">Cancel request</button>
              } @else if (rejecting() !== r.id) {
                <button type="button" class="quiet" [disabled]="busy() === r.id" (click)="rejecting.set(r.id)">Reject</button>
                <button type="button" [disabled]="busy() === r.id" (click)="act(r, 'approve')">Approve</button>
              }
            </div>
            @if (rejecting() === r.id) {
              <form class="why" (submit)="$event.preventDefault(); act(r, 'reject', note.value)">
                <label>Why is it rejected? {{ r.requester.name }} will see this.<input #note [id]="'why-' + r.id" maxlength="500" required></label>
                <button type="button" class="quiet" (click)="rejecting.set('')">Keep it waiting</button>
                <button type="submit" class="danger" [disabled]="busy() === r.id">Reject request</button>
              </form>
            }
          </li>
        } @empty {
          <li class="none"><span class="mark"><app-icon name="check" /></span>
            <b>{{ view() === 'queue' ? 'You’re all caught up' : 'No requests here' }}</b>
            @if (view() === 'mine') { <a routerLink="/new">Make a request</a> }</li>
        }
      </ul>
      @if (found.pages > 1) {
        <div class="pages"><button type="button" class="quiet" [disabled]="!found.page" (click)="page.set(found.page - 1)">Previous</button>
          <span>Page {{ found.page + 1 }} of {{ found.pages }}</span>
          <button type="button" class="quiet" [disabled]="found.page + 1 >= found.pages" (click)="page.set(found.page + 1)">Next</button></div>
      }
    } @else if (!error()) {
      <div class="rows waiting" aria-hidden="true">@for (n of [1, 2, 3, 4, 5]; track n) { <i></i> }</div>
    }`,
})
export class RequestList {
  private api = inject(Api);
  private session = inject(SessionStore);
  private toast = inject(Toast);
  protected filters: { value: Status | ''; label: string }[] = [
    { value: '', label: 'All' }, { value: 'PENDING', label: 'Pending' }, { value: 'APPROVED', label: 'Approved' },
    { value: 'REJECTED', label: 'Rejected' }, { value: 'CANCELLED', label: 'Cancelled' }];
  readonly view = input.required<View>();
  protected title = computed(() => TITLES[this.view()]);
  protected me = computed(() => this.session.current()?.userId);
  protected status = signal<Status | ''>('');
  protected page = signal(0);
  protected result = signal<Page | null>(null);
  protected error = signal('');
  /** The one request being saved, so the rest of the list stays still. */
  protected busy = signal('');
  protected rejecting = signal('');
  /** Rows slide out after a decision, but not when the filter or page changes. */
  protected exit = signal('');
  private latest = 0;

  constructor() {
    effect(() => { this.load(this.view(), this.status(), this.page()); });
  }

  protected filter(status: Status | '') {
    this.page.set(0);
    this.status.set(status);
  }

  private async load(view: View, status: Status | '', page: number) {
    const turn = ++this.latest; // a slow earlier answer must not replace a newer one
    try {
      const found = await firstValueFrom(this.api.list({ status: view === 'queue' ? 'PENDING' : status, mine: view === 'mine', page }));
      if (turn !== this.latest) return;
      if (!found.items.length && page > 0) this.page.set(page - 1); else this.result.set(found);
    } catch (e) { if (turn === this.latest) this.error.set(problem(e)); }
  }

  protected async act(r: ApprovalRequest, verb: 'approve' | 'reject' | 'cancel', note = '') {
    if (verb === 'reject' && !note.trim()) { this.error.set('Say why, so the requester knows what to change.'); return; }
    if (this.busy()) return;
    this.busy.set(r.id); this.error.set('');
    try {
      await firstValueFrom(this.api.act(r.id, verb, note.trim()));
      this.rejecting.set('');
      this.toast.show(`${r.title} ${DONE[verb]}`);
    }
    catch (e) { this.error.set(problem(e)); }
    this.exit.set('leaving');
    await this.load(this.view(), this.status(), this.page());
    setTimeout(() => this.exit.set(''), 400);
    this.busy.set('');
  }
}
