package com.healthconnect.laboratory.controller;

import com.healthconnect.laboratory.dto.*;
import com.healthconnect.laboratory.entity.*;
import com.healthconnect.laboratory.service.LaboratoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/laboratory")
public class LaboratoryController {

    private final LaboratoryService laboratoryService;

    public LaboratoryController(LaboratoryService laboratoryService) {
        this.laboratoryService = laboratoryService;
    }

    @GetMapping("/labs")
    public List<LaboratoryResponse> getLabs() {
        return laboratoryService.getLaboratories().stream().map(LaboratoryController::toResponse).toList();
    }

    @PostMapping("/labs")
    public LaboratoryResponse createLab(@Valid @RequestBody LaboratoryRequest request) {
        return toResponse(laboratoryService.createLaboratory(request));
    }

    @PutMapping("/labs/{labId}")
    public LaboratoryResponse updateLab(
            @PathVariable Long labId, @Valid @RequestBody LaboratoryRequest request) {
        return toResponse(laboratoryService.updateLaboratory(labId, request));
    }

    @GetMapping("/tests")
    public List<LabTestResponse> getTests() {
        return laboratoryService.getTests().stream().map(LaboratoryController::toResponse).toList();
    }

    @GetMapping("/tests/manage")
    public List<LabTestResponse> getAllTestsForManagement() {
        return laboratoryService.getAllTestsForManagement().stream()
                .map(LaboratoryController::toResponse).toList();
    }

    @GetMapping("/tests/{testId}/price")
    public TestPrice getTestPrice(@PathVariable Long testId) {
        var test = laboratoryService.getTest(testId);
        return new TestPrice(test.getTestId(), test.getTestName(), test.getPrice());
    }

    @PostMapping("/tests")
    public LabTestResponse createTest(
            @Valid @RequestBody LabTestRequest request, Authentication authentication) {
        return toResponse(laboratoryService.createTest(request, authentication.getName()));
    }

    @PutMapping("/tests/{testId}")
    public LabTestResponse updateTest(
            @PathVariable Long testId,
            @Valid @RequestBody LabTestRequest request,
            Authentication authentication) {
        return toResponse(laboratoryService.updateTest(testId, request, authentication.getName()));
    }

    @PostMapping("/bookings")
    public LabBookingResponse createBooking(
            @Valid @RequestBody LabBookingRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        return toResponse(laboratoryService.createBooking(
                request, authentication.getName(), servletRequest.getHeader(HttpHeaders.AUTHORIZATION)));
    }

    @GetMapping("/bookings/me")
    public List<LabBookingResponse> getMyBookings(Authentication authentication) {
        return laboratoryService.getPatientBookings(authentication.getName()).stream()
                .map(LaboratoryController::toResponse).toList();
    }

    @GetMapping("/bookings")
    public List<LabBookingResponse> getAllBookings() {
        return laboratoryService.getAllBookings().stream()
                .map(LaboratoryController::toResponse).toList();
    }

    @GetMapping("/bookings/{bookingId}")
    public LabBookingResponse getBooking(
            @PathVariable Long bookingId,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        LabBooking booking = laboratoryService.getBooking(bookingId);
        requireBookingAccess(booking, authentication, servletRequest.getHeader(HttpHeaders.AUTHORIZATION));
        return toResponse(booking);
    }

    @GetMapping("/bookings/{bookingId}/verification")
    public BookingVerification verifyBooking(
            @PathVariable Long bookingId, Authentication authentication) {
        LabBooking booking = laboratoryService.getBooking(bookingId);
        if (!hasRole(authentication, "LAB_STAFF", "ADMIN")
                && !(hasRole(authentication, "PATIENT")
                    && booking.getPatientUsername().equals(authentication.getName()))) {
            throw forbidden();
        }
        return laboratoryService.getBookingVerification(bookingId);
    }

