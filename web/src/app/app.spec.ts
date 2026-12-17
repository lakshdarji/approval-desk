import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ApprovalRequest, Page, Session } from './api';
import { NewRequestForm } from './new-request';
import { RequestList } from './request-list';
import { SessionStore, withToken } from './session';

const manager: Session = { token: 'abc', expiresAt: '2999-01-01T00:00:00Z', userId: 'm1', name: 'Maya', role: 'MANAGER', company: 'Birch' };
const request = (id: string, requester: string): ApprovalRequest => ({
  id, type: 'EXPENSE', title: 'Team lunch', details: null, startDate: null, endDate: null, amount: 84.5, status: 'PENDING',
  requester: { id: requester, name: 'Priya' }, decidedBy: null, decisionNote: null, createdAt: '2026-01-05T10:00:00Z', decidedAt: null });
const page = (...items: ApprovalRequest[]): Page => ({ items, page: 0, pages: 1, total: items.length });
const settle = () => new Promise(done => setTimeout(done));

describe('Approval Desk', () => {
  let http: HttpTestingController;
  const button = (f: ComponentFixture<unknown>, name: string) =>
    [...(f.nativeElement as HTMLElement).querySelectorAll('button')].find(b => b.textContent?.trim() === name);

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [
      provideRouter([{ path: '**', children: [] }]), provideHttpClient(withInterceptors([withToken])), provideHttpClientTesting()] });
    TestBed.inject(SessionStore).start(manager);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  async function open(view: string) {
    const fixture = TestBed.createComponent(RequestList);
    fixture.componentRef.setInput('view', view);
    fixture.detectChanges();
    await settle();
    return fixture;
  }

  async function queue(...items: ApprovalRequest[]) {
    const fixture = await open('queue');
    const call = http.expectOne(r => r.url === '/api/requests' && r.params.get('status') === 'PENDING');
    expect(call.request.headers.get('Authorization')).toBe('Bearer abc');
    call.flush(page(...items));
    await settle();
    fixture.detectChanges();
    return fixture;
  }

  it('approves a request, then reloads the queue', async () => {
    const fixture = await queue(request('r1', 'p1'));
    button(fixture, 'Approve')!.click();
    http.expectOne('/api/requests/r1/approve').flush({});
    await settle();
    http.expectOne(r => r.url === '/api/requests').flush(page());
    await settle();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('all caught up');
  });

  it('does not offer managers a decision on their own request', async () => {
    const fixture = await queue(request('r1', 'm1'));
    expect(button(fixture, 'Approve')).toBeUndefined();
    expect(button(fixture, 'Cancel request')).toBeDefined();
  });

  it('asks for a reason before rejecting', async () => {
    const fixture = await queue(request('r1', 'p1'));
    button(fixture, 'Reject')!.click();
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.why').dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Say why');
  });

  it('ends the session when the API no longer accepts the token', async () => {
    await open('mine');
    http.expectOne(r => r.url === '/api/requests').flush(null, { status: 401, statusText: 'Unauthorized' });
    await settle();
    expect(TestBed.inject(SessionStore).current()).toBeNull();
  });

  it('checks an expense has an amount before sending it', async () => {
    const fixture = TestBed.createComponent(NewRequestForm);
    fixture.detectChanges();
    const title: HTMLInputElement = fixture.nativeElement.querySelector('[formControlName=title]');
    title.value = 'Taxi';
    title.dispatchEvent(new Event('input'));
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('amount above zero');
  });
});
