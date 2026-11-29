package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.InvoiceResponse;
import com.healthconnect.payment.dto.InvoiceItemResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

@Component
public class InvoicePdfGenerator {

    public byte[] generate(InvoiceResponse invoice) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 16);
                stream.newLineAtOffset(50, 790);
                stream.showText("MEDORA - PAYMENT INVOICE");
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                stream.newLineAtOffset(0, -26);
                stream.showText("Invoice: " + ascii(invoice.invoiceNumber()));
                stream.newLineAtOffset(0, -16);
                stream.showText("Date: " + invoice.invoiceDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
                stream.newLineAtOffset(0, -16);
                stream.showText("Patient account: " + ascii(invoice.patientId()));
                stream.newLineAtOffset(0, -28);
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 10);
                stream.showText("Description                         Type             Qty       Unit price       Total");
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
                for (InvoiceItemResponse item : invoice.items()) {
                    stream.newLineAtOffset(0, -20);
                    stream.showText(limit(ascii(item.description()), 34)
                            + "  " + item.itemType()
                            + "  " + item.quantity()
                            + "  " + invoice.currency() + " " + item.unitPrice()
                            + "  " + invoice.currency() + " " + item.totalPrice());
                }
                stream.newLineAtOffset(0, -26);
                stream.showText("Subtotal: " + invoice.currency() + " " + invoice.subtotal());
                stream.newLineAtOffset(0, -16);
                stream.showText("Tax: " + invoice.currency() + " " + invoice.tax());
                stream.newLineAtOffset(0, -16);
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 11);
                stream.showText("Total paid: " + invoice.currency() + " " + invoice.totalAmount());
                stream.endText();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate the invoice PDF.", exception);
        }
    }

    private static String ascii(String value) {
        if (value == null) {
            return "";
        }
        return new String(value.getBytes(StandardCharsets.US_ASCII), StandardCharsets.US_ASCII)
                .replaceAll("[^\\x20-\\x7E]", "?");
    }

    private static String limit(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 3) + "...";
    }
}
