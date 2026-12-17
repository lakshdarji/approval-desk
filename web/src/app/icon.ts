import { Component, computed, input } from '@angular/core';

const PATHS = {
  inbox: 'M3 13h5l1.5 3h5L16 13h5M5.5 5h13L21 13v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5z',
  list: 'M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01',
  chart: 'M5 20v-7M12 20V4M19 20v-10',
  user: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8M4.5 20a7.5 7.5 0 0 1 15 0',
  plus: 'M12 5v14M5 12h14',
  check: 'M5 12.5l4.5 4.5L19 7.5',
  cross: 'M6 6l12 12M18 6L6 18',
  receipt: 'M6 3.5h12v17l-3-2-3 2-3-2-3 2zM9 8.5h6M9 12.5h6',
  calendar: 'M4 6.5h16V20H4zM4 11h16M8 3.5v5M16 3.5v5',
  exit: 'M14 4h5v16h-5M4 12h11M11 8l4 4-4 4',
} as const;
export type IconName = keyof typeof PATHS;

/** Decorative: the words beside it carry the meaning. */
@Component({
  selector: 'app-icon',
  template: '<svg viewBox="0 0 24 24" aria-hidden="true"><path [attr.d]="path()" /></svg>',
})
export class Icon {
  readonly name = input.required<IconName>();
  protected path = computed(() => PATHS[this.name()]);
}
