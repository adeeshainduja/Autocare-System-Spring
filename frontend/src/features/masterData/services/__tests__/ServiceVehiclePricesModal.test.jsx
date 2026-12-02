import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import ServiceVehiclePricesModal from '../components/ServiceVehiclePricesModal';
import { servicesApi } from '../servicesApi';

vi.mock('../servicesApi', () => ({
  servicesApi: {
    getServiceVehiclePrices: vi.fn(),
    updateServiceVehiclePrices: vi.fn(),
  },
}));

describe('ServiceVehiclePricesModal (Phase 6.2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads vehicle type prices and allows Admin to save updated pricing', async () => {
    const user = userEvent.setup();
    const onSaved = vi.fn();
    const onClose = vi.fn();

    servicesApi.getServiceVehiclePrices.mockResolvedValue([
      {
        vehicleTypeId: 1,
        vehicleTypeName: 'Car',
        vehicleTypeStatus: 'active',
        servicePrice: 2000,
        serviceCost: 800,
        configured: true,
      },
      {
        vehicleTypeId: 2,
        vehicleTypeName: 'SUV',
        vehicleTypeStatus: 'active',
        servicePrice: null,
        serviceCost: null,
        configured: false,
      },
    ]);

    servicesApi.updateServiceVehiclePrices.mockResolvedValue({
      message: 'Service prices and costs updated successfully.',
      data: [],
    });

    render(
      <ServiceVehiclePricesModal
        isOpen={true}
        service={{ id: 10, code: 'SRV-001', name: 'Full Wash' }}
        isAdmin={true}
        onClose={onClose}
        onSaved={onSaved}
      />
    );

    expect(await screen.findByText('Car')).toBeInTheDocument();
    expect(screen.getByText('SUV')).toBeInTheDocument();

    const suvPriceInput = screen.getByLabelText('Price for SUV');
    await user.type(suvPriceInput, '3500');

    await user.click(screen.getByRole('button', { name: /Save Pricing/i }));

    await waitFor(() => {
      expect(servicesApi.updateServiceVehiclePrices).toHaveBeenCalledWith(10, [
        { vehicleTypeId: 1, servicePrice: 2000, serviceCost: 800 },
        { vehicleTypeId: 2, servicePrice: 3500, serviceCost: null },
      ]);
    });

    expect(onSaved).toHaveBeenCalledWith('Service prices and costs updated successfully.');
    expect(onClose).toHaveBeenCalled();
  });
});
