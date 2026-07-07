import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { API } from './api';
import { AuthResponse } from './models';

@Injectable({ providedIn: 'root' })
export class AuthService {

  private http = inject(HttpClient);

  /** Kept in localStorage so a page refresh doesn't log the citizen out. */
  readonly token = signal<string | null>(localStorage.getItem('sahajsetu.token'));
  readonly fullName = signal<string | null>(localStorage.getItem('sahajsetu.name'));

  isLoggedIn(): boolean {
    return this.token() !== null;
  }

  register(email: string, password: string, fullName: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API.identity}/auth/register`, { email, password, fullName })
      .pipe(tap(res => this.storeSession(res)));
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API.identity}/auth/login`, { email, password })
      .pipe(tap(res => this.storeSession(res)));
  }

  logout(): void {
    this.token.set(null);
    this.fullName.set(null);
    localStorage.removeItem('sahajsetu.token');
    localStorage.removeItem('sahajsetu.name');
  }

  private storeSession(res: AuthResponse): void {
    this.token.set(res.token);
    this.fullName.set(res.fullName);
    localStorage.setItem('sahajsetu.token', res.token);
    localStorage.setItem('sahajsetu.name', res.fullName);
  }
}
