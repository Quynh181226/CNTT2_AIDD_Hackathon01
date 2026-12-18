package com.fitslot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportServiceTest {
  @Test
  void countsCompletedAndCancelledSessionsAndIncludesEmptyCategories() {
    BookingRepository repository = mock(BookingRepository.class);
    Trainer trainer = new Trainer();
    trainer.setCategory(ClassCategory.YOGA);
    Booking completed = new Booking();
    completed.setTrainer(trainer);
    completed.setSessionDate(LocalDate.parse("2026-12-18"));
    completed.setStatus(BookingStatus.CHECKED_IN);
    completed.setPrice(175_000);
    completed.setRescheduleFee(35_000);
    Booking booked = new Booking();
    booked.setTrainer(trainer);
    booked.setSessionDate(LocalDate.parse("2026-12-24"));
    booked.setPrice(100_000);
    when(repository.findAll()).thenReturn(List.of(completed, booked));

    Map<String, Object> result = new ReportService(repository).monthly("2026-12");
    @SuppressWarnings("unchecked")
    List<ReportService.CategoryReport> rows = (List<ReportService.CategoryReport>) result.get("categories");
    assertThat(rows).hasSize(3);
    assertThat(rows.get(0).checkedInCount()).isEqualTo(1);
    assertThat(rows.get(0).revenue()).isEqualTo(210_000);
    assertThat(rows.get(1).revenue()).isZero();
  }
}
