import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import LoginPage from './LoginPage';

const mockNavigate = jest.fn();
jest.mock('react-router-dom', () => ({
  ...jest.requireActual('react-router-dom'),
  useNavigate: () => mockNavigate,
}));

const mockLogin = jest.fn();
jest.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ login: mockLogin, loading: false }),
  ROLE_HOME: { TRAVELER: '/traveler/home', ADMIN: '/admin/dashboard' },
}));

describe('LoginPage (React Hook Form)', () => {
  beforeEach(() => jest.clearAllMocks());

  test('shows validation errors and does not call login on empty submit', async () => {
    render(<LoginPage />);

    await userEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByText('Email is required')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(mockLogin).not.toHaveBeenCalled();
  });

  test('submits credentials to the login service and navigates on success', async () => {
    mockLogin.mockResolvedValue({ role: 'TRAVELER' });
    render(<LoginPage />);

    await userEvent.type(screen.getByPlaceholderText('name@company.com'), 'alice@demo.com');
    await userEvent.type(screen.getByPlaceholderText('••••••••'), 'secret');
    await userEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => expect(mockLogin).toHaveBeenCalledWith('alice@demo.com', 'secret'));
    await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith('/traveler/home'));
  });

  test('does not navigate when login fails (returns null)', async () => {
    mockLogin.mockResolvedValue(null);
    render(<LoginPage />);

    await userEvent.type(screen.getByPlaceholderText('name@company.com'), 'bad@demo.com');
    await userEvent.type(screen.getByPlaceholderText('••••••••'), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => expect(mockLogin).toHaveBeenCalled());
    expect(mockNavigate).not.toHaveBeenCalled();
  });
});
