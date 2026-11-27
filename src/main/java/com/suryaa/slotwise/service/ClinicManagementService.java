package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.CreateServiceRequest;
import com.suryaa.slotwise.dto.ServiceResponse;
import com.suryaa.slotwise.entity.ClinicService;
import com.suryaa.slotwise.exception.ResourceNotFoundException;
import com.suryaa.slotwise.repository.ClinicServiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClinicManagementService {

    private final ClinicServiceRepository serviceRepository;

    public ClinicManagementService(ClinicServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @Transactional
    public ServiceResponse createService(CreateServiceRequest request) {

        ClinicService service = new ClinicService();

        service.setName(request.name().trim());
        service.setDescription(request.description());
        service.setDurationMinutes(request.durationMinutes());
        service.setPrice(request.price());
        service.setActive(true);

        ClinicService saved = serviceRepository.save(service);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> getActiveServices() {
        return serviceRepository.findByActiveTrue()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ServiceResponse deactivateService(Long serviceId) {

        ClinicService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Clinic service not found: " + serviceId
                ));

        service.setActive(false);

        return toResponse(serviceRepository.save(service));
    }

    private ServiceResponse toResponse(ClinicService service) {
        return new ServiceResponse(
                service.getId(),
                service.getName(),
                service.getDescription(),
                service.getDurationMinutes(),
                service.getPrice(),
                service.isActive()
        );
    }
}