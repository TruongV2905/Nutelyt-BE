package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.ProfileAllergiesRequest;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AllergySelectionServiceTest {
    private final AllergyRepository repository = mock(AllergyRepository.class);
    private final AllergySelectionService service = new AllergySelectionService(repository);

    @Test
    void resolvesOnlyExistingActiveSelections() {
        UUID id = UUID.randomUUID();
        Allergy allergy = Allergy.builder().id(id).name("Peanut").isActive(true).build();
        when(repository.findAllByIdInAndIsActiveTrue(Set.of(id))).thenReturn(List.of(allergy));
        assertEquals(Set.of(allergy), service.resolveActive(Set.of(id)));
        UUID missingId = UUID.randomUUID();
        when(repository.findAllByIdInAndIsActiveTrue(Set.of(id, missingId))).thenReturn(List.of(allergy));
        assertThrows(GlobalException.class, () -> service.resolveActive(Set.of(id, missingId)));
    }

    @Test
    void trimsAndDeduplicatesPrivateNamesWithoutWritingToCatalog() {
        assertEquals(Set.of("Pollen"), service.normalizeCustom(
                new LinkedHashSet<>(List.of(" Pollen ", "pollen", "POLLEN"))));
        verifyNoInteractions(repository);
    }

    @Test
    void handlesEmptySelectionsAndRejectsInvalidNames() {
        assertTrue(service.resolveActive(null).isEmpty());
        assertTrue(service.normalizeCustom(null).isEmpty());
        assertTrue(service.normalizeCustom(Set.of()).isEmpty());
        assertThrows(GlobalException.class, () -> service.normalizeCustom(Set.of("   ")));
        assertThrows(GlobalException.class, () -> service.normalizeCustom(Set.of("x".repeat(101))));
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(null);
        assertThrows(GlobalException.class, () -> service.resolveActive(ids));
    }

    @Test
    void acceptsOmittedNullAndEmptyOptionalAllergies() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new ProfileAllergiesRequest();
            assertTrue(factory.getValidator().validate(request).isEmpty());
            request.setAllergyIds(null);
            request.setCustomAllergies(null);
            assertTrue(factory.getValidator().validate(request).isEmpty());
            request.setAllergyIds(Set.of());
            request.setCustomAllergies(Set.of());
            assertTrue(factory.getValidator().validate(request).isEmpty());
        }
    }

    @Test
    void validatesRequestElements() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new ProfileAllergiesRequest();
            request.setCustomAllergies(Set.of(" ", "x".repeat(101)));
            assertEquals(2, factory.getValidator().validate(request).size());
        }
    }
}
