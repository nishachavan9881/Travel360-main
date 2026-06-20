import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import AgentDashboard from './AgentDashboard';
import api from '../../services/api';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), defaults: { headers: { common: {} } } },
}));

const AGENT_EMAIL = 'agent@demo.com';
const booking = {
  bookingId: 7, customerId: 2, itemType: 'FLIGHT', date: '2026-01-01',
  amount: 5000, status: 'CONFIRMED', createdBy: AGENT_EMAIL,
  createdAt: new Date().toISOString(),
};

function mockApi(bookingsPayload) {
  api.get.mockImplementation((url) => {
    if (url.includes('/bookings')) return Promise.resolve({ data: bookingsPayload });
    // useLookups hits /users and /partners
    return Promise.resolve({ data: { content: [] } });
  });
}

describe('AgentDashboard', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    localStorage.setItem('user', JSON.stringify({ email: AGENT_EMAIL }));
  });

  // Covers the `res.data.content || res.data` shape: PAGINATED form
  test('renders bookings from a paginated {content:[...]} response', async () => {
    mockApi({ content: [booking] });
    render(<MemoryRouter><AgentDashboard /></MemoryRouter>);

    expect(await screen.findByText('Agent Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('#7')).toBeInTheDocument();
  });

  // Covers the `res.data.content || res.data` shape: BARE ARRAY form
  test('renders bookings from a bare array response', async () => {
    mockApi([booking]);
    render(<MemoryRouter><AgentDashboard /></MemoryRouter>);

    expect(await screen.findByText('Agent Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('#7')).toBeInTheDocument();
  });
});
