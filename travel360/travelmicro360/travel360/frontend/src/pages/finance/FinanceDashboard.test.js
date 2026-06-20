import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import FinanceDashboard from './FinanceDashboard';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), defaults: { headers: { common: {} } } },
}));

describe('FinanceDashboard', () => {
  beforeEach(() => jest.clearAllMocks());

  test('renders heading and a recent payment row', async () => {
    api.get.mockImplementation((url) => {
      if (url.includes('/invoices')) {
        return Promise.resolve({ data: { content: [{ invoiceId: 1, amount: 1000, status: 'PAID' }] } });
      }
      if (url.includes('/payments')) {
        return Promise.resolve({ data: { content: [{ paymentId: 55, bookingId: 9, amount: 1000, method: 'UPI', status: 'COMPLETED' }] } });
      }
      // settlements + lookups
      return Promise.resolve({ data: { content: [] } });
    });

    render(<MemoryRouter><FinanceDashboard /></MemoryRouter>);

    expect(await screen.findByText('Finance Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('#55')).toBeInTheDocument();
  });
});
