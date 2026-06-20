import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import ComplianceDashboard from './ComplianceDashboard';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), defaults: { headers: { common: {} } } },
}));

describe('ComplianceDashboard', () => {
  beforeEach(() => jest.clearAllMocks());

  test('renders heading and a recent audit-log action', async () => {
    api.get.mockImplementation((url) => {
      if (url.includes('/audit-logs')) {
        return Promise.resolve({
          data: { content: [
            { logId: 1, action: 'CREATE', entityType: 'Booking', entityId: 5,
              details: 'Booking created', performedBy: 'system', createdAt: '2026-01-01T10:00:00' },
          ] },
        });
      }
      if (url.includes('/compliance-reports')) return Promise.resolve({ data: { totalElements: 2 } });
      return Promise.resolve({ data: { content: [] } }); // bookings
    });

    render(<MemoryRouter><ComplianceDashboard /></MemoryRouter>);

    expect(await screen.findByText('Compliance Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('CREATE')).toBeInTheDocument();
  });
});
