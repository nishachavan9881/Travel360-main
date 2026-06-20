import api from './api';

// These tests exercise the real axios instance's interceptors directly (no network).
describe('api interceptors', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  test('request interceptor attaches Bearer token when present', () => {
    localStorage.setItem('t360_token', 'abc123');
    const onRequest = api.interceptors.request.handlers[0].fulfilled;

    const cfg = onRequest({ headers: {} });

    expect(cfg.headers.Authorization).toBe('Bearer abc123');
  });

  test('request interceptor adds no auth header when no token', () => {
    const onRequest = api.interceptors.request.handlers[0].fulfilled;

    const cfg = onRequest({ headers: {} });

    expect(cfg.headers.Authorization).toBeUndefined();
  });

  test('401 response clears token/user and redirects to /login', async () => {
    localStorage.setItem('t360_token', 'abc123');
    localStorage.setItem('t360_user', JSON.stringify({ email: 'a@b.com' }));
    const original = window.location;
    Object.defineProperty(window, 'location', {
      configurable: true,
      value: { pathname: '/dashboard', href: '/dashboard' },
    });

    const onReject = api.interceptors.response.handlers[0].rejected;
    await expect(onReject({ response: { status: 401 } })).rejects.toBeDefined();

    expect(localStorage.getItem('t360_token')).toBeNull();
    expect(localStorage.getItem('t360_user')).toBeNull();
    expect(window.location.href).toBe('/login');

    Object.defineProperty(window, 'location', { configurable: true, value: original });
  });

  test('non-401 errors do NOT clear the token', async () => {
    localStorage.setItem('t360_token', 'keepme');
    const onReject = api.interceptors.response.handlers[0].rejected;

    await expect(onReject({ response: { status: 403 } })).rejects.toBeDefined();

    expect(localStorage.getItem('t360_token')).toBe('keepme');
  });
});
