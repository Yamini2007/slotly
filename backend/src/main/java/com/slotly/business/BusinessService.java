package com.slotly.business;

import com.slotly.business.dto.BusinessDetailResponse;
import com.slotly.business.dto.BusinessRequest;
import com.slotly.business.dto.BusinessResponse;
import com.slotly.business.dto.HolidayResponse;
import com.slotly.business.dto.ServiceResponse;
import com.slotly.business.dto.WorkingHoursResponse;
import com.slotly.common.ConflictException;
import com.slotly.common.PagedResponse;
import com.slotly.common.ResourceNotFoundException;
import com.slotly.common.TimeZoneUtils;
import com.slotly.user.User;
import com.slotly.user.UserRepository;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages business profiles for owners and public business search/details for customers.
 */
@Service
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final HolidayRepository holidayRepository;

    public BusinessService(
            BusinessRepository businessRepository,
            UserRepository userRepository,
            ServiceOfferingRepository serviceRepository,
            WorkingHoursRepository workingHoursRepository,
            HolidayRepository holidayRepository) {
        this.businessRepository = businessRepository;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.holidayRepository = holidayRepository;
    }

    @Transactional(readOnly = true)
    public Business requireOwnedBusiness(Long ownerId) {
        return businessRepository.findByOwnerId(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Business profile not found for this owner"));
    }

    @Transactional(readOnly = true)
    public BusinessResponse getMyBusiness(Long ownerId) {
        return BusinessResponse.from(requireOwnedBusiness(ownerId));
    }

    @Transactional
    public BusinessResponse createBusiness(Long ownerId, BusinessRequest request) {
        if (businessRepository.existsByOwnerId(ownerId)) {
            throw new ConflictException("Owner already has a business profile");
        }
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner account not found"));

        String validZone = TimeZoneUtils.parseZoneId(request.timeZone()).getId();
        Business business = new Business(
                owner,
                request.name().trim(),
                request.category().trim(),
                trimOrNull(request.description()),
                request.city().trim(),
                trimOrNull(request.address()),
                validZone
        );
        Business saved = businessRepository.save(business);
        seedDefaultWorkingHours(saved);
        return BusinessResponse.from(saved);
    }

    @Transactional
    public BusinessResponse updateBusiness(Long ownerId, BusinessRequest request) {
        Business business = requireOwnedBusiness(ownerId);
        String validZone = TimeZoneUtils.parseZoneId(request.timeZone()).getId();
        business.updateProfile(
                request.name().trim(),
                request.category().trim(),
                trimOrNull(request.description()),
                request.city().trim(),
                trimOrNull(request.address()),
                validZone
        );
        return BusinessResponse.from(businessRepository.save(business));
    }

    @Transactional(readOnly = true)
    public PagedResponse<BusinessResponse> searchBusinesses(String q, String city, Pageable pageable) {
        String queryPattern = toLikePattern(q);
        String cityPattern = toLikePattern(city);
        Page<Business> page = businessRepository.search(queryPattern, cityPattern, pageable);
        return PagedResponse.from(page, BusinessResponse::from);
    }

    @Transactional(readOnly = true)
    public BusinessDetailResponse getBusinessDetails(Long businessId) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        List<ServiceResponse> services = serviceRepository
                .findByBusinessIdAndActiveTrueOrderByIdAsc(businessId)
                .stream()
                .map(ServiceResponse::from)
                .toList();

        List<WorkingHoursResponse> hours = workingHoursRepository
                .findByBusinessIdOrderByDayOfWeekAsc(businessId)
                .stream()
                .map(WorkingHoursResponse::from)
                .toList();

        List<HolidayResponse> holidays = holidayRepository
                .findByBusinessIdOrderByHolidayDateAsc(businessId)
                .stream()
                .map(HolidayResponse::from)
                .toList();

        return new BusinessDetailResponse(BusinessResponse.from(business), services, hours, holidays);
    }

    private void seedDefaultWorkingHours(Business business) {
        for (short day = 1; day <= 7; day++) {
            boolean weekend = day >= 6;
            WorkingHours wh = new WorkingHours(
                    business,
                    day,
                    weekend ? null : LocalTime.of(9, 0),
                    weekend ? null : LocalTime.of(17, 0),
                    weekend
            );
            workingHoursRepository.save(wh);
        }
    }

    private String toLikePattern(String value) {
        if (value == null || value.isBlank()) {
            return "%";
        }
        return "%" + value.trim().toLowerCase(Locale.ROOT) + "%";
    }

    private String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
