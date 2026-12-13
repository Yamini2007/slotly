package com.slotly.business;

import com.slotly.business.dto.ServiceDeleteResponse;
import com.slotly.business.dto.ServiceRequest;
import com.slotly.business.dto.ServiceResponse;
import com.slotly.common.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner CRUD for services offered by their business.
 * Services referenced by bookings are deactivated rather than deleted.
 */
@Service
public class ServiceCatalogService {

    private final BusinessService businessService;
    private final ServiceOfferingRepository serviceRepository;
    private final BookingConflictChecker bookingConflictChecker;

    public ServiceCatalogService(
            BusinessService businessService,
            ServiceOfferingRepository serviceRepository,
            BookingConflictChecker bookingConflictChecker) {
        this.businessService = businessService;
        this.serviceRepository = serviceRepository;
        this.bookingConflictChecker = bookingConflictChecker;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listOwnerServices(Long ownerId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        return serviceRepository.findByBusinessIdOrderByIdAsc(business.getId())
                .stream()
                .map(ServiceResponse::from)
                .toList();
    }

    @Transactional
    public ServiceResponse createService(Long ownerId, ServiceRequest request) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        ServiceOffering offering = new ServiceOffering(
                business,
                request.name().trim(),
                trimOrNull(request.description()),
                request.durationMinutes(),
                request.price()
        );
        return ServiceResponse.from(serviceRepository.save(offering));
    }

    @Transactional
    public ServiceResponse updateService(Long ownerId, Long serviceId, ServiceRequest request) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        ServiceOffering offering = serviceRepository.findByIdAndBusinessId(serviceId, business.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + serviceId));

        boolean active = request.active() != null ? request.active() : offering.isActive();
        offering.update(
                request.name().trim(),
                trimOrNull(request.description()),
                request.durationMinutes(),
                request.price(),
                active
        );
        return ServiceResponse.from(serviceRepository.save(offering));
    }

    @Transactional
    public ServiceDeleteResponse deleteOrDeactivateService(Long ownerId, Long serviceId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        ServiceOffering offering = serviceRepository.findByIdAndBusinessId(serviceId, business.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + serviceId));

        if (bookingConflictChecker.hasBookingsForService(serviceId)) {
            offering.deactivate();
            ServiceOffering saved = serviceRepository.save(offering);
            return new ServiceDeleteResponse("DEACTIVATED", ServiceResponse.from(saved));
        }

        serviceRepository.delete(offering);
        return new ServiceDeleteResponse("DELETED", null);
    }

    private String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
