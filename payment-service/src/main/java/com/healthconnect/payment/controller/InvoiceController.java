package com.healthconnect.payment.controller;

import com.healthconnect.payment.dto.InvoiceResponse;
import com.healthconnect.payment.service.BillingService;
import com.healthconnect.payment.service.InvoiceDownload;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final BillingService billingService;

    public InvoiceController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/{invoiceId}")
    public InvoiceResponse getInvoice(
            @PathVariable Long invoiceId, Authentication authentication) {
        return billingService.getOwnedInvoiceResponse(invoiceId,
                authentication.getName(), isAdmin(authentication));
    }

    @GetMapping("/me")
    public List<InvoiceResponse> getMyInvoices(Authentication authentication) {
        return billingService.getPatientInvoices(authentication.getName());
    }

    @GetMapping("/{invoiceId}/download")
    public ResponseEntity<ByteArrayResource> downloadInvoice(
            @PathVariable Long invoiceId, Authentication authentication) {
        InvoiceDownload download = billingService.downloadInvoice(
                invoiceId, authentication.getName(), isAdmin(authentication));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.fileName()).build().toString())
                .body(new ByteArrayResource(download.content()));
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
