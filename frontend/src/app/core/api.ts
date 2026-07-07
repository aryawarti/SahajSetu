/**
 * Service base URLs.
 *
 * Phase 2 note: the SPA still calls each service directly (each allows CORS from :4200).
 * When the API Gateway lands, all of these collapse into ONE gateway URL — only this
 * file changes, which is exactly why the URLs are centralized here.
 */
export const API = {
  identity: 'http://localhost:8081',
  eligibility: 'http://localhost:8082',
  document: 'http://localhost:8083',
  ai: 'http://localhost:8084',
  application: 'http://localhost:8085',
  notification: 'http://localhost:8086',
} as const;
