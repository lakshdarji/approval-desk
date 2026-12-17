import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Api, Dashboard, problem } from './api';

@Component({
  selector: 'app-overview',
  imports: [CurrencyPipe, RouterLink],
  template: `
    <div class="top"><div><h1>Overview</h1><p class="sub">Every request in your company</p></div></div>
    @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    @if (data(); as d) {
      <dl class="figures">
        <div class="lead"><dt>Waiting for a decision</dt><dd>{{ d.pending }}</dd><dd class="link"><a routerLink="/queue">Open the queue</a></dd></div>
        <div><dt>Approved expenses</dt><dd>{{ d.approvedExpenses | currency: 'CAD' : 'symbol-narrow' : '1.0-0' }}</dd></div>
        <div><dt>Average time to decide</dt><dd>@if (d.averageHoursToDecide === null) { None yet } @else { {{ d.averageHoursToDecide }} <small>hours</small> }</dd></div>
      </dl>
      <section class="card">
        <h2>Where requests end up</h2>
        <div class="split" aria-hidden="true">@for (part of parts(); track part.name) { <i [class]="part.kind" [style.flex-grow]="part.total"></i> }</div>
        <ul class="key">@for (part of parts(); track part.name) { <li><i [class]="part.kind"></i>{{ part.name }}<b>{{ part.total }}</b><span>{{ part.share }}%</span></li> }</ul>
      </section>
    } @else if (!error()) {
      <div class="figures waiting" aria-hidden="true"><i></i><i></i><i></i></div>
    }`,
})
export class Overview {
  private api = inject(Api);
  protected data = signal<Dashboard | null>(null);
  protected error = signal('');
  protected parts = computed(() => {
    const d = this.data();
    if (!d) return [];
    const rows = [
      { name: 'Approved', kind: 'APPROVED', total: d.approved }, { name: 'Rejected', kind: 'REJECTED', total: d.rejected },
      { name: 'Cancelled', kind: 'CANCELLED', total: d.cancelled }, { name: 'Pending', kind: 'PENDING', total: d.pending }];
    const all = Math.max(1, rows.reduce((sum, r) => sum + r.total, 0));
    return rows.filter(r => r.total).map(r => ({ ...r, share: Math.round(r.total / all * 100) }));
  });

  constructor() {
    firstValueFrom(this.api.dashboard()).then(d => this.data.set(d), e => this.error.set(problem(e)));
  }
}
