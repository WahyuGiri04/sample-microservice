package com.pulsetix.booking.web;

import com.pulsetix.booking.dto.BookingResponse;
import com.pulsetix.booking.dto.CreateBookingRequest;
import com.pulsetix.booking.service.BookingService;
import com.pulsetix.common.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<BookingResponse> reserve(
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @Valid @RequestBody CreateBookingRequest request
    ) {
        return ApiResponse.ok("Reservation accepted", bookingService.reserve(idempotencyKey, request));
    }

    @GetMapping("/{bookingId}")
    public ApiResponse<BookingResponse> getById(@PathVariable UUID bookingId) {
        return ApiResponse.ok(bookingService.getBooking(bookingId));
    }

    @GetMapping
    public ApiResponse<List<BookingResponse>> getByUser(@RequestParam String userId) {
        return ApiResponse.ok(bookingService.getUserBookings(userId));
    }
}
