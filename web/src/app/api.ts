import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type Role = 'EMPLOYEE' | 'MANAGER';
export type Status = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
export type RequestType = 'LEAVE' | 'EXPENSE';

export interface Session { token: string; expiresAt: string; userId: string; name: string; role: Role; company: string }
export interface Person { id: string; name: string }
export interface ApprovalRequest {
  id: string; type: RequestType; title: string; details: string | null;
  startDate: string | null; endDate: string | null; amount: number | null;
  status: Status; requester: Person; decidedBy: Person | null; decisionNote: string | null;
  createdAt: string; decidedAt: string | null;
}
export interface Page { items: ApprovalRequest[]; page: number; pages: number; total: number }
export interface NewRequest { type: RequestType; title: string; details: string | null; startDate?: string; endDate?: string; amount?: number }
export interface Dashboard {
  pending: number; approved: number; rejected: number; cancelled: number;
  approvedExpenses: number; averageHoursToDecide: number | null;
}

@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);

  signIn(email: string, password: string) { return this.http.post<Session>('/api/auth/login', { email, password }); }
  list(query: { status?: Status | ''; mine?: boolean; page?: number }) {
    const params: Record<string, string | number | boolean> = { mine: !!query.mine, page: query.page ?? 0, size: 12 };
    if (query.status) params['status'] = query.status;
    return this.http.get<Page>('/api/requests', { params });
  }
  submit(request: NewRequest) { return this.http.post<ApprovalRequest>('/api/requests', request); }
  act(id: string, verb: 'approve' | 'reject' | 'cancel', note?: string) {
    return this.http.post<ApprovalRequest>(`/api/requests/${id}/${verb}`, { note: note || null });
  }
  dashboard() { return this.http.get<Dashboard>('/api/dashboard'); }
}

/** The API explains its refusals, so show its words when there are any. */
export function problem(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.error?.detail) return error.error.detail;
    if (error.status === 0 || error.status >= 502) return "Can't reach the server. Check that the API is running, then try again.";
  }
  return 'Something went wrong. Try again.';
}
