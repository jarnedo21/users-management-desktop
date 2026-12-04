package com.jcaa.usersmanagement.domain.model;

import lombok.Value;

/**
 * Estado de la notificacion por correo de una exportacion. Se informa aparte del resultado de la
 * exportacion: si el correo falla, el archivo exportado se conserva.
 */
@Value
public class NotificationResult {

  boolean sent;
  String detail;

  public static NotificationResult sentTo(final String recipientEmail) {
    return new NotificationResult(true, "enviada a " + recipientEmail);
  }

  public static NotificationResult failed(final String reason) {
    return new NotificationResult(false, reason);
  }
}
