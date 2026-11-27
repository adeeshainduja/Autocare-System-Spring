package com.autocare.vehicle;

import com.autocare.common.exception.ApiException;
import com.autocare.vehicle.util.VehicleNumberNormalizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleNumberNormalizerTest {

    @Test
    @DisplayName("Normalizes hyphens, spaces, and lowercase letters to uppercase alphanumeric")
    void normalize_stripsNonAlphanumericAndUppercases() {
        assertThat(VehicleNumberNormalizer.normalize("CAB-1234")).isEqualTo("CAB1234");
        assertThat(VehicleNumberNormalizer.normalize("cab 1234")).isEqualTo("CAB1234");
        assertThat(VehicleNumberNormalizer.normalize("CAB1234")).isEqualTo("CAB1234");
        assertThat(VehicleNumberNormalizer.normalize(" wp / ca-9081 ")).isEqualTo("WPCA9081");
    }

    @Test
    @DisplayName("normalizeRequired rejects empty or punctuation-only values")
    void normalizeRequired_rejectsEmptyNormalized() {
        assertThatThrownBy(() -> VehicleNumberNormalizer.normalizeRequired("---"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> VehicleNumberNormalizer.normalizeRequired("   "))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> VehicleNumberNormalizer.normalizeRequired(null))
                .isInstanceOf(ApiException.class);
    }
}
