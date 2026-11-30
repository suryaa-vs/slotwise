
package com.suryaa.slotwise;
import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.entity.*;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.repository.*;
import com.suryaa.slotwise.service.AppointmentService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
@SpringBootTest
@ActiveProfiles("test")
class AppointmentConcurrencyIntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClinicServiceRepository clinicServiceRepository;

    @Autowired
    private StaffAvailabilityRepository staffAvailabilityRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Test
    void shouldPreventDoubleBookingForSameStaffAndTime() throws Exception {
        String testId = UUID.randomUUID().toString();
        User patient1 = createUser(
                "Patient One", "patient1-" + testId + "@test.com", Role.PATIENT);

        User patient2 = createUser(
                "Patient Two", "patient2-" + testId + "@test.com", Role.PATIENT);

        User staff = createUser(
                "Test Staff", "staff-" + testId + "@test.com", Role.STAFF);

        // Create active service
        ClinicService service = new ClinicService();
        service.setName("Test Consultation");
        service.setDescription("Concurrency test");
        service.setDurationMinutes(30);
        service.setPrice(new BigDecimal("500.00"));
        service.setActive(true);
        service = clinicServiceRepository.saveAndFlush(service);

        // Choose a future date
        LocalDate appointmentDate = LocalDate.now().plusDays(7);
        DayOfWeek day = appointmentDate.getDayOfWeek();

        // Set staff availability
        StaffAvailability availability = new StaffAvailability();
        availability.setStaff(staff);
        availability.setDayOfWeek(day);
        availability.setStartTime(LocalTime.of(9, 0));
        availability.setEndTime(LocalTime.of(18, 0));
        availability.setActive(true);

        staffAvailabilityRepository.saveAndFlush(availability);

        CreateAppointmentRequest request1 =
                new CreateAppointmentRequest(
                        staff.getId(),
                        service.getId(),
                        appointmentDate,
                        LocalTime.of(10, 0)
                );

        CreateAppointmentRequest request2 =
                new CreateAppointmentRequest(
                        staff.getId(),
                        service.getId(),
                        appointmentDate,
                        LocalTime.of(10, 0)
                );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> booking1 = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    appointmentService.createAppointment(
                            request1, patient1.getEmail());
                    return true;
                } catch (BusinessException exception) {
                    return false;
                }
            });

            Future<Boolean> booking2 = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    appointmentService.createAppointment(
                            request2, patient2.getEmail());
                    return true;
                } catch (BusinessException exception) {
                    return false;
                }
            });

            assertTrue(ready.await(10, TimeUnit.SECONDS));

            // Release both booking requests together
            start.countDown();

            boolean result1 = booking1.get(30, TimeUnit.SECONDS);
            boolean result2 = booking2.get(30, TimeUnit.SECONDS);

            // Exactly one booking must succeed
            assertNotEquals(result1, result2,
                    "Exactly one booking should succeed");

            List<Appointment> appointments =
                    appointmentRepository
                            .findByStaff_IdAndAppointmentDateAndStatusIn(
                                    staff.getId(),
                                    appointmentDate,
                                    List.of(
                                            AppointmentStatus.BOOKED,
                                            AppointmentStatus.CONFIRMED
                                    )
                            );

            assertEquals(1, appointments.size(),
                    "Only one appointment should be saved");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldPreventConcurrentReschedulingToSameSlot() throws Exception {
        String testId = UUID.randomUUID().toString();

        User patient1 = createUser(
                "Patient One", "reschedule1-" + testId + "@test.com", Role.PATIENT);

        User patient2 = createUser(
                "Patient Two", "reschedule2-" + testId + "@test.com", Role.PATIENT);

        User staff = createUser(
                "Test Staff", "reschedule-staff-" + testId + "@test.com", Role.STAFF);

        ClinicService service = new ClinicService();
        service.setName("Reschedule Test Service " + testId);
        service.setDescription("Reschedule concurrency test");
        service.setDurationMinutes(30);
        service.setPrice(new BigDecimal("500.00"));
        service.setActive(true);
        service = clinicServiceRepository.saveAndFlush(service);

        LocalDate appointmentDate = LocalDate.now().plusDays(14);

        StaffAvailability availability = new StaffAvailability();
        availability.setStaff(staff);
        availability.setDayOfWeek(appointmentDate.getDayOfWeek());
        availability.setStartTime(LocalTime.of(9, 0));
        availability.setEndTime(LocalTime.of(18, 0));
        availability.setActive(true);
        staffAvailabilityRepository.saveAndFlush(availability);

        // Create two appointments at different times.
        CreateAppointmentRequest booking1 = new CreateAppointmentRequest(
                staff.getId(), service.getId(),
                appointmentDate, LocalTime.of(9, 0));

        CreateAppointmentRequest booking2 = new CreateAppointmentRequest(
                staff.getId(), service.getId(),
                appointmentDate, LocalTime.of(11, 0));

        AppointmentResponse response1 =
                appointmentService.createAppointment(booking1, patient1.getEmail());

        AppointmentResponse response2 =
                appointmentService.createAppointment(booking2, patient2.getEmail());

        RescheduleAppointmentRequest rescheduleRequest =
                new RescheduleAppointmentRequest(
                        appointmentDate, LocalTime.of(10, 0));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> reschedule1 = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    appointmentService.rescheduleAppointment(
                            response1.id(), rescheduleRequest, patient1.getEmail());
                    return true;
                } catch (BusinessException exception) {
                    return false;
                }
            });

            Future<Boolean> reschedule2 = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    appointmentService.rescheduleAppointment(
                            response2.id(), rescheduleRequest, patient2.getEmail());
                    return true;
                } catch (BusinessException exception) {
                    return false;
                }
            });

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            boolean result1 = reschedule1.get(30, TimeUnit.SECONDS);
            boolean result2 = reschedule2.get(30, TimeUnit.SECONDS);

            assertNotEquals(result1, result2,
                    "Exactly one reschedule should succeed");

            List<Appointment> appointments =
                    appointmentRepository
                            .findByStaff_IdAndAppointmentDateAndStatusIn(
                                    staff.getId(),
                                    appointmentDate,
                                    List.of(
                                            AppointmentStatus.BOOKED,
                                            AppointmentStatus.CONFIRMED
                                    ));

            long appointmentsAtTargetTime = appointments.stream()
                    .filter(appointment ->
                            appointment.getStartTime().equals(LocalTime.of(10, 0)))
                    .count();

            assertEquals(1, appointmentsAtTargetTime,
                    "Only one appointment should occupy the target slot");

        } finally {
            executor.shutdownNow();
        }
    }

    private User createUser(String name, String email, Role role) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPassword("test-password");
        user.setRole(role);
        user.setActive(true);

        return userRepository.saveAndFlush(user);
    }
}
