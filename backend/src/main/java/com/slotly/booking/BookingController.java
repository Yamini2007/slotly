package com.slotly.booking;

import com.slotly.booking.dto.BookingResponse;
import com.slotly.booking.dto.CreateBookingRequest;
import com.slotly.booking.dto.RescheduleBookingRequest;
import com.slotly.common.PagedResponse;
import com.slotly.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Bookings", description = "Create, view, reschedule, cancel, and complete appointments")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Book an available slot as a customer", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<BookingResponse> createBooking(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateBookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createBooking(currentUser.getId(), request));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "List bookings for the authenticated customer", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PagedResponse<BookingResponse>> myBookings(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) BookingStatus status,
            @PageableDefault(size = 20, sort = "startTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(bookingService.listCustomerBookings(currentUser.getId(), status, pageable));
    }

    @PatchMapping("/{bookingId}/cancel")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'OWNER')")
    @Operation(summary = "Cancel a confirmed booking (customer or business owner)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<BookingResponse> cancelBooking(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long bookingId) {
        return ResponseEntity.ok(bookingService.cancelBooking(currentUser.getId(), bookingId));
    }

    @PatchMapping("/{bookingId}/reschedule")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Reschedule a confirmed booking to a new available slot", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<BookingResponse> rescheduleBooking(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long bookingId,
            @Valid @RequestBody RescheduleBookingRequest request) {
        return ResponseEntity.ok(bookingService.rescheduleBooking(currentUser.getId(), bookingId, request));
    }

    @PatchMapping("/{bookingId}/complete")
    @PreAuthorize("hasRole('OWNER')")
    @Operation(summary = "Mark a confirmed booking as completed (business owner)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<BookingResponse> completeBooking(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long bookingId) {
        return ResponseEntity.ok(bookingService.completeBooking(currentUser.getId(), bookingId));
    }
}
