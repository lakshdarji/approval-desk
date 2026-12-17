import { Injectable, signal } from '@angular/core';

/** A short confirmation that outlives the page that caused it. */
@Injectable({ providedIn: 'root' })
export class Toast {
  readonly message = signal('');
  private timer?: ReturnType<typeof setTimeout>;

  show(message: string) {
    clearTimeout(this.timer);
    this.message.set(message);
    this.timer = setTimeout(() => this.message.set(''), 4000);
  }
}
