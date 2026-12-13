package com.slotly.booking;

import com.slotly.booking.dto.BookingResponse;
import com.slotly.common.PagedResponse;
import com.slotly.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/owner/bookings")
@PreAuthorize("hasRole('OWNER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Bookings (Owner)", description = "View appointments for the authenticated owner's business")
public class OwnerBookingController {

    private final BookingService bookingService;

    public OwnerBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    @Operation(summary = "List bookings for the authenticated owner's business", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PagedResponse<BookingResponse>> listBusinessBookings(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) BookingStatus status,
            @PageableDefault(size = 20, sort = "startTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(bookingService.listOwnerBookings(currentUser.getId(), status, pageable));
    }
}
