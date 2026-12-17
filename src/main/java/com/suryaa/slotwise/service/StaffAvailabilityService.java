
package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.StaffAvailabilityRequest;
import com.suryaa.slotwise.dto.StaffAvailabilityResponse;
import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.StaffAvailability;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.exception.ResourceNotFoundException;
import com.suryaa.slotwise.repository.StaffAvailabilityRepository;
import com.suryaa.slotwise.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StaffAvailabilityService {

    private final StaffAvailabilityRepository availabilityRepository;
    private final UserRepository userRepository;

    public StaffAvailabilityService(
            StaffAvailabilityRepository availabilityRepository,
            UserRepository userRepository) {

        this.availabilityRepository = availabilityRepository;
        this.userRepository = userRepository;
    }

    // CREATE STAFF AVAILABILITY

    @Transactional
    public StaffAvailabilityResponse createAvailability(
            StaffAvailabilityRequest request) {

        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessException(
                    "End time must be later than start time",
                    HttpStatus.BAD_REQUEST
            );
        }

        User staff = userRepository.findById(request.staffId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Staff user not found: " + request.staffId()
                ));

        if (staff.getRole() != Role.STAFF) {
            throw new BusinessException(
                    "Selected user is not a staff member",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (!staff.isActive()) {
            throw new BusinessException(
                    "Inactive staff cannot have availability",
                    HttpStatus.CONFLICT
            );
        }

        StaffAvailability availability = new StaffAvailability();

        availability.setStaff(staff);
        availability.setDayOfWeek(request.dayOfWeek());
        availability.setStartTime(request.startTime());
        availability.setEndTime(request.endTime());
        availability.setActive(true);

        StaffAvailability saved =
                availabilityRepository.save(availability);

        return toResponse(saved);
    }

    // GET STAFF AVAILABILITY

    @Transactional(readOnly = true)
    public List<StaffAvailabilityResponse> getStaffAvailability(
            Long staffId) {

        User staff = userRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Staff user not found: " + staffId
                ));

        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new ResourceNotFoundException(
                    "Active staff not found"
            );
        }

        // Fetch only this staff member's active availability
        return availabilityRepository
                .findByStaff_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                        staffId
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // GET LOGGED-IN STAFF AVAILABILITY

    @Transactional(readOnly = true)
    public List<StaffAvailabilityResponse> getMyAvailability(
            String staffEmail) {

        User staff = userRepository.findByEmail(staffEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Staff user not found"
                ));

        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new BusinessException(
                    "Only active staff can view their availability",
                    HttpStatus.FORBIDDEN
            );
        }

        return availabilityRepository
                .findByStaff_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                        staff.getId()
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // CONVERT ENTITY TO RESPONSE DTO

    private StaffAvailabilityResponse toResponse(
            StaffAvailability availability) {

        return new StaffAvailabilityResponse(
                availability.getId(),
                availability.getStaff().getId(),
                availability.getStaff().getFullName(),
                availability.getDayOfWeek(),
                availability.getStartTime(),
                availability.getEndTime(),
                availability.isActive()
        );
    }
}
