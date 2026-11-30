package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.entity.*;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.exception.ForbiddenException;
import com.suryaa.slotwise.exception.ResourceNotFoundException;
import com.suryaa.slotwise.repository.AppointmentAuditRepository;
import com.suryaa.slotwise.repository.AppointmentRepository;
import com.suryaa.slotwise.repository.ClinicServiceRepository;
import com.suryaa.slotwise.repository.StaffAvailabilityRepository;
import com.suryaa.slotwise.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @BeforeEach
    void setUp() {
        lenient().when(clock.getZone())
                .thenReturn(ZoneId.of("Asia/Kolkata"));

        lenient().when(clock.instant())
                .thenReturn(Instant.now());
    }

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private StaffAvailabilityRepository staffAvailabilityRepository;

    @Mock
    private Clock clock;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ClinicServiceRepository clinicServiceRepository;

    @Mock
    private AppointmentAuditRepository appointmentAuditRepository;

    @InjectMocks
    private AppointmentService appointmentService;


    // 1. Service creation

    @Test
    void appointmentServiceShouldBeCreated() {
        assertNotNull(appointmentService);
    }


    // 2. Reject overlapping appointment

    @Test
    void createAppointment_shouldRejectOverlappingSlot() {

        LocalDate date = LocalDate.now().plusDays(7);
        LocalTime time = LocalTime.of(10, 0);

        User patient = createPatient();
        User staff = createStaff();
        ClinicService service = createService();

        mockBookingDetails(patient, staff, service, date);

        when(appointmentRepository.existsOverlappingAppointment(
                eq(3L), eq(date), eq(time),
                eq(time.plusMinutes(30)), anyList()
        )).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, time), "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 3. Successful appointment creation

    @Test
    void createAppointment_shouldCreateSuccessfully() {

        LocalDate date = LocalDate.now().plusDays(7);
        LocalTime time = LocalTime.of(10, 0);

        User patient = createPatient();
        User staff = createStaff();
        ClinicService service = createService();

        mockBookingDetails(patient, staff, service, date);

        when(appointmentRepository.existsOverlappingAppointment(
                eq(3L), eq(date), eq(time),
                eq(time.plusMinutes(30)), anyList()
        )).thenReturn(false);

        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = appointmentService.createAppointment(
                createRequest(date, time), "patient@example.com");

        assertNotNull(response);

        verify(appointmentRepository).save(any(Appointment.class));
        verify(appointmentAuditRepository).save(any(AppointmentAudit.class));
    }


    // 4. Patient not found

    @Test
    void createAppointment_shouldRejectWhenPatientNotFound() {

        LocalDate date = LocalDate.now().plusDays(7);

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, LocalTime.of(10, 0)),
                        "unknown@example.com"));

        verify(userRepository, never()).findByIdWithLock(anyLong());
    }


    // 5. Inactive patient

    @Test
    void createAppointment_shouldRejectInactivePatient() {

        User patient = createPatient();
        patient.setActive(false);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(LocalDate.now().plusDays(7),
                                LocalTime.of(10, 0)),
                        "patient@example.com"));

        verify(userRepository, never()).findByIdWithLock(anyLong());
    }


    // 6. Inactive staff

    @Test
    void createAppointment_shouldRejectInactiveStaff() {

        LocalDate date = LocalDate.now().plusDays(7);

        User patient = createPatient();
        User staff = createStaff();
        staff.setActive(false);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, LocalTime.of(10, 0)),
                        "patient@example.com"));

        verify(clinicServiceRepository, never()).findById(anyLong());
    }


    // 7. Inactive service

    @Test
    void createAppointment_shouldRejectInactiveService() {

        LocalDate date = LocalDate.now().plusDays(7);

        User patient = createPatient();
        User staff = createStaff();
        ClinicService service = createService();
        service.setActive(false);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(clinicServiceRepository.findById(1L))
                .thenReturn(Optional.of(service));

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, LocalTime.of(10, 0)),
                        "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 8. Outside staff availability

    @Test
    void createAppointment_shouldRejectOutsideAvailability() {

        LocalDate date = LocalDate.now().plusDays(7);

        User patient = createPatient();
        User staff = createStaff();
        ClinicService service = createService();

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(clinicServiceRepository.findById(1L))
                .thenReturn(Optional.of(service));

        when(staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        3L, date.getDayOfWeek()))
                .thenReturn(List.of());

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, LocalTime.of(10, 0)),
                        "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 9. Reject past or today's appointment

    @Test
    void createAppointment_shouldRejectNonFutureDate() {

        LocalDate date = LocalDate.now();

        User patient = createPatient();
        User staff = createStaff();
        ClinicService service = createService();

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(clinicServiceRepository.findById(1L))
                .thenReturn(Optional.of(service));

        assertThrows(BusinessException.class,
                () -> appointmentService.createAppointment(
                        createRequest(date, LocalTime.of(10, 0)),
                        "patient@example.com"));

        verify(staffAvailabilityRepository, never())
                .findByStaff_IdAndDayOfWeekAndActiveTrue(anyLong(), any());

        verify(appointmentRepository, never()).save(any());
    }


    // HELPER METHODS

    private User createPatient() {
        User patient = new User();
        patient.setId(1L);
        patient.setFullName("Test Patient");
        patient.setRole(Role.PATIENT);
        patient.setActive(true);
        return patient;
    }

    private User createStaff() {
        User staff = new User();
        staff.setId(3L);
        staff.setFullName("Test Staff");
        staff.setRole(Role.STAFF);
        staff.setActive(true);
        return staff;
    }

    private ClinicService createService() {
        ClinicService service = new ClinicService();
        service.setId(1L);
        service.setName("General Consultation");
        service.setDurationMinutes(30);
        service.setActive(true);
        return service;
    }

    private StaffAvailability createAvailability(
            User staff, LocalDate date) {

        StaffAvailability availability = new StaffAvailability();
        availability.setStaff(staff);
        availability.setDayOfWeek(date.getDayOfWeek());
        availability.setStartTime(LocalTime.of(9, 0));
        availability.setEndTime(LocalTime.of(17, 0));
        availability.setActive(true);

        return availability;
    }

    private CreateAppointmentRequest createRequest(
            LocalDate date, LocalTime time) {

        return new CreateAppointmentRequest(3L, 1L, date, time);
    }

    private void mockBookingDetails(
            User patient,
            User staff,
            ClinicService service,
            LocalDate date) {

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(clinicServiceRepository.findById(1L))
                .thenReturn(Optional.of(service));

        when(staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        3L, date.getDayOfWeek()))
                .thenReturn(List.of(createAvailability(staff, date)));
    }


    // 10. Successful appointment cancellation

    @Test
    void cancelAppointment_shouldCancelSuccessfully() {

        User patient = createPatient();
        Appointment appointment = createTestAppointment(patient);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = appointmentService.cancelAppointment(
                10L, "patient@example.com");

        assertEquals(AppointmentStatus.CANCELLED, response.status());

        verify(appointmentRepository).save(appointment);
        verify(appointmentAuditRepository).save(any(AppointmentAudit.class));
    }


    // 11. Reject cancellation by another patient

    @Test
    void cancelAppointment_shouldRejectDifferentPatient() {

        User patient = createPatient();

        User anotherPatient = new User();
        anotherPatient.setId(2L);
        anotherPatient.setFullName("Another Patient");
        anotherPatient.setRole(Role.PATIENT);
        anotherPatient.setActive(true);

        Appointment appointment = createTestAppointment(patient);

        when(userRepository.findByEmail("another@example.com"))
                .thenReturn(Optional.of(anotherPatient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        assertThrows(ForbiddenException.class,
                () -> appointmentService.cancelAppointment(
                        10L, "another@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 12. Reject cancellation of already cancelled appointment

    @Test
    void cancelAppointment_shouldRejectAlreadyCancelledAppointment() {

        User patient = createPatient();
        Appointment appointment = createTestAppointment(patient);
        appointment.setStatus(AppointmentStatus.CANCELLED);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        assertThrows(BusinessException.class,
                () -> appointmentService.cancelAppointment(
                        10L, "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 13. Successful appointment rescheduling

    @Test
    void rescheduleAppointment_shouldRescheduleSuccessfully() {

        User patient = createPatient();
        User staff = createStaff();

        Appointment appointment = createTestAppointment(patient);

        LocalDate newDate = LocalDate.now().plusDays(10);
        LocalTime newTime = LocalTime.of(11, 0);

        StaffAvailability availability =
                createAvailability(staff, newDate);

        RescheduleAppointmentRequest request =
                new RescheduleAppointmentRequest(newDate, newTime);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        3L, newDate.getDayOfWeek()))
                .thenReturn(List.of(availability));

        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                eq(3L),
                eq(newDate),
                eq(newTime),
                eq(newTime.plusMinutes(30)),
                anyList(),
                eq(10L)
        )).thenReturn(false);

        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = appointmentService.rescheduleAppointment(
                10L, request, "patient@example.com");

        assertEquals(newDate, response.appointmentDate());
        assertEquals(newTime, response.startTime());
        assertEquals(AppointmentStatus.BOOKED, response.status());

        verify(appointmentRepository).save(appointment);
        verify(appointmentAuditRepository).save(any(AppointmentAudit.class));
    }


    // 14. Reject rescheduling to an occupied slot

    @Test
    void rescheduleAppointment_shouldRejectOverlappingSlot() {

        User patient = createPatient();
        User staff = createStaff();

        Appointment appointment = createTestAppointment(patient);

        LocalDate newDate = LocalDate.now().plusDays(10);
        LocalTime newTime = LocalTime.of(11, 0);

        StaffAvailability availability =
                createAvailability(staff, newDate);

        RescheduleAppointmentRequest request =
                new RescheduleAppointmentRequest(newDate, newTime);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        when(userRepository.findByIdWithLock(3L))
                .thenReturn(Optional.of(staff));

        when(staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        3L, newDate.getDayOfWeek()))
                .thenReturn(List.of(availability));

        when(appointmentRepository.existsOverlappingAppointmentExcludingId(
                eq(3L),
                eq(newDate),
                eq(newTime),
                eq(newTime.plusMinutes(30)),
                anyList(),
                eq(10L)
        )).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> appointmentService.rescheduleAppointment(
                        10L, request, "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
        verify(appointmentAuditRepository, never()).save(any());
    }


    // Helper method for cancellation and rescheduling tests

    private Appointment createTestAppointment(User patient) {

        Appointment appointment = new Appointment();

        appointment.setId(10L);
        appointment.setPatient(patient);
        appointment.setStaff(createStaff());
        appointment.setService(createService());
        appointment.setAppointmentDate(LocalDate.now().plusDays(7));
        appointment.setStartTime(LocalTime.of(10, 0));
        appointment.setEndTime(LocalTime.of(10, 30));
        appointment.setStatus(AppointmentStatus.BOOKED);

        return appointment;
    }


    // 15. Get patient appointment history

    @Test
    void getPatientAppointments_shouldReturnHistory() {

        User patient = createPatient();
        Appointment appointment = createTestAppointment(patient);

        Pageable pageable = PageRequest.of(
                0, 10,
                Sort.by(Sort.Direction.DESC, "appointmentDate", "startTime")
        );

        Page<Appointment> appointmentPage =
                new PageImpl<>(List.of(appointment), pageable, 1);

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findByPatient_Id(1L, pageable))
                .thenReturn(appointmentPage);

        var response = appointmentService.getPatientAppointments(
                "patient@example.com", pageable);

        assertEquals(1, response.getTotalElements());
        assertEquals(1, response.getContent().size());

        verify(appointmentRepository).findByPatient_Id(1L, pageable);
    }


    // 16. Reject history request when patient not found

    @Test
    void getPatientAppointments_shouldRejectUnknownPatient() {

        Pageable pageable = PageRequest.of(0, 10);

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> appointmentService.getPatientAppointments(
                        "unknown@example.com", pageable));

        verify(appointmentRepository, never())
                .findByPatient_Id(anyLong(), any(Pageable.class));
    }

    // 17. Reject cancellation when appointment not found

    @Test
    void cancelAppointment_shouldRejectUnknownAppointment() {

        User patient = createPatient();

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> appointmentService.cancelAppointment(
                        99L, "patient@example.com"));

        verify(appointmentRepository, never()).save(any());
    }


    // 18. Reject rescheduling by another patient

    @Test
    void rescheduleAppointment_shouldRejectDifferentPatient() {

        User patient = createPatient();

        User anotherPatient = new User();
        anotherPatient.setId(2L);
        anotherPatient.setFullName("Another Patient");
        anotherPatient.setRole(Role.PATIENT);
        anotherPatient.setActive(true);

        Appointment appointment = createTestAppointment(patient);

        LocalDate newDate = LocalDate.now().plusDays(10);

        RescheduleAppointmentRequest request =
                new RescheduleAppointmentRequest(
                        newDate, LocalTime.of(11, 0));

        when(userRepository.findByEmail("another@example.com"))
                .thenReturn(Optional.of(anotherPatient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        assertThrows(ForbiddenException.class,
                () -> appointmentService.rescheduleAppointment(
                        10L, request, "another@example.com"));

        verify(userRepository, never()).findByIdWithLock(anyLong());
        verify(appointmentRepository, never()).save(any());
    }


    // 19. Reject rescheduling of cancelled appointment

    @Test
    void rescheduleAppointment_shouldRejectCancelledAppointment() {

        User patient = createPatient();

        Appointment appointment = createTestAppointment(patient);
        appointment.setStatus(AppointmentStatus.CANCELLED);

        LocalDate newDate = LocalDate.now().plusDays(10);

        RescheduleAppointmentRequest request =
                new RescheduleAppointmentRequest(
                        newDate, LocalTime.of(11, 0));

        when(userRepository.findByEmail("patient@example.com"))
                .thenReturn(Optional.of(patient));

        when(appointmentRepository.findById(10L))
                .thenReturn(Optional.of(appointment));

        assertThrows(BusinessException.class,
                () -> appointmentService.rescheduleAppointment(
                        10L, request, "patient@example.com"));

        verify(userRepository, never()).findByIdWithLock(anyLong());
        verify(appointmentRepository, never()).save(any());
    }

}
