package com.slotly.business;

import com.slotly.booking.SlotService;
import com.slotly.booking.dto.SlotResponse;
import com.slotly.business.dto.BusinessDetailResponse;
import com.slotly.business.dto.BusinessResponse;
import com.slotly.common.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints for browsing/searching businesses and inspecting their services and schedule.
 */
@RestController
@RequestMapping("/api/businesses")
@Tag(name = "Businesses (Public)", description = "Search businesses and view services, hours, and holidays")
public class PublicBusinessController {

    private final BusinessService businessService;
    private final SlotService slotService;

    public PublicBusinessController(BusinessService businessService, SlotService slotService) {
        this.businessService = businessService;
        this.slotService = slotService;
    }

    @GetMapping
    @Operation(summary = "Search businesses with optional keyword/city filter and pagination")
    public ResponseEntity<PagedResponse<BusinessResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(businessService.searchBusinesses(q, city, pageable));
    }

    @GetMapping("/{businessId}")
    @Operation(summary = "Get business profile, active services, working hours, and holidays")
    public ResponseEntity<BusinessDetailResponse> getDetails(@PathVariable Long businessId) {
        return ResponseEntity.ok(businessService.getBusinessDetails(businessId));
    }

    @GetMapping("/{businessId}/slots")
    @Operation(summary = "List available booking slots for a service on a given business-local date")
    public ResponseEntity<List<SlotResponse>> getSlots(
            @PathVariable Long businessId,
            @RequestParam Long serviceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(slotService.getAvailableSlots(businessId, serviceId, date));
    }
}
