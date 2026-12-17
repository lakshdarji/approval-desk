import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Api, NewRequest, RequestType, problem } from './api';
import { Icon } from './icon';
import { Toast } from './toast';

const text = (value = '') => new FormControl(value, { nonNullable: true });

@Component({
  selector: 'app-new-request',
  imports: [Icon, ReactiveFormsModule],
  template: `
    <div class="top"><div><h1>New request</h1><p class="sub">A manager will get back to you here.</p></div></div>
    <form class="sheet" [formGroup]="form" (ngSubmit)="submit()">
      <fieldset><legend>What is it for?</legend>
        <label class="pick"><input type="radio" formControlName="type" value="EXPENSE"><app-icon name="receipt" /> Expense</label>
        <label class="pick"><input type="radio" formControlName="type" value="LEAVE"><app-icon name="calendar" /> Leave</label></fieldset>
      <label>Title<input formControlName="title" [placeholder]="form.controls.type.value === 'EXPENSE' ? 'Train to client site' : 'Summer holiday'" maxlength="120"></label>
      @if (form.controls.type.value === 'EXPENSE') {
        <label>Amount in dollars<input type="number" formControlName="amount" min="0.01" step="0.01" inputmode="decimal"></label>
      } @else {
        <div class="two"><label>First day<input type="date" formControlName="startDate"></label>
          <label>Last day<input type="date" formControlName="endDate" [min]="form.controls.startDate.value"></label></div>
      }
      <label>Details, if they help<textarea formControlName="details" rows="3" maxlength="1000"></textarea></label>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      <button type="submit" [disabled]="busy()">Send request</button>
    </form>`,
})
export class NewRequestForm {
  private api = inject(Api);
  private router = inject(Router);
  private toast = inject(Toast);
  protected error = signal('');
  protected busy = signal(false);
  protected form = new FormGroup({
    type: new FormControl<RequestType>('EXPENSE', { nonNullable: true }),
    title: new FormControl('', { nonNullable: true, validators: Validators.required }),
    amount: new FormControl<number | null>(null),
    startDate: text(), endDate: text(), details: text(),
  });

  /** What's missing, or an empty string. The API checks all of this again. */
  private missing(): string {
    const v = this.form.getRawValue();
    if (!v.title.trim()) return 'Give the request a title.';
    if (v.type === 'EXPENSE') return v.amount && v.amount > 0 ? '' : 'Enter an amount above zero.';
    if (!v.startDate || !v.endDate) return 'Choose the first and last day.';
    return v.endDate < v.startDate ? "The last day can't be before the first day." : '';
  }

  async submit() {
    this.error.set(this.missing());
    if (this.error()) return;
    const v = this.form.getRawValue();
    const request: NewRequest = { type: v.type, title: v.title.trim(), details: v.details.trim() || null };
    if (v.type === 'EXPENSE') request.amount = v.amount!;
    else { request.startDate = v.startDate; request.endDate = v.endDate; }
    this.busy.set(true);
    try { await firstValueFrom(this.api.submit(request)); this.toast.show('Request sent'); await this.router.navigateByUrl('/mine'); }
    catch (e) { this.error.set(problem(e)); }
    this.busy.set(false);
  }
}
