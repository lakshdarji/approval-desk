import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Api, problem } from './api';
import { Icon } from './icon';
import { SessionStore } from './session';

@Component({
  selector: 'app-sign-in',
  imports: [Icon, ReactiveFormsModule],
  template: `
    <main class="door">
      <form [formGroup]="form" (ngSubmit)="submit()">
        <div class="brand"><span class="mark"><app-icon name="check" /></span><strong>Approval Desk</strong></div>
        <div><h1>Welcome back</h1><p class="sub">Leave and expenses, from asked to answered.</p></div>
        <label>Email<input type="email" formControlName="email" autocomplete="username"></label>
        <label>Password<input type="password" formControlName="password" autocomplete="current-password"></label>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        <button type="submit" [disabled]="busy()">Sign in</button>
        <div class="demo">
          <p>Demo with made-up people. Pick one to fill in the email. The password is in the README.</p>
          @for (person of people; track person.email) {
            <button type="button" class="chip" (click)="form.patchValue({ email: person.email })"><b>{{ person.name }}</b> {{ person.about }}</button>
          }
        </div>
      </form>
      <section class="pitch" aria-hidden="true">
        <div class="float one"><span class="kind EXPENSE"><app-icon name="receipt" /></span><div><b>Train to client site</b><small>Priya · $48.20</small></div><span class="pill APPROVED">approved</span></div>
        <div class="float two"><span class="kind LEAVE"><app-icon name="calendar" /></span><div><b>Summer holiday</b><small>Tom · 5 to 12 Aug</small></div><span class="pill PENDING">pending</span></div>
        <div class="float three"><span class="kind EXPENSE"><app-icon name="receipt" /></span><div><b>Desk monitor</b><small>Zoe · $219.00</small></div><span class="pill APPROVED">approved</span></div>
      </section>
    </main>`,
})
export class SignIn {
  private api = inject(Api);
  private session = inject(SessionStore);
  private router = inject(Router);
  protected error = signal('');
  protected busy = signal(false);
  protected people = [
    { name: 'Maya', about: 'manager, Birch Studio', email: 'maya@birch.example' },
    { name: 'Priya', about: 'employee, Birch Studio', email: 'priya@birch.example' },
    { name: 'Daniel', about: 'manager, Harbour Logistics', email: 'daniel@harbour.example' },
  ];
  protected form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: Validators.required }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });

  async submit() {
    if (this.form.invalid) { this.error.set('Enter your email and password.'); return; }
    this.busy.set(true); this.error.set('');
    const { email, password } = this.form.getRawValue();
    try {
      this.session.start(await firstValueFrom(this.api.signIn(email, password)));
      await this.router.navigateByUrl('/');
    } catch (e) { this.error.set(problem(e)); }
    this.busy.set(false);
  }
}
