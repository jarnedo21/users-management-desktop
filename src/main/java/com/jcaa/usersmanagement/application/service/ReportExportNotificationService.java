package com.jcaa.usersmanagement.application.service;

import com.jcaa.usersmanagement.application.port.in.NotifyReportExportUseCase;
import com.jcaa.usersmanagement.application.port.out.EmailSenderPort;
import com.jcaa.usersmanagement.domain.exception.EmailSenderException;
import com.jcaa.usersmanagement.domain.model.EmailDestinationModel;
import com.jcaa.usersmanagement.domain.model.ExportedReport;
import com.jcaa.usersmanagement.domain.model.NotificationResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import lombok.extern.java.Log;

/**
 * Arma y envia el correo de una exportacion con el nombre de la consulta, la fecha, el formato y
 * la cantidad de registros. Reutiliza {@link EmailSenderPort}; el correo no incluye contrasenas.
 */
@Log
public final class ReportExportNotificationService implements NotifyReportExportUseCase {

  private static final String TEMPLATE_PATH = "/templates/report-exported.html";
  private static final String SUBJECT_FORMAT = "Reporte exportado: Consulta %d (%s)";
  private static final DateTimeFormatter DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

  private final EmailSenderPort emailSenderPort;
  private final String recipientEmail;
  private final String recipientName;

  public ReportExportNotificationService(
      final EmailSenderPort emailSenderPort,
      final String recipientEmail,
      final String recipientName) {
    this.emailSenderPort = Objects.requireNonNull(emailSenderPort);
    this.recipientEmail = Objects.requireNonNull(recipientEmail);
    this.recipientName = Objects.requireNonNull(recipientName);
  }

  @Override
  public NotificationResult execute(final ExportedReport exportedReport) {
    try {
      final String subject =
          String.format(
              SUBJECT_FORMAT,
              exportedReport.getQuery().getNumber(),
              exportedReport.getFormat().getDisplayName());
      emailSenderPort.send(
          new EmailDestinationModel(
              recipientEmail, recipientName, subject, buildBody(exportedReport)));
      return NotificationResult.sentTo(recipientEmail);
    } catch (final EmailSenderException | IllegalArgumentException | NullPointerException exception) {
      // El archivo ya quedo guardado: el fallo del correo se informa sin deshacer la exportacion.
      log.log(
          Level.WARNING,
          "[ReportExportNotificationService] No se pudo enviar el aviso: {0}",
          exception.getMessage());
      return NotificationResult.failed(exception.getMessage());
    }
  }

  private String buildBody(final ExportedReport exportedReport) {
    final Map<String, String> values = new LinkedHashMap<>();
    values.put("query",
        "Consulta " + exportedReport.getQuery().getNumber() + ": "
            + exportedReport.getQuery().getTitle());
    values.put("date", exportedReport.getExportedAt().format(DATE_FORMAT));
    values.put("format", exportedReport.getFormat().getDisplayName());
    values.put("records", String.valueOf(exportedReport.getRecordCount()));
    // Solo el nombre del archivo: la ruta completa del equipo no se envia por correo.
    values.put("file", Path.of(exportedReport.getFileLocation()).getFileName().toString());

    String body = loadTemplate();
    for (final Map.Entry<String, String> entry : values.entrySet()) {
      body = body.replace("{{" + entry.getKey() + "}}", entry.getValue());
    }
    return body;
  }

  private String loadTemplate() {
    try (InputStream inputStream = openResourceStream(TEMPLATE_PATH)) {
      if (inputStream == null) {
        throw EmailSenderException.becauseSendFailed(
            new IllegalStateException("Template not found: " + TEMPLATE_PATH));
      }
      return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (final IOException exception) {
      throw EmailSenderException.becauseSendFailed(exception);
    }
  }

  InputStream openResourceStream(final String path) {
    return getClass().getResourceAsStream(path);
  }
}
