package com.slotly.business;

import com.slotly.business.dto.BusinessRequest;
import com.slotly.business.dto.BusinessResponse;
import com.slotly.business.dto.HolidayRequest;
import com.slotly.business.dto.HolidayResponse;
import com.slotly.business.dto.ServiceDeleteResponse;
import com.slotly.business.dto.ServiceRequest;
import com.slotly.business.dto.ServiceResponse;
import com.slotly.business.dto.WorkingHoursResponse;
import com.slotly.business.dto.WorkingHoursUpdateRequest;
import com.slotly.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-only endpoints for managing the authenticated owner's business profile.
 */
@RestController
@RequestMapping("/api/owner/business")
@PreAuthorize("hasRole('OWNER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Business (Owner)", description = "Manage the authenticated owner's business profile")
public class OwnerBusinessController {

    private final BusinessService businessService;
    private final ServiceCatalogService serviceCatalogService;
    private final ScheduleService scheduleService;

    public OwnerBusinessController(
            BusinessService businessService,
            ServiceCatalogService serviceCatalogService,
            ScheduleService scheduleService) {
        this.businessService = businessService;
        this.serviceCatalogService = serviceCatalogService;
        this.scheduleService = scheduleService;
    }

    @GetMapping
    @Operation(
            summary = "Get the authenticated owner's business profile",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<BusinessResponse> getMyBusiness(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(businessService.getMyBusiness(currentUser.getId()));
    }

    @PostMapping
    @Operation(
            summary = "Create the authenticated owner's business profile",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<BusinessResponse> createBusiness(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody BusinessRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(businessService.createBusiness(currentUser.getId(), request));
    }

    @PutMapping
    @Operation(
            summary = "Update the authenticated owner's business profile",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<BusinessResponse> updateBusiness(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody BusinessRequest request) {
        return ResponseEntity.ok(businessService.updateBusiness(currentUser.getId(), request));
    }

    @GetMapping("/services")
    @Operation(
            summary = "List all services for the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<ServiceResponse>> listServices(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(serviceCatalogService.listOwnerServices(currentUser.getId()));
    }

    @PostMapping("/services")
    @Operation(
            summary = "Add a service to the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<ServiceResponse> createService(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(serviceCatalogService.createService(currentUser.getId(), request));
    }

    @PutMapping("/services/{serviceId}")
    @Operation(
            summary = "Update a service belonging to the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<ServiceResponse> updateService(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long serviceId,
            @Valid @RequestBody ServiceRequest request) {
        return ResponseEntity.ok(serviceCatalogService.updateService(currentUser.getId(), serviceId, request));
    }

    @DeleteMapping("/services/{serviceId}")
    @Operation(
            summary = "Delete or deactivate a service belonging to the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<ServiceDeleteResponse> deleteService(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long serviceId) {
        return ResponseEntity.ok(serviceCatalogService.deleteOrDeactivateService(currentUser.getId(), serviceId));
    }

    @GetMapping("/working-hours")
    @Operation(
            summary = "Get weekly working hours for the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<WorkingHoursResponse>> getWorkingHours(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(scheduleService.getWorkingHours(currentUser.getId()));
    }

    @PutMapping("/working-hours")
    @Operation(
            summary = "Update weekly working hours for the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<WorkingHoursResponse>> updateWorkingHours(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody WorkingHoursUpdateRequest request) {
        return ResponseEntity.ok(scheduleService.updateWorkingHours(currentUser.getId(), request));
    }

    @GetMapping("/holidays")
    @Operation(
            summary = "List holidays for the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<HolidayResponse>> listHolidays(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(scheduleService.listHolidays(currentUser.getId()));
    }

    @PostMapping("/holidays")
    @Operation(
            summary = "Add a holiday for the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<HolidayResponse> addHoliday(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody HolidayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(scheduleService.addHoliday(currentUser.getId(), request));
    }

    @DeleteMapping("/holidays/{holidayId}")
    @Operation(
            summary = "Remove a holiday from the authenticated owner's business",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<Void> deleteHoliday(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long holidayId) {
        scheduleService.deleteHoliday(currentUser.getId(), holidayId);
        return ResponseEntity.noContent().build();
    }
}