    @PutMapping("/bookings/{bookingId}/status")
    public LabBookingResponse updateBookingStatus(
            @PathVariable Long bookingId, @Valid @RequestBody BookingStatusRequest request) {
        return toResponse(laboratoryService.updateBookingStatus(bookingId, request.status()));
    }

    @PostMapping(value = "/bookings/{bookingId}/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReportSummary uploadReport(
            @PathVariable Long bookingId,
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "summary", required = false) String summary,
            Authentication authentication) {
        return laboratoryService.uploadReport(bookingId, file, summary, authentication.getName());
    }

    @GetMapping("/reports/{reportId}")
    public ResponseEntity<ByteArrayResource> getReport(
            @PathVariable Long reportId,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        LabReport report = laboratoryService.getReport(reportId);
        requireReportAccess(report, authentication, servletRequest.getHeader(HttpHeaders.AUTHORIZATION));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(report.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(report.getFileName()).build().toString())
                .body(new ByteArrayResource(report.getContent()));
    }

    @GetMapping("/patients/me/reports")
    public List<ReportSummary> getMyReports(Authentication authentication) {
        return laboratoryService.getPatientReports(authentication.getName());
    }

    @GetMapping("/patients/{patientUsername}/reports")
    public List<ReportSummary> getPatientReports(
            @PathVariable String patientUsername,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        return laboratoryService.getDoctorReports(patientUsername, authentication.getName(),
                servletRequest.getHeader(HttpHeaders.AUTHORIZATION));
    }

    private void requireBookingAccess(
            LabBooking booking, Authentication authentication, String authorization) {
        if (hasRole(authentication, "LAB_STAFF", "ADMIN")) {
            return;
        }
        if (hasRole(authentication, "PATIENT")
                && booking.getPatientUsername().equals(authentication.getName())) {
            return;
        }
        if (hasRole(authentication, "DOCTOR")
                && laboratoryService.isDoctorAuthorized(booking, authentication.getName(), authorization)) {
            return;
        }
        throw forbidden();
    }

    private void requireReportAccess(
            LabReport report, Authentication authentication, String authorization) {
        if (hasRole(authentication, "LAB_STAFF", "ADMIN")) {
            return;
        }
        if (hasRole(authentication, "PATIENT")
                && report.getBooking().getPatientUsername().equals(authentication.getName())) {
            return;
        }
        if (hasRole(authentication, "DOCTOR")
                && laboratoryService.isDoctorAuthorized(
                        report.getBooking(), authentication.getName(), authorization)) {
            return;
        }
        throw forbidden();
    }

    private static boolean hasRole(Authentication authentication, String... roles) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> List.of(roles).contains(
                        authority.getAuthority().replaceFirst("^ROLE_", "")));
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to access this resource.");
    }

    private static LaboratoryResponse toResponse(Laboratory lab) {
        return new LaboratoryResponse(lab.getLabId(), lab.getLabName(), lab.getAddress(),
                lab.getPhone(), lab.getEmail(), lab.isActive(), lab.getCreatedAt(), lab.getUpdatedAt());
    }

    private static LabTestResponse toResponse(LabTest test) {
        return new LabTestResponse(test.getTestId(), test.getLaboratory().getLabId(),
                test.getLaboratory().getLabName(), test.getTestCode(), test.getTestName(),
                test.getDescription(), test.getPrice(), test.getSampleType(),
                test.isHomeCollectionAvailable(), test.getTurnaroundHours(),
                test.isAvailable(), test.getUpdatedAt());
    }

    private static LabBookingResponse toResponse(LabBooking booking) {
        return new LabBookingResponse(booking.getBookingId(), booking.getLabTest().getTestId(),
                booking.getLabTest().getTestName(), booking.getLabTest().getSampleType(),
                booking.getPatientUsername(), booking.getAppointmentId(), booking.getPriceAtBooking(),
                booking.isHomeCollection(), booking.getCollectionAddress(),
                booking.getPreferredCollectionAt(), booking.getTrackingCode(), booking.getStatus(),
                booking.getBookedAt(), booking.getUpdatedAt());
    }
}
