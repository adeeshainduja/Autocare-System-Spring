package com.autocare.inventory.grn.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateGrnRequest(
        @NotNull(message = "Please select a supplier.")
        Long supplierId,

        @Size(max = 100, message = "Supplier invoice number must not exceed 100 characters.")
        String supplierInvoiceNumber,

        @NotNull(message = "Received date is required.")
        LocalDate receivedDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters.")
        String notes,

        @NotEmpty(message = "Please add at least one product item to the GRN.")
        List<@Valid CreateGrnItemRequest> items
) {
}
