import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import CorpDashboard from './CorpDashboard';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), put: jest.fn(), defaults: { headers: { common: {} } } },
}));

describe('CorpDashboard', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    localStorage.setItem('user', JSON.stringify({ email: 'mgr@acme.com', companyName: 'Acme' }));
  });

  test('renders heading and a pending business booking in the approval queue', async () => {
    api.get.mockImplementation((url) => {
      if (url.includes('/bookings')) {
        return Promise.resolve({
          data: { content: [
            { bookingId: 9, customerId: 2, purpose: 'BUSINESS', bookingCompany: 'Acme',
              status: 'PENDING', amount: 4000, itemType: 'FLIGHT', date: '2026-02-01',
              approverManagerEmail: '', createdAt: new Date().toISOString() },
          ] },
        });
      }
      return Promise.resolve({ data: { content: [] } });
    });

    render(<MemoryRouter><CorpDashboard /></MemoryRouter>);

    expect(await screen.findByText('Corporate Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('#9')).toBeInTheDocument();
  });
});
