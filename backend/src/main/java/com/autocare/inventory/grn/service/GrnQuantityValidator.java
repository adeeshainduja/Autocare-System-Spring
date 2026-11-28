package com.autocare.inventory.grn.service;

import com.autocare.common.exception.ApiException;
import com.autocare.inventory.product.entity.Product;
import com.autocare.inventory.uom.entity.UnitOfMeasurement;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Enforces UOM-aware discrete vs. fractional quantity rules matching Laravel QuantityFormatter.
 */
public final class GrnQuantityValidator {

    private static final Set<String> DISCRETE_NAMES = Set.of(
            "item", "packet", "piece", "pcs", "unit", "box", "set", "pair", "pack"
    );
    private static final Set<String> DISCRETE_CODES = Set.of(
            "itm", "pkt", "pcs", "unt", "box", "set", "pr"
    );

    private GrnQuantityValidator() {
    }

    public static boolean allowsFractional(UnitOfMeasurement uom) {
        if (uom == null) {
            return true;
        }
        String name = uom.getName() != null ? uom.getName().trim().toLowerCase() : "";
        String code = uom.getCode() != null ? uom.getCode().trim().toLowerCase() : "";
        return !DISCRETE_NAMES.contains(name) && !DISCRETE_CODES.contains(code);
    }

    public static void validateForProduct(Product product, BigDecimal purchaseQty, BigDecimal freeQty) {
        UnitOfMeasurement uom = product.getUom();
        if (allowsFractional(uom)) {
            return;
        }

        String uomLabel = uom != null && uom.getName() != null ? uom.getName() : "this unit";
        if (purchaseQty != null && !isWholeNumber(purchaseQty)) {
            throw new ApiException(
                    String.format(
                            "Product '%s' is measured in %s and requires a whole-number purchased quantity.",
                            product.getName(),
                            uomLabel
                    ),
                    HttpStatus.BAD_REQUEST
            );
        }
        if (freeQty != null && !isWholeNumber(freeQty)) {
            throw new ApiException(
                    String.format(
                            "Product '%s' is measured in %s and requires a whole-number free quantity.",
                            product.getName(),
                            uomLabel
                    ),
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private static boolean isWholeNumber(BigDecimal value) {
        return value.stripTrailingZeros().scale() <= 0;
    }
}
