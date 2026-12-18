package com.fitslot.service;

import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.repository.BookingRepository;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
  private final BookingRepository bookingRepository;

  public ReportService(BookingRepository bookingRepository) { this.bookingRepository = bookingRepository; }

  public record CategoryReport(ClassCategory category, long checkedInCount, long cancelledCount, long revenue) {}

  public Map<String, Object> monthly(String rawMonth) {
    if (rawMonth == null || !rawMonth.matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM month");
    }
    YearMonth month;
    try {
      month = YearMonth.parse(rawMonth);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM month");
    }
    List<Booking> bookings = bookingRepository.findAll();
    List<CategoryReport> categories = new ArrayList<>();
    for (ClassCategory category : ClassCategory.values()) {
      long checkedIn = 0;
      long cancelled = 0;
      long revenue = 0;
      for (Booking booking : bookings) {
        if (booking.getTrainer().getCategory() != category || !YearMonth.from(booking.getSessionDate()).equals(month)) continue;
        if (booking.getStatus() == BookingStatus.CHECKED_IN) checkedIn++;
        else if (booking.getStatus() == BookingStatus.CANCELLED) cancelled++;
        else continue;
        revenue += (long) booking.getPrice() + booking.getRescheduleFee() - booking.getRefundAmount();
      }
      categories.add(new CategoryReport(category, checkedIn, cancelled, revenue));
    }
    return Map.of("month", rawMonth, "categories", categories);
  }
}
