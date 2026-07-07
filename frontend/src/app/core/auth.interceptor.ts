import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';
import { LanguageService } from './language.service';

/**
 * Attaches to every API call:
 *  - Authorization: the citizen's JWT (who is asking)
 *  - X-Language: the active language (how to phrase answers — spec §11.5)
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = inject(AuthService).token();
  const lang = inject(LanguageService).lang();

  let headers = req.headers.set('X-Language', lang);
  if (token) {
    headers = headers.set('Authorization', `Bearer ${token}`);
  }
  return next(req.clone({ headers }));
};
