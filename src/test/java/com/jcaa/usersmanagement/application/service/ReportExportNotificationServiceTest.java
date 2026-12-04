package com.jcaa.usersmanagement.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.jcaa.usersmanagement.application.port.out.EmailSenderPort;
import com.jcaa.usersmanagement.domain.enums.CeaQuery;
import com.jcaa.usersmanagement.domain.enums.ExportFormat;
import com.jcaa.usersmanagement.domain.exception.EmailSenderException;
import com.jcaa.usersmanagement.domain.model.EmailDestinationModel;
import com.jcaa.usersmanagement.domain.model.ExportedReport;
import com.jcaa.usersmanagement.domain.model.NotificationResult;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@DisplayName("ReportExportNotificationService")
@ExtendWith(MockitoExtension.class)
class ReportExportNotificationServiceTest {

  private static final ExportedReport EXPORTED =
      new ExportedReport(
          CeaQuery.CLIENT_PROFITABILITY,
          ExportFormat.EXCEL,
          "C:/proyecto/exports/consulta3_20261203_180509.xlsx",
          1,
          LocalDateTime.of(2026, 12, 3, 18, 5, 9));

  @Mock private EmailSenderPort emailSenderPort;

  private ReportExportNotificationService service() {
    return new ReportExportNotificationService(
        emailSenderPort, "admin@castings.local", "Administrador");
  }

  @Test
  @DisplayName("envia el correo con consulta, fecha, formato y cantidad de registros")
  void shouldSendNotificationWithExportData() {
    final NotificationResult result = service().execute(EXPORTED);

    final ArgumentCaptor<EmailDestinationModel> captor =
        ArgumentCaptor.forClass(EmailDestinationModel.class);
    verify(emailSenderPort).send(captor.capture());
    final EmailDestinationModel email = captor.getValue();

    assertTrue(result.isSent());
    assertEquals("enviada a admin@castings.local", result.getDetail());
    assertEquals("admin@castings.local", email.getDestinationEmail());
    assertEquals("Reporte exportado: Consulta 3 (Excel)", email.getSubject());
    assertTrue(email.getBody().contains(CeaQuery.CLIENT_PROFITABILITY.getTitle()));
    assertTrue(email.getBody().contains("03/12/2026 18:05:09"));
    assertTrue(email.getBody().contains("Excel"));
    assertTrue(email.getBody().contains("<strong>Cantidad de registros:</strong> 1"));
    assertTrue(email.getBody().contains("consulta3_20261203_180509.xlsx"));
    assertFalse(email.getBody().contains("C:/proyecto"));
    assertFalse(email.getBody().contains("{{"));
  }

  @Test
  @DisplayName("si el SMTP falla retorna el fallo sin lanzar la excepcion")
  void shouldReturnFailureWhenSmtpFails() {
    doThrow(EmailSenderException.becauseSmtpFailed("admin@castings.local", "Connection refused"))
        .when(emailSenderPort)
        .send(any());

    final NotificationResult result = service().execute(EXPORTED);

    assertFalse(result.isSent());
    assertTrue(result.getDetail().contains("Connection refused"));
  }

  @Test
  @DisplayName("si el destinatario no esta configurado retorna el fallo y no intenta enviar")
  void shouldReturnFailureWhenRecipientIsBlank() {
    final ReportExportNotificationService service =
        new ReportExportNotificationService(emailSenderPort, " ", "Administrador");

    final NotificationResult result = service.execute(EXPORTED);

    assertFalse(result.isSent());
    verify(emailSenderPort, never()).send(any());
  }
}
