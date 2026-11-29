package com.healthconnect.laboratory.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "lab_bookings")
public class LabBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long bookingId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private LabTest labTest;

    @Column(nullable = false)
    private String patientUsername;

    private Long appointmentId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal priceAtBooking;

    @Column(nullable = false)
    private boolean homeCollection;

    @Column(length = 1000)
    private String collectionAddress;

    private LocalDateTime preferredCollectionAt;

    @Column(nullable = false, unique = true)
    private String trackingCode;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private LocalDateTime bookedAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public LabTest getLabTest() { return labTest; }
    public void setLabTest(LabTest labTest) { this.labTest = labTest; }
    public String getPatientUsername() { return patientUsername; }
    public void setPatientUsername(String patientUsername) { this.patientUsername = patientUsername; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public BigDecimal getPriceAtBooking() { return priceAtBooking; }
    public void setPriceAtBooking(BigDecimal priceAtBooking) { this.priceAtBooking = priceAtBooking; }
    public boolean isHomeCollection() { return homeCollection; }
    public void setHomeCollection(boolean homeCollection) { this.homeCollection = homeCollection; }
    public String getCollectionAddress() { return collectionAddress; }
    public void setCollectionAddress(String collectionAddress) { this.collectionAddress = collectionAddress; }
    public LocalDateTime getPreferredCollectionAt() { return preferredCollectionAt; }
    public void setPreferredCollectionAt(LocalDateTime preferredCollectionAt) { this.preferredCollectionAt = preferredCollectionAt; }
    public String getTrackingCode() { return trackingCode; }
    public void setTrackingCode(String trackingCode) { this.trackingCode = trackingCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getBookedAt() { return bookedAt; }
    public void setBookedAt(LocalDateTime bookedAt) { this.bookedAt = bookedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
