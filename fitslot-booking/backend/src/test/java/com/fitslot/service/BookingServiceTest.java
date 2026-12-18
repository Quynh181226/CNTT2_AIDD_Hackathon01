package com.fitslot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleLogRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class BookingServiceTest {
  private final BookingRepository bookings = mock(BookingRepository.class);
  private final RescheduleLogRepository history = mock(RescheduleLogRepository.class);
  private final BookingService service = new BookingService(bookings, mock(TrainerRepository.class), history, "2026-12-22");

  private Booking booking(long id, String date, String time, int price) {
    Trainer trainer = new Trainer();
    trainer.setId(1L);
    trainer.setCategory(ClassCategory.YOGA);
    trainer.setSessionMinutes(60);
    Booking booking = new Booking();
    booking.setId(id);
    booking.setTrainer(trainer);
    booking.setSessionDate(LocalDate.parse(date));
    booking.setStartTime(LocalTime.parse(time));
    booking.setPrice(price);
    return booking;
  }

  @Test
  void rescheduleRoundsHalfUpAndChecksOnlyActiveSessions() {
    Booking booking = booking(8, "2026-12-25", "19:00", 185_000);
    when(bookings.findById(8L)).thenReturn(Optional.of(booking));
    when(bookings.findByTrainerIdAndSessionDateAndStatusIn(any(), any(), any())).thenReturn(List.of());
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(history.findByBookingIdOrderByIdAsc(8L)).thenReturn(List.of());

    Map<String, Object> result = service.rescheduleBooking(8L, "2026-12-26", "07:00");

    assertThat(result.get("fee")).isEqualTo(19_000);
    assertThat(booking.getRescheduleFee()).isEqualTo(19_000);
    assertThat(booking.getRescheduleCount()).isEqualTo(1);
    verify(bookings).findByTrainerIdAndSessionDateAndStatusIn(1L, LocalDate.parse("2026-12-26"),
        List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN));
    verify(history).save(any());
  }

  @Test
  void checkInMissingBookingReturns404() {
    when(bookings.findById(404L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.checkInBooking(404L))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void gymCancellationRefundsPriceAndRescheduleFees() {
    Booking booking = booking(9, "2026-12-27", "08:00", 150_000);
    booking.setRescheduleFee(45_000);
    when(bookings.findById(9L)).thenReturn(Optional.of(booking));
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    Booking cancelled = service.cancelBooking(9L, "GYM");

    assertThat(cancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
    assertThat(cancelled.getCancelFee()).isZero();
    assertThat(cancelled.getRefundAmount()).isEqualTo(195_000);
  }

  @Test
  void pastBookedSessionCanBeMarkedNoShow() {
    Booking booking = booking(14, "2026-12-19", "19:00", 250_000);
    when(bookings.findById(14L)).thenReturn(Optional.of(booking));
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    Booking missed = service.markNoShow(14L);

    assertThat(missed.getStatus()).isEqualTo(BookingStatus.CANCELLED);
    assertThat(missed.getCancelFee()).isEqualTo(250_000);
    assertThat(missed.getRefundAmount()).isZero();
  }
}
