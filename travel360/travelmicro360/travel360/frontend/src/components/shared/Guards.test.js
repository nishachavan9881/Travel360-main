import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { ProtectedRoute, RoleGuard } from './Guards';
import { useAuth } from '../../context/AuthContext';

jest.mock('../../context/AuthContext', () => ({ useAuth: jest.fn() }));

function renderAt(path, element) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path={path} element={element} />
        <Route path="/login" element={<div>LOGIN PAGE</div>} />
        <Route path="/unauthorized" element={<div>NOT ALLOWED</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('ProtectedRoute', () => {
  test('redirects unauthenticated users to /login', () => {
    useAuth.mockReturnValue({ isAuthenticated: false });
    renderAt('/secret', <ProtectedRoute><div>SECRET</div></ProtectedRoute>);

    expect(screen.getByText('LOGIN PAGE')).toBeInTheDocument();
    expect(screen.queryByText('SECRET')).not.toBeInTheDocument();
  });

  test('renders children when authenticated', () => {
    useAuth.mockReturnValue({ isAuthenticated: true });
    renderAt('/secret', <ProtectedRoute><div>SECRET</div></ProtectedRoute>);

    expect(screen.getByText('SECRET')).toBeInTheDocument();
  });
});

describe('RoleGuard', () => {
  test('allows a user whose role is in the allowed list', () => {
    useAuth.mockReturnValue({ user: { role: 'ADMIN' } });
    renderAt('/admin', <RoleGuard allowed={['ADMIN']}><div>ADMIN AREA</div></RoleGuard>);

    expect(screen.getByText('ADMIN AREA')).toBeInTheDocument();
  });

  test('blocks a wrong role by redirecting to /unauthorized', () => {
    useAuth.mockReturnValue({ user: { role: 'TRAVELER' } });
    renderAt('/admin', <RoleGuard allowed={['ADMIN']}><div>ADMIN AREA</div></RoleGuard>);

    expect(screen.getByText('NOT ALLOWED')).toBeInTheDocument();
    expect(screen.queryByText('ADMIN AREA')).not.toBeInTheDocument();
  });

  test('redirects to /login when there is no user', () => {
    useAuth.mockReturnValue({ user: null });
    renderAt('/admin', <RoleGuard allowed={['ADMIN']}><div>ADMIN AREA</div></RoleGuard>);

    expect(screen.getByText('LOGIN PAGE')).toBeInTheDocument();
  });
});
