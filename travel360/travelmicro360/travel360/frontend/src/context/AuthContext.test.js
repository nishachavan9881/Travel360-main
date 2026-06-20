import React from 'react';
import { renderHook, act } from '@testing-library/react';
import { AuthProvider, useAuth } from './AuthContext';
import api from '../services/api';
import toast from 'react-hot-toast';

jest.mock('../services/api', () => ({
  __esModule: true,
  default: { post: jest.fn(), defaults: { headers: { common: {} } } },
}));

jest.mock('react-hot-toast', () => {
  const fn = jest.fn();
  fn.success = jest.fn();
  fn.error = jest.fn();
  return { __esModule: true, default: fn };
});

const wrapper = ({ children }) => <AuthProvider>{children}</AuthProvider>;

describe('AuthContext', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
    delete api.defaults.headers.common['Authorization'];
  });

  test('login stores token + user, updates state and sets auth header', async () => {
    api.post.mockResolvedValue({
      data: { token: 'jwt-token', role: 'TRAVELER', email: 'a@b.com', name: 'Alice', userId: 1 },
    });
    const { result } = renderHook(() => useAuth(), { wrapper });

    let returned;
    await act(async () => { returned = await result.current.login('a@b.com', 'pw'); });

    expect(api.post).toHaveBeenCalledWith('/auth/login', { email: 'a@b.com', password: 'pw' });
    expect(localStorage.getItem('t360_token')).toBe('jwt-token');
    expect(JSON.parse(localStorage.getItem('t360_user')).role).toBe('TRAVELER');
    expect(api.defaults.headers.common['Authorization']).toBe('Bearer jwt-token');
    expect(result.current.user.role).toBe('TRAVELER');
    expect(result.current.isAuthenticated).toBe(true);
    expect(returned.email).toBe('a@b.com');
    expect(toast.success).toHaveBeenCalled();
  });

  test('logout clears token/user and resets state', async () => {
    api.post.mockResolvedValue({ data: { token: 't', role: 'ADMIN', email: 'admin@b.com', userId: 9 } });
    const { result } = renderHook(() => useAuth(), { wrapper });
    await act(async () => { await result.current.login('admin@b.com', 'pw'); });

    act(() => { result.current.logout(); });

    expect(localStorage.getItem('t360_token')).toBeNull();
    expect(localStorage.getItem('t360_user')).toBeNull();
    expect(result.current.user).toBeNull();
    expect(result.current.isAuthenticated).toBe(false);
    expect(api.defaults.headers.common['Authorization']).toBeUndefined();
  });

  test('login with missing credentials returns null and toasts an error', async () => {
    const { result } = renderHook(() => useAuth(), { wrapper });

    let returned;
    await act(async () => { returned = await result.current.login('', ''); });

    expect(returned).toBeNull();
    expect(api.post).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalled();
  });

  test('login failure returns null and surfaces an error toast', async () => {
    api.post.mockRejectedValue({ response: { data: { message: 'bad creds' } } });
    const { result } = renderHook(() => useAuth(), { wrapper });

    let returned;
    await act(async () => { returned = await result.current.login('a@b.com', 'wrong'); });

    expect(returned).toBeNull();
    expect(result.current.isAuthenticated).toBe(false);
    expect(toast.error).toHaveBeenCalledWith('bad creds');
  });

  test('getHomePath maps role to its home route', async () => {
    api.post.mockResolvedValue({ data: { token: 't', role: 'FINANCE_OFFICER', email: 'f@b.com', userId: 3 } });
    const { result } = renderHook(() => useAuth(), { wrapper });
    await act(async () => { await result.current.login('f@b.com', 'pw'); });

    expect(result.current.getHomePath()).toBe('/finance/dashboard');
  });
});
