package com.healthconnect.laboratory.service;

import com.healthconnect.laboratory.dto.*;
import com.healthconnect.laboratory.entity.*;
import com.healthconnect.laboratory.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LaboratoryService {

    private final LaboratoryRepository laboratoryRepository;
    private final LabTestRepository labTestRepository;
    private final LabBookingRepository labBookingRepository;
    private final LabReportRepository labReportRepository;
    private final AppointmentClient appointmentClient;

    public LaboratoryService(
            LaboratoryRepository laboratoryRepository,
            LabTestRepository labTestRepository,
            LabBookingRepository labBookingRepository,
            LabReportRepository labReportRepository,
            AppointmentClient appointmentClient) {
        this.laboratoryRepository = laboratoryRepository;
        this.labTestRepository = labTestRepository;
        this.labBookingRepository = labBookingRepository;
        this.labReportRepository = labReportRepository;
        this.appointmentClient = appointmentClient;
    }

    public List<Laboratory> getLaboratories() {
        return laboratoryRepository.findAll();
    }

    @Transactional
    public Laboratory createLaboratory(LaboratoryRequest request) {
        Laboratory lab = new Laboratory();
        updateLaboratory(lab, request);
        lab.setCreatedAt(LocalDateTime.now());
        return laboratoryRepository.save(lab);
    }

    @Transactional
    public Laboratory updateLaboratory(Long labId, LaboratoryRequest request) {
        Laboratory lab = requireLaboratory(labId);
        updateLaboratory(lab, request);
        return laboratoryRepository.save(lab);
    }

    private void updateLaboratory(Laboratory lab, LaboratoryRequest request) {
        lab.setLabName(request.labName());
        lab.setAddress(request.address());
        lab.setPhone(request.phone());
        lab.setEmail(request.email());
        lab.setActive(request.active());
        lab.setUpdatedAt(LocalDateTime.now());
    }

    public List<LabTest> getTests() {
        return labTestRepository.findByAvailableTrue().stream()
                .filter(test -> test.getLaboratory().isActive())
                .toList();
    }

    public List<LabTest> getAllTestsForManagement() {
        return labTestRepository.findAll();
    }

    @Transactional
    public LabTest createTest(LabTestRequest request, String actor) {
        Laboratory lab = requireLaboratory(request.labId());
        if (!lab.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot add a test to an inactive laboratory.");
        }
        if (labTestRepository.existsByLaboratory_LabIdAndTestCode(request.labId(), request.testCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A test with this code already exists at the laboratory.");
        }
        LabTest test = new LabTest();
        updateTest(test, request, lab, actor);
        return labTestRepository.save(test);
    }

    @Transactional
    public LabTest updateTest(Long testId, LabTestRequest request, String actor) {
        LabTest test = requireTest(testId);
        Laboratory lab = requireLaboratory(request.labId());
        if (labTestRepository.existsByLaboratory_LabIdAndTestCodeAndTestIdNot(
                request.labId(), request.testCode(), testId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A test with this code already exists at the laboratory.");
        }
        updateTest(test, request, lab, actor);
        return labTestRepository.save(test);
    }

    private void updateTest(LabTest test, LabTestRequest request, Laboratory lab, String actor) {
        test.setLaboratory(lab);
        test.setTestCode(request.testCode());
        test.setTestName(request.testName());
        test.setDescription(request.description());
        test.setPrice(request.price());
        test.setSampleType(request.sampleType());
        test.setHomeCollectionAvailable(request.homeCollectionAvailable());
        test.setTurnaroundHours(request.turnaroundHours());
        test.setAvailable(request.available());
        test.setUpdatedAt(LocalDateTime.now());
        test.setUpdatedBy(actor);
    }

    public LabTest getTest(Long testId) {
        LabTest test = requireTest(testId);
        if (!test.isAvailable() || !test.getLaboratory().isActive()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Available lab test not found.");
        }
        return test;
    }

    @Transactional
    public LabBooking createBooking(LabBookingRequest request, String patientUsername, String authorization) {
        LabTest test = getTest(request.testId());
        if (request.homeCollection()) {
            if (!test.isHomeCollectionAvailable()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Home collection is not available for this test.");
            }
            if (request.collectionAddress() == null || request.collectionAddress().isBlank()
                    || request.preferredCollectionAt() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Home collection requires an address and preferred collection time.");
            }
            if (request.preferredCollectionAt().isBefore(LocalDateTime.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Preferred collection time must be in the future.");
            }
        }
        if (request.appointmentId() != null) {
            AppointmentDetails appointment = appointmentClient.getAppointment(request.appointmentId(), authorization);
            if (!patientUsername.equals(appointment.patientId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "The appointment does not belong to the authenticated patient.");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        LabBooking booking = new LabBooking();
        booking.setLabTest(test);
        booking.setPatientUsername(patientUsername);
        booking.setAppointmentId(request.appointmentId());
        booking.setPriceAtBooking(test.getPrice());
        booking.setHomeCollection(request.homeCollection());
        booking.setCollectionAddress(request.homeCollection() ? request.collectionAddress() : null);
        booking.setPreferredCollectionAt(request.homeCollection() ? request.preferredCollectionAt() : null);
        booking.setTrackingCode("LAB-" + UUID.randomUUID().toString().toUpperCase());
        booking.setStatus("BOOKED");
        booking.setBookedAt(now);
        booking.setUpdatedAt(now);
        return labBookingRepository.save(booking);
    }

    public List<LabBooking> getPatientBookings(String patientUsername) {
        return labBookingRepository.findByPatientUsernameOrderByBookedAtDesc(patientUsername);
    }

    public List<LabBooking> getAllBookings() {
        return labBookingRepository.findAllByOrderByBookedAtDesc();
    }

    public LabBooking getBooking(Long bookingId) {
        return labBookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lab booking not found."));
    }

    @Transactional
    public LabBooking updateBookingStatus(Long bookingId, String requestedStatus) {
        LabBooking booking = getBooking(bookingId);
        String current = booking.getStatus();
        boolean validTransition = ("BOOKED".equals(current)
                    && ("SAMPLE_COLLECTED".equals(requestedStatus) || "CANCELLED".equals(requestedStatus)))
                || ("SAMPLE_COLLECTED".equals(current)
                    && ("IN_PROCESS".equals(requestedStatus) || "CANCELLED".equals(requestedStatus)));
        if (!validTransition) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Invalid booking status transition from " + current + " to " + requestedStatus + ".");
        }
        booking.setStatus(requestedStatus);
        booking.setUpdatedAt(LocalDateTime.now());
        return labBookingRepository.save(booking);
    }

    public BookingVerification getBookingVerification(Long bookingId) {
        LabBooking booking = getBooking(bookingId);
        return new BookingVerification(booking.getBookingId(), booking.getLabTest().getTestId(),
                booking.getLabTest().getTestName(), booking.getPriceAtBooking(),
                booking.getPatientUsername(), booking.getStatus(), "BOOKED".equals(booking.getStatus()));
    }

    @Transactional
    public ReportSummary uploadReport(
            Long bookingId, MultipartFile file, String summary, String actor) {
        LabBooking booking = getBooking(bookingId);
        if (!"IN_PROCESS".equals(booking.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A report can only be uploaded for a booking that is in process.");
        }
        if (labReportRepository.findByBooking_BookingId(bookingId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A report already exists for this booking.");
        }
        if (file.isEmpty() || file.getSize() > 10 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Report file must be non-empty and no larger than 10 MB.");
        }
        String contentType = file.getContentType();
        if (contentType == null
                || !List.of("application/pdf", "image/jpeg", "image/png").contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Report file must be a PDF, JPEG, or PNG.");
        }
        if (summary != null && summary.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Report summary cannot exceed 2000 characters.");
        }
        try {
            LabReport report = new LabReport();
            report.setBooking(booking);
            report.setFileName(file.getOriginalFilename() == null ? "report" : file.getOriginalFilename());
            report.setContentType(contentType);
            report.setResultSummary(summary);
            report.setContent(file.getBytes());
            report.setUploadedAt(LocalDateTime.now());
            report.setUploadedBy(actor);
            LabReport saved = labReportRepository.save(report);
            booking.setStatus("COMPLETED");
            booking.setUpdatedAt(LocalDateTime.now());
            labBookingRepository.save(booking);
            return toSummary(saved);
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded report.", exception);
        }
    }

    public LabReport getReport(Long reportId) {
        return labReportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lab report not found."));
    }

    public List<ReportSummary> getPatientReports(String patientUsername) {
        return labReportRepository.findByBooking_PatientUsernameOrderByUploadedAtDesc(patientUsername)
                .stream().map(this::toSummary).toList();
    }

    public List<ReportSummary> getDoctorReports(
            String patientUsername, String doctorUsername, String authorization) {
        return labReportRepository.findByBooking_PatientUsernameOrderByUploadedAtDesc(patientUsername)
                .stream()
                .filter(report -> isDoctorAuthorized(report.getBooking(), doctorUsername, authorization))
                .map(this::toSummary)
                .toList();
    }

    public boolean isDoctorAuthorized(LabBooking booking, String doctorUsername, String authorization) {
        if (booking.getAppointmentId() == null) {
            return false;
        }
        AppointmentDetails appointment = appointmentClient.getAppointment(booking.getAppointmentId(), authorization);
        return booking.getPatientUsername().equals(appointment.patientId())
                && doctorUsername.equals(appointment.practitionerId());
    }

    public ReportSummary toSummary(LabReport report) {
        return new ReportSummary(report.getReportId(), report.getBooking().getBookingId(),
                report.getBooking().getLabTest().getTestId(), report.getBooking().getLabTest().getTestName(),
                report.getFileName(), report.getContentType(), report.getResultSummary(), report.getUploadedAt());
    }

    private Laboratory requireLaboratory(Long labId) {
        return laboratoryRepository.findById(labId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Laboratory not found."));
    }

    private LabTest requireTest(Long testId) {
        return labTestRepository.findById(testId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lab test not found."));
    }
}
