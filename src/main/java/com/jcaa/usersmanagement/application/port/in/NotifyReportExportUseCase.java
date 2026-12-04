package com.jcaa.usersmanagement.application.port.in;

import com.jcaa.usersmanagement.domain.model.ExportedReport;
import com.jcaa.usersmanagement.domain.model.NotificationResult;

/** Envia por correo el aviso de que se exporto el resultado de una consulta. */
public interface NotifyReportExportUseCase {

  /** Nunca lanza excepcion: si el correo falla lo indica en el {@link NotificationResult}. */
  NotificationResult execute(ExportedReport exportedReport);
}
