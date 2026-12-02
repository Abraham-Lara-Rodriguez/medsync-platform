package com.medsync.notificationservice.send;

import com.medsync.notificationservice.event.AppointmentEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class NotificationSend {

    private static final String SUBJECT = "Your MedSync appointment is scheduled";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-z]+)}}");

    private final JavaMailSender mailSender;
    private final String appointmentTemplate;
    private final String detailRowTemplate;

    @Value("${medsync.mail.from:no-reply@medsync.test}")
    private String fromAddress;

    public NotificationSend(JavaMailSender mailSender) throws IOException {
        this.mailSender = mailSender;
        // Load the templates once from the application classpath.
        this.appointmentTemplate = new ClassPathResource("templates/email/appointment-scheduled.html")
                .getContentAsString(StandardCharsets.UTF_8);
        this.detailRowTemplate = new ClassPathResource("templates/email/appointment-detail-row.html")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    public void sendAppointmentScheduled(AppointmentEvent event) {
        // Older events may not include a recipient address.
        String recipientEmail = event.recipientEmail();
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.info("Skipping appointment email without a recipient for event {}", event.eventId());
            return;
        }

        String date = LocalDate.parse(event.appointmentDate()).format(DATE_FORMAT);
        String time = LocalTime.parse(event.startTime()).format(TIME_FORMAT);
        String greeting = event.patientFirstName() == null || event.patientFirstName().isBlank()
                ? "Hello!" : "Hello, " + event.patientFirstName().strip() + "!";
        String specialty = specialtyLabel(event.doctorSpecialty());

        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(recipientEmail.strip());
            helper.setSubject(SUBJECT);
            // Provide a readable fallback for clients that display plain text.
            helper.setText(
                    buildPlainText(greeting, date, time, event.doctorName(), specialty),
                    buildHtml(greeting, date, time, event.doctorName(), specialty));
        } catch (MessagingException e) {
            throw new MailPreparationException("Could not prepare the appointment email", e);
        }

        // Let SMTP errors reach the caller so it can decide whether to retry.
        mailSender.send(message);
    }

    private String buildPlainText(String greeting, String date, String time, String doctor, String specialty) {
        StringBuilder message = new StringBuilder(greeting)
                .append("\n\nYour appointment is scheduled. Here are the details:\n\n")
                .append("Date: ").append(date).append('\n')
                .append("Time: ").append(time).append('\n');

        // Add the professional details when they are available in the event.
        if (doctor != null && !doctor.isBlank()) {
            message.append("Doctor: ").append(doctor).append('\n');
        }
        if (specialty != null) {
            message.append("Specialty: ").append(specialty).append('\n');
        }

        return message.append("\nWe look forward to seeing you!\nThe MedSync team").toString();
    }

    private String buildHtml(String greeting, String date, String time, String doctor, String specialty) {
        String details = detailRow("Date", date)
                + detailRow("Time", time)
                + detailRow("Doctor", doctor)
                + detailRow("Specialty", specialty);
        return render(appointmentTemplate, Map.of(
                "greeting", HtmlUtils.htmlEscape(greeting),
                "details", details));
    }

    private String detailRow(String label, String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return render(detailRowTemplate, Map.of(
                "label", HtmlUtils.htmlEscape(label),
                "value", HtmlUtils.htmlEscape(value)));
    }

    private String render(String template, Map<String, String> values) {
        return PLACEHOLDER.matcher(template).replaceAll(match ->
                Matcher.quoteReplacement(Objects.requireNonNull(
                        values.get(match.group(1)), "Unknown email placeholder: " + match.group(1))));
    }

    private String specialtyLabel(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return switch (code) {
            case "GENERAL_MEDICINE", "GENERAL_PRACTICE" -> "General medicine";
            case "CARDIOLOGY" -> "Cardiology";
            case "DERMATOLOGY" -> "Dermatology";
            case "ENDOCRINOLOGY" -> "Endocrinology";
            case "GASTROENTEROLOGY" -> "Gastroenterology";
            case "HEMATOLOGY" -> "Hematology";
            case "INFECTIOUS_DISEASES" -> "Infectious diseases";
            case "NEPHROLOGY" -> "Nephrology";
            case "NEUROLOGY" -> "Neurology";
            case "OBSTETRICS_GYNECOLOGY" -> "Obstetrics and gynecology";
            case "ONCOLOGY" -> "Oncology";
            case "OPHTHALMOLOGY" -> "Ophthalmology";
            case "ORTHOPEDICS" -> "Orthopedics";
            case "PEDIATRICS" -> "Pediatrics";
            case "PSYCHIATRY" -> "Psychiatry";
            case "PULMONOLOGY" -> "Pulmonology";
            case "RADIOLOGY" -> "Radiology";
            case "RHEUMATOLOGY" -> "Rheumatology";
            case "SURGERY" -> "Surgery";
            case "UROLOGY" -> "Urology";
            default -> null;
        };
    }
}
