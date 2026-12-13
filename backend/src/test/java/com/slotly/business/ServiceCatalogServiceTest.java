package com.slotly.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.slotly.business.dto.ServiceDeleteResponse;
import com.slotly.business.dto.ServiceRequest;
import com.slotly.business.dto.ServiceResponse;
import com.slotly.common.ResourceNotFoundException;
import com.slotly.user.Role;
import com.slotly.user.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ServiceCatalogServiceTest {

    @Mock
    private BusinessService businessService;

    @Mock
    private ServiceOfferingRepository serviceRepository;

    @Mock
    private BookingConflictChecker bookingConflictChecker;

    @InjectMocks
    private ServiceCatalogService serviceCatalogService;

    private Business business;

    @BeforeEach
    void setUp() {
        User owner = new User("Owner", "owner@example.com", "hash", Role.OWNER, "UTC");
        ReflectionTestUtils.setField(owner, "id", 1L);
        business = new Business(owner, "Studio", "Salon", "Desc", "Austin", "123 Main", "America/Chicago");
        ReflectionTestUtils.setField(business, "id", 10L);
    }

    @Test
    void listOwnerServicesReturnsServicesForBusiness() {
        ServiceOffering offering = new ServiceOffering(
                business, "Haircut", "Standard cut", 30, new BigDecimal("25.00"));
        ReflectionTestUtils.setField(offering, "id", 100L);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByBusinessIdOrderByIdAsc(10L)).thenReturn(List.of(offering));

        List<ServiceResponse> result = serviceCatalogService.listOwnerServices(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().id()).isEqualTo(100L);
        assertThat(result.getFirst().name()).isEqualTo("Haircut");
    }

    @Test
    void createServiceTrimsFieldsAndPersistsOffering() {
        ServiceRequest request = new ServiceRequest(
                "  Deep Massage  ", "   ", 60, new BigDecimal("80.00"), null);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.save(any(ServiceOffering.class))).thenAnswer(inv -> {
            ServiceOffering saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 101L);
            return saved;
        });

        ServiceResponse response = serviceCatalogService.createService(1L, request);

        assertThat(response.id()).isEqualTo(101L);
        assertThat(response.businessId()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("Deep Massage");
        assertThat(response.description()).isNull();
        assertThat(response.durationMinutes()).isEqualTo(60);
        assertThat(response.price()).isEqualByComparingTo("80.00");
        assertThat(response.active()).isTrue();
    }

    @Test
    void updateServiceUpdatesFieldsAndKeepsActiveWhenNull() {
        ServiceOffering existing = new ServiceOffering(
                business, "Old Name", "Old desc", 30, new BigDecimal("30.00"));
        ReflectionTestUtils.setField(existing, "id", 102L);
        ReflectionTestUtils.setField(existing, "active", false);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByIdAndBusinessId(102L, 10L)).thenReturn(Optional.of(existing));
        when(serviceRepository.save(existing)).thenReturn(existing);

        ServiceRequest update = new ServiceRequest(
                "  New Name ", " New desc ", 45, new BigDecimal("45.50"), null);
        ServiceResponse response = serviceCatalogService.updateService(1L, 102L, update);

        assertThat(response.name()).isEqualTo("New Name");
        assertThat(response.description()).isEqualTo("New desc");
        assertThat(response.durationMinutes()).isEqualTo(45);
        assertThat(response.price()).isEqualByComparingTo("45.50");
        assertThat(response.active()).isFalse();
    }

    @Test
    void updateServiceThrowsWhenServiceDoesNotBelongToOwner() {
        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByIdAndBusinessId(999L, 10L)).thenReturn(Optional.empty());

        ServiceRequest request = new ServiceRequest(
                "Cut", null, 30, new BigDecimal("20.00"), true);

        assertThatThrownBy(() -> serviceCatalogService.updateService(1L, 999L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteOrDeactivateServiceHardDeletesWhenNoBookingsExist() {
        ServiceOffering existing = new ServiceOffering(
                business, "Trim", null, 20, new BigDecimal("15.00"));
        ReflectionTestUtils.setField(existing, "id", 103L);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByIdAndBusinessId(103L, 10L)).thenReturn(Optional.of(existing));
        when(bookingConflictChecker.hasBookingsForService(103L)).thenReturn(false);

        ServiceDeleteResponse response = serviceCatalogService.deleteOrDeactivateService(1L, 103L);

        assertThat(response.action()).isEqualTo("DELETED");
        assertThat(response.service()).isNull();
        verify(serviceRepository).delete(existing);
        verify(serviceRepository, never()).save(any());
    }

    @Test
    void deleteOrDeactivateServiceDeactivatesWhenBookingsExist() {
        ServiceOffering existing = new ServiceOffering(
                business, "Coloring", null, 90, new BigDecimal("120.00"));
        ReflectionTestUtils.setField(existing, "id", 104L);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByIdAndBusinessId(104L, 10L)).thenReturn(Optional.of(existing));
        when(bookingConflictChecker.hasBookingsForService(104L)).thenReturn(true);
        when(serviceRepository.save(existing)).thenReturn(existing);

        ServiceDeleteResponse response = serviceCatalogService.deleteOrDeactivateService(1L, 104L);

        assertThat(response.action()).isEqualTo("DEACTIVATED");
        assertThat(response.service()).isNotNull();
        assertThat(response.service().active()).isFalse();
        verify(serviceRepository, never()).delete(any());
    }

    @Test
    void deleteOrDeactivateServiceThrowsWhenNotFound() {
        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(serviceRepository.findByIdAndBusinessId(555L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> serviceCatalogService.deleteOrDeactivateService(1L, 555L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
