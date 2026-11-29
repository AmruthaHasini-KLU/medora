package com.healthconnect.laboratory.service;

import com.healthconnect.laboratory.entity.LabBooking;
import com.healthconnect.laboratory.repository.LabBookingRepository;
import com.healthconnect.laboratory.repository.LabReportRepository;
import com.healthconnect.laboratory.repository.LabTestRepository;
import com.healthconnect.laboratory.repository.LaboratoryRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LaboratoryServiceTest {

    @Mock private LaboratoryRepository laboratoryRepository;
    @Mock private LabTestRepository labTestRepository;
    @Mock private LabBookingRepository labBookingRepository;
    @Mock private LabReportRepository labReportRepository;
    @Mock private AppointmentClient appointmentClient;
    @InjectMocks private LaboratoryService laboratoryService;

    @Test
    void sampleStatusCanOnlyAdvanceThroughValidTransitions() {
        LabBooking booking = new LabBooking();
        booking.setBookingId(7L);
        booking.setStatus("BOOKED");
        when(labBookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        when(labBookingRepository.save(any(LabBooking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("SAMPLE_COLLECTED", laboratoryService.updateBookingStatus(7L, "SAMPLE_COLLECTED").getStatus());
        clearInvocations(labBookingRepository);
        assertThrows(ResponseStatusException.class,
                () -> laboratoryService.updateBookingStatus(7L, "BOOKED"));
        verify(labBookingRepository, never()).save(any(LabBooking.class));
    }
}
