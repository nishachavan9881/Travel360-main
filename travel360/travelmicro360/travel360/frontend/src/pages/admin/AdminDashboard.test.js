import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import AdminDashboard from './AdminDashboard';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), defaults: { headers: { common: {} } } },
}));

describe('AdminDashboard', () => {
  beforeEach(() => jest.clearAllMocks());

  test('renders heading and recent bookings from paginated API responses', async () => {
    api.get.mockImplementation((url) => {
      if (url.includes('/bookings')) {
        return Promise.resolve({
          data: { totalElements: 1, content: [
            { bookingId: 101, customerId: 2, itemType: 'FLIGHT', date: '2026-01-01', amount: 5000, status: 'CONFIRMED' },
          ] },
        });
      }
      if (url.includes('/inventories')) return Promise.resolve({ data: { totalElements: 3, content: [{ itemType: 'FLIGHT' }] } });
      return Promise.resolve({ data: { totalElements: 7, content: [] } });
    });

    render(<MemoryRouter><AdminDashboard /></MemoryRouter>);

    expect(await screen.findByText('Admin Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('#101')).toBeInTheDocument();
  });
});
