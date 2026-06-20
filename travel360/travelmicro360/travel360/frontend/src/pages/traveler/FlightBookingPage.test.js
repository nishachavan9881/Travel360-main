import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import FlightBookingPage from './FlightBookingPage';
import { AuthProvider } from '../../context/AuthContext';
import api from '../../services/api';
import toast from 'react-hot-toast';

jest.mock('../../services/api', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), defaults: { headers: { common: {} } } },
}));

jest.mock('react-hot-toast', () => {
  const fn = jest.fn();
  fn.success = jest.fn();
  fn.error = jest.fn();
  return { __esModule: true, default: fn };
});

const inventory = { partnerId: 2, itemType: 'FLIGHT', price: 1000, name: 'Test Flight', details: '{}' };

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/book/flight/5']}>
      <AuthProvider>
        <Routes>
          <Route path="/book/flight/:id" element={<FlightBookingPage />} />
          <Route path="/traveler/trips" element={<div>My Trips</div>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('FlightBookingPage (booking form)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    // PERSONAL traveler (no companyName) -> instant-confirm path, no manager lookup
    localStorage.setItem('t360_user', JSON.stringify({ userId: 1, name: 'Trav', role: 'TRAVELER' }));
    api.get.mockImplementation((url) =>
      url.includes('/inventories') ? Promise.resolve({ data: inventory }) : Promise.resolve({ data: {} })
    );
  });

  test('blocks submit and shows a validation toast when passenger details are incomplete', async () => {
    renderPage();
    const confirm = await screen.findByRole('button', { name: /confirm booking/i });

    // Name is prefilled from the user, but age/ID are empty -> validation fails.
    await userEvent.click(confirm);

    expect(toast.error).toHaveBeenCalled();
    expect(api.post).not.toHaveBeenCalled();
  });

  test('submits to the booking checkout service and shows success on completion', async () => {
    api.post.mockResolvedValue({ data: { bookingId: 123, status: 'CONFIRMED', invoiceId: 1, paymentId: 1, reservationId: 1 } });
    renderPage();
    await screen.findByRole('button', { name: /confirm booking/i });

    await userEvent.type(screen.getByRole('spinbutton'), '30'); // age
    await userEvent.type(screen.getByPlaceholderText('As per selected ID'), 'AB1234'); // ID number
    await userEvent.click(screen.getByRole('button', { name: /confirm booking/i }));

    await waitFor(() => expect(api.post).toHaveBeenCalledWith('/bookings/checkout', expect.objectContaining({
      inventoryId: 5, itemType: 'FLIGHT', purpose: 'PERSONAL',
    })));
    expect(toast.success).toHaveBeenCalledWith('Booking confirmed');
    expect(await screen.findByText('Booking Confirmed')).toBeInTheDocument();
  });

  test('shows a failure toast when the booking service errors', async () => {
    api.post.mockRejectedValue({ response: { data: { message: 'Booking failed' } } });
    renderPage();
    await screen.findByRole('button', { name: /confirm booking/i });

    await userEvent.type(screen.getByRole('spinbutton'), '30');
    await userEvent.type(screen.getByPlaceholderText('As per selected ID'), 'AB1234');
    await userEvent.click(screen.getByRole('button', { name: /confirm booking/i }));

    await waitFor(() => expect(toast.error).toHaveBeenCalledWith('Booking failed'));
  });
});
