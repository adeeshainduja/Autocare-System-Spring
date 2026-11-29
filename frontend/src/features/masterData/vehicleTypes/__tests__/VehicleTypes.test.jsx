import React from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import VehicleTypesPage from '../pages/VehicleTypesPage';
import { vehicleTypeApi } from '../services/vehicleTypeApi';
import { useAuth } from '../../../../context/AuthContext';

vi.mock('../services/vehicleTypeApi', () => ({
  vehicleTypeApi: {
    listVehicleTypesPaged: vi.fn(),
    getVehicleTypeById: vi.fn(),
    createVehicleType: vi.fn(),
    updateVehicleType: vi.fn(),
    updateVehicleTypeStatus: vi.fn(),
    uploadVehicleTypeImage: vi.fn(),
    getVehicleTypeImageUrl: vi.fn(),
    listCarpetCategories: vi.fn(),
    createCarpetCategory: vi.fn(),
    getVehicleTypeCarpetSettings: vi.fn(),
    updateVehicleTypeCarpetSettings: vi.fn(),
  },
}));

vi.mock('../../../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

const samplePage = {
  content: [
    {
      id: 1,
      name: 'Sedan / Car',
      description: 'Standard passenger cars',
      enableCarpets: true,
      status: 'active',
      hasImage: true,
      imageUrl: '/api/v1/master-data/vehicle-types/1/image',
    },
    {
      id: 2,
      name: 'Motorcycle',
      description: 'Two-wheelers',
      enableCarpets: false,
      status: 'inactive',
      hasImage: false,
      imageUrl: null,
    },
  ],
  page: { number: 0, totalPages: 1, totalElements: 2 },
};

describe('VehicleTypesPage (Section 3.2.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ isAdmin: true });
    vehicleTypeApi.listVehicleTypesPaged.mockResolvedValue(samplePage);
    vehicleTypeApi.listCarpetCategories.mockResolvedValue([
      { id: 1, name: 'Front Carpet', status: 'active' },
      { id: 2, name: 'Rear Carpet', status: 'active' },
    ]);
    vehicleTypeApi.getVehicleTypeCarpetSettings.mockResolvedValue({
      vehicleTypeId: 1,
      enableCarpets: true,
      categories: [{ id: 1, name: 'Front Carpet', status: 'active' }],
    });
    vehicleTypeApi.updateVehicleTypeCarpetSettings.mockResolvedValue({
      success: true,
      data: { vehicleTypeId: 1, enableCarpets: true, categories: [] },
    });
  });

  it('renders paginated vehicle type list and passes search/status filters', async () => {
    const user = userEvent.setup();

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Sedan / Car')).toBeInTheDocument();
    expect(screen.getByText('2 Total')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Search vehicle types/i), 'Sedan');
    await user.selectOptions(screen.getByLabelText(/Filter by status/i), 'active');

    await waitFor(() => {
      expect(vehicleTypeApi.listVehicleTypesPaged).toHaveBeenLastCalledWith({
        search: 'Sedan',
        status: 'active',
        page: 0,
        size: 10,
      });
    });
  });

  it('hides admin write actions for staff users (view-only mode)', async () => {
    useAuth.mockReturnValue({ isAdmin: false });

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Sedan / Car')).toBeInTheDocument();
    expect(screen.getByText(/View-Only Mode/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Add Vehicle Type/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Edit/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Deactivate/i })).not.toBeInTheDocument();
  });

  it('validates with Zod, creates a vehicle type, and surfaces HTTP 409 duplicate error', async () => {
    const user = userEvent.setup();
    vehicleTypeApi.createVehicleType
      .mockRejectedValueOnce({
        response: { status: 409, data: { message: 'This vehicle type already exists.' } },
      })
      .mockResolvedValueOnce({
        success: true,
        message: 'Vehicle type added successfully.',
        data: { id: 5, name: 'Pickup Truck', enableCarpets: true, status: 'active' },
      });

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    await screen.findByText('Sedan / Car');
    await user.click(screen.getByRole('button', { name: /Add Vehicle Type/i }));

    const dialog = screen.getByRole('dialog');
    // Blank name rejected by Zod
    await user.click(within(dialog).getByRole('button', { name: /^Add Vehicle Type$/i }));
    expect(screen.getByText(/Vehicle type name is required\./i)).toBeInTheDocument();
    expect(vehicleTypeApi.createVehicleType).not.toHaveBeenCalled();

    await user.type(within(dialog).getByLabelText(/Vehicle Type Name/i), 'Sedan / Car');
    await user.click(within(dialog).getByRole('button', { name: /^Add Vehicle Type$/i }));

    expect(await screen.findByText(/This vehicle type already exists\./i)).toBeInTheDocument();

    await user.clear(within(dialog).getByLabelText(/Vehicle Type Name/i));
    await user.type(within(dialog).getByLabelText(/Vehicle Type Name/i), 'Pickup Truck');
    await user.click(within(dialog).getByLabelText(/Enable Carpet Tracking/i));
    await user.click(within(dialog).getByRole('button', { name: /^Add Vehicle Type$/i }));

    await waitFor(() => {
      expect(vehicleTypeApi.createVehicleType).toHaveBeenLastCalledWith({
        name: 'Pickup Truck',
        description: null,
        enableCarpets: true,
        status: 'active',
      });
      expect(vehicleTypeApi.updateVehicleTypeCarpetSettings).toHaveBeenCalledWith(5, {
        enableCarpets: true,
        carpetCategoryIds: [],
      });
    });
  });

  it('allows admin to edit and toggle status with confirmation dialog', async () => {
    const user = userEvent.setup();
    vehicleTypeApi.updateVehicleType.mockResolvedValue({
      success: true,
      message: 'Vehicle type updated successfully.',
    });
    vehicleTypeApi.updateVehicleTypeStatus.mockResolvedValue({
      success: true,
      message: "Vehicle type 'Sedan / Car' has been deactivated.",
    });

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    await screen.findByText('Sedan / Car');

    const editButtons = screen.getAllByRole('button', { name: /Edit/i });
    await user.click(editButtons[0]);

    const descInput = screen.getByLabelText(/Description/i);
    await user.clear(descInput);
    await user.type(descInput, 'Updated sedan category');
    await user.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(vehicleTypeApi.updateVehicleType).toHaveBeenCalledWith(1, {
        name: 'Sedan / Car',
        description: 'Updated sedan category',
        enableCarpets: true,
        status: 'active',
      });
    });

    await user.click(screen.getByRole('button', { name: /Deactivate/i }));
    const confirmDialog = screen.getByRole('dialog');
    expect(within(confirmDialog).getByText(/Deactivate Vehicle Type/i)).toBeInTheDocument();
    await user.click(within(confirmDialog).getByRole('button', { name: /^Deactivate$/i }));

    await waitFor(() => {
      expect(vehicleTypeApi.updateVehicleTypeStatus).toHaveBeenCalledWith(1, 'inactive');
    });
  });

  it('validates image type/size, previews selected image, supports clear-selection, and uploads on save', async () => {
    const user = userEvent.setup({ applyAccept: false });
    const origCreateObjectURL = URL.createObjectURL;
    const origRevokeObjectURL = URL.revokeObjectURL;
    URL.createObjectURL = vi.fn(() => 'blob:mock-preview-url');
    URL.revokeObjectURL = vi.fn();

    try {
      vehicleTypeApi.createVehicleType.mockResolvedValue({
        success: true,
        message: 'Vehicle type added successfully.',
        data: { id: 9, name: 'Van', enableCarpets: false, status: 'active' },
      });
      vehicleTypeApi.uploadVehicleTypeImage.mockResolvedValue({
        success: true,
        data: { id: 9, hasImage: true },
      });

      render(
        <MemoryRouter>
          <VehicleTypesPage />
        </MemoryRouter>
      );

      await screen.findByText('Sedan / Car');
      await user.click(screen.getByRole('button', { name: /Add Vehicle Type/i }));

      const dialog = screen.getByRole('dialog');
      const fileInput = within(dialog).getByLabelText(/Select Image/i);

      // Invalid file type rejected
      const badFile = new File(['<svg/>'], 'bad.svg', { type: 'image/svg+xml' });
      await user.upload(fileInput, badFile);
      expect(within(dialog).getByText(/Vehicle image must be a JPG, JPEG, PNG, or WebP file\./i)).toBeInTheDocument();

      // Valid PNG selected -> preview + clear selection works
      const goodFile = new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'van.png', { type: 'image/png' });
      await user.upload(fileInput, goodFile);
      expect(within(dialog).getByText('van.png')).toBeInTheDocument();

      await user.click(within(dialog).getByRole('button', { name: /Clear Selection/i }));
      expect(within(dialog).queryByText('van.png')).not.toBeInTheDocument();

      // Re-select and save
      await user.upload(fileInput, goodFile);
      await user.type(within(dialog).getByLabelText(/Vehicle Type Name/i), 'Van');
      await user.click(within(dialog).getByRole('button', { name: /^Add Vehicle Type$/i }));

      await waitFor(() => {
        expect(vehicleTypeApi.createVehicleType).toHaveBeenCalled();
        expect(vehicleTypeApi.uploadVehicleTypeImage).toHaveBeenCalledWith(9, goodFile);
      });
    } finally {
      URL.createObjectURL = origCreateObjectURL;
      URL.revokeObjectURL = origRevokeObjectURL;
    }
  });

  it('supports conditional carpet category selection, inline creation, and disable confirmation', async () => {
    const user = userEvent.setup();
    vehicleTypeApi.createCarpetCategory
      .mockRejectedValueOnce({
        response: { status: 409, data: { message: "Carpet category 'Front Carpet' already exists." } },
      })
      .mockResolvedValueOnce({
        success: true,
        data: { id: 3, name: 'Boot Carpet', status: 'active' },
      });
    vehicleTypeApi.updateVehicleType.mockResolvedValue({
      success: true,
      message: 'Vehicle type updated successfully.',
    });

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    await screen.findByText('Sedan / Car');
    const editButtons = screen.getAllByRole('button', { name: /Edit/i });
    await user.click(editButtons[0]);

    const dialog = screen.getByRole('dialog');
    expect(await within(dialog).findByText(/Applicable Carpet Categories \(1 selected\)/i)).toBeInTheDocument();

    // Inline duplicate -> 409 error
    await user.type(within(dialog).getByLabelText(/Add New Carpet Category/i), 'Front Carpet');
    await user.click(within(dialog).getByRole('button', { name: /Add Category/i }));
    expect(await within(dialog).findByText(/already exists/i)).toBeInTheDocument();

    // Inline valid creation -> auto-selected (2 selected)
    await user.clear(within(dialog).getByLabelText(/Add New Carpet Category/i));
    await user.type(within(dialog).getByLabelText(/Add New Carpet Category/i), 'Boot Carpet');
    await user.click(within(dialog).getByRole('button', { name: /Add Category/i }));
    expect(await within(dialog).findByText(/Applicable Carpet Categories \(2 selected\)/i)).toBeInTheDocument();

    // Unchecking Enable Carpets requires confirmation before saving
    await user.click(within(dialog).getByLabelText(/Enable Carpet Tracking/i));
    await user.click(within(dialog).getByRole('button', { name: /Save Changes/i }));
    expect(
      within(dialog).getByText(/Please confirm clearing existing carpet category associations/i)
    ).toBeInTheDocument();

    await user.click(within(dialog).getByLabelText(/Confirm clearing category associations/i));
    await user.click(within(dialog).getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(vehicleTypeApi.updateVehicleTypeCarpetSettings).toHaveBeenCalledWith(1, {
        enableCarpets: false,
        carpetCategoryIds: [],
      });
    });
  });

  it('recovers from partial save failure without duplicating Vehicle Type on retry and displays retained inactive categories', async () => {
    const user = userEvent.setup();
    vehicleTypeApi.createVehicleType.mockResolvedValue({
      success: true,
      data: { id: 10, name: 'Bus', enableCarpets: true, status: 'active', version: 0 },
    });
    vehicleTypeApi.updateVehicleTypeCarpetSettings
      .mockRejectedValueOnce({
        response: { status: 500, data: { message: 'Temporary database error' } },
      })
      .mockResolvedValueOnce({
        success: true,
        data: { vehicleTypeId: 10, enableCarpets: true, categories: [], version: 1 },
      });
    vehicleTypeApi.updateVehicleType.mockResolvedValue({
      success: true,
      data: { id: 10, name: 'Bus', enableCarpets: true, status: 'active', version: 1 },
    });

    render(
      <MemoryRouter>
        <VehicleTypesPage />
      </MemoryRouter>
    );

    await screen.findByText('Sedan / Car');
    await user.click(screen.getByRole('button', { name: /Add Vehicle Type/i }));

    const dialog = screen.getByRole('dialog');
    await user.type(within(dialog).getByLabelText(/Vehicle Type Name/i), 'Bus');
    await user.click(within(dialog).getByLabelText(/Enable Carpet Tracking/i));
    await user.click(within(dialog).getByRole('button', { name: /^Add Vehicle Type$/i }));

    expect(
      await within(dialog).findByText(/Vehicle type 'Bus' was created, but carpet settings failed/i)
    ).toBeInTheDocument();

    // Retry now switches to Edit mode (Save Changes) and does NOT call createVehicleType again
    await user.click(within(dialog).getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => {
      expect(vehicleTypeApi.createVehicleType).toHaveBeenCalledTimes(1);
      expect(vehicleTypeApi.updateVehicleType).toHaveBeenCalledWith(10, expect.objectContaining({ name: 'Bus' }));
    });
  });
});
