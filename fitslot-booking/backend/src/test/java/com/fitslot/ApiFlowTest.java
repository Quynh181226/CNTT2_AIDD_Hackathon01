package com.fitslot;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleLogRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:fitslot-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "fitslot.today=2026-12-22"
})
@AutoConfigureMockMvc
class ApiFlowTest {
  @Autowired MockMvc mvc;
  @Autowired BookingRepository bookings;
  @Autowired TrainerRepository trainers;
  @Autowired RescheduleLogRepository history;

  @BeforeEach
  void reset() {
    history.deleteAll();
    bookings.deleteAll();
    trainers.deleteAll();
  }

  private Trainer trainer(ClassCategory category, int price) {
    Trainer trainer = new Trainer();
    trainer.setName("Test trainer");
    trainer.setCategory(category);
    trainer.setSessionPrice(price);
    trainer.setSessionMinutes(60);
    return trainers.save(trainer);
  }

  private Booking booking(Trainer trainer, String date, String time) {
    Booking booking = new Booking();
    booking.setTrainer(trainer);
    booking.setMemberName("Test member");
    booking.setSessionDate(LocalDate.parse(date));
    booking.setStartTime(LocalTime.parse(time));
    booking.setPrice(trainer.getSessionPrice());
    booking.setStatus(BookingStatus.BOOKED);
    return bookings.save(booking);
  }

  @Test
  void sortingFiltersAndCheckInStatusCodes() throws Exception {
    Trainer yoga = trainer(ClassCategory.YOGA, 185_000);
    Trainer boxing = trainer(ClassCategory.BOXING, 250_000);
    Booking later = booking(yoga, "2026-12-24", "06:00");
    Booking today = booking(yoga, "2026-12-22", "07:00");
    booking(boxing, "2026-12-22", "06:00");

    mvc.perform(get("/api/bookings").param("category", "YOGA"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.bookings[0].id").value(today.getId()))
        .andExpect(jsonPath("$.bookings[1].id").value(later.getId()));
    mvc.perform(get("/api/bookings").param("category", "INVALID"))
        .andExpect(status().isBadRequest());
    mvc.perform(post("/api/bookings/{id}/check-in", today.getId())
        .header("Origin", "http://127.0.0.1:5173"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.status").value("CHECKED_IN"));
    mvc.perform(post("/api/bookings/{id}/check-in", later.getId()))
        .andExpect(status().isConflict());
    mvc.perform(post("/api/bookings/999999/check-in"))
        .andExpect(status().isNotFound());
  }

  @Test
  void reschedulingPersistsHistoryAndCancellationFlowsIntoReport() throws Exception {
    Trainer yoga = trainer(ClassCategory.YOGA, 185_000);
    Booking target = booking(yoga, "2026-12-25", "19:00");
    booking(yoga, "2026-12-26", "08:00");
    String path = "/api/bookings/" + target.getId();

    mvc.perform(post(path + "/reschedule").contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-26\",\"newStartTime\":\"07:30\"}"))
        .andExpect(status().isConflict());
    mvc.perform(post(path + "/reschedule").contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-26\",\"newStartTime\":\"07:00\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(19_000))
        .andExpect(jsonPath("$.history.length()").value(1));
    mvc.perform(get(path)).andExpect(status().isOk())
        .andExpect(jsonPath("$.history[0].newStartTime").value("07:00"));
    mvc.perform(post(path + "/cancel").contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"GYM\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.refundAmount").value(204_000));
    mvc.perform(post(path + "/check-in")).andExpect(status().isConflict());
    mvc.perform(get("/api/reports/monthly").param("month", "2026-12"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.categories[0].cancelledCount").value(1))
        .andExpect(jsonPath("$.categories[0].revenue").value(0));
    mvc.perform(get("/api/reports/monthly").param("month", "2026-13"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void rescheduleFeeBandsAndLimit() throws Exception {
    Trainer trainer = trainer(ClassCategory.FITNESS, 175_000);
    Booking midday = booking(trainer, "2026-12-25", "10:00");
    Booking evening = booking(trainer, "2026-12-27", "10:00");
    Booking maxed = booking(trainer, "2026-12-29", "10:00");
    maxed.setRescheduleCount(2);
    bookings.save(maxed);

    mvc.perform(post("/api/bookings/{id}/reschedule", midday.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-26\",\"newStartTime\":\"12:00\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(35_000));
    mvc.perform(post("/api/bookings/{id}/reschedule", evening.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-28\",\"newStartTime\":\"17:00\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(53_000));
    mvc.perform(post("/api/bookings/{id}/reschedule", maxed.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-30\",\"newStartTime\":\"11:00\"}"))
        .andExpect(status().isConflict());
    mvc.perform(post("/api/bookings/{id}/reschedule", midday.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"newDate\":\"2026-12-35\",\"newStartTime\":\"16:30\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void cancellationTimingNoShowAndReportValidation() throws Exception {
    Trainer trainer = trainer(ClassCategory.BOXING, 220_000);
    Booking oneDay = booking(trainer, "2026-12-23", "09:00");
    Booking sameDay = booking(trainer, "2026-12-22", "11:00");
    Booking missed = booking(trainer, "2026-12-19", "19:00");
    Booking advance = booking(trainer, "2026-12-28", "09:00");

    mvc.perform(post("/api/bookings/{id}/cancel", oneDay.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"OTHER\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(post("/api/bookings/{id}/cancel", oneDay.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"MEMBER\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.cancelFee").value(66_000))
        .andExpect(jsonPath("$.booking.refundAmount").value(154_000));
    mvc.perform(post("/api/bookings/{id}/cancel", sameDay.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"MEMBER\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.cancelFee").value(110_000));
    mvc.perform(post("/api/bookings/{id}/cancel", advance.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"MEMBER\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.cancelFee").value(0));
    mvc.perform(post("/api/bookings/{id}/cancel", missed.getId()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"cancelledBy\":\"MEMBER\"}"))
        .andExpect(status().isConflict());
    mvc.perform(post("/api/bookings/{id}/no-show", missed.getId()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.booking.refundAmount").value(0));
    mvc.perform(get("/api/reports/monthly")).andExpect(status().isBadRequest());
  }
}
