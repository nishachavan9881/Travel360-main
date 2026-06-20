import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import TravelerHome from './TravelerHome';
import { AuthProvider } from '../../context/AuthContext';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), defaults: { headers: { common: {} } } },
}));

describe('TravelerHome', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    localStorage.setItem('t360_user', JSON.stringify({ userId: 1, name: 'Trav', role: 'TRAVELER' }));
    api.get.mockResolvedValue({ data: { content: [] } });
  });

  test('renders the search hero and feature highlights', async () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <TravelerHome />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Secure Booking')).toBeInTheDocument();
    expect(screen.getByText('Instant Confirmation')).toBeInTheDocument();
  });
});
