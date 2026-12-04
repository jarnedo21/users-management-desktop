package com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli;

import com.jcaa.usersmanagement.infrastructure.adapter.persistence.exception.PersistenceException;
import com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli.io.ConsoleIO;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;

/**
 * Arma las dependencias al iniciar la aplicacion. Si la base de datos remota no responde, muestra
 * un mensaje claro (sin la traza tecnica) y permite reintentar en lugar de cerrar con un error.
 *
 * @param <T> lo que se construye al iniciar (en la aplicacion, el {@code DependencyContainer})
 */
@RequiredArgsConstructor
public final class StartupConnector<T> {

  private static final String YES = "s";

  private final Supplier<T> startup;
  private final ConsoleIO console;

  /** Retorna lo construido, o vacio si el usuario decide no reintentar o la configuracion es invalida. */
  public Optional<T> connect() {
    while (true) {
      try {
        return Optional.of(startup.get());
      } catch (final PersistenceException exception) {
        console.println();
        console.println("  No se pudo conectar a la base de datos.");
        console.println("  Detalle: " + rootCauseMessage(exception));
        console.println("  Revise la conexion a internet y los datos db.* de");
        console.println("  application-local.properties o de las variables de entorno.");
        if (!wantsToRetry()) {
          return Optional.empty();
        }
      } catch (final RuntimeException exception) {
        // Errores de configuracion (propiedad faltante, motor o puerto invalido): reintentar no
        // sirve hasta que se corrija el archivo.
        console.println();
        console.println("  La configuracion de la aplicacion no es valida: " + exception.getMessage());
        return Optional.empty();
      }
    }
  }

  private boolean wantsToRetry() {
    try {
      final String answer = console.readOptional("  Desea reintentar? (s/n): ");
      return YES.equals(answer.toLowerCase(Locale.ROOT));
    } catch (final NoSuchElementException noMoreInput) {
      return false;
    }
  }

  private static String rootCauseMessage(final Throwable exception) {
    Throwable cause = exception;
    while (cause.getCause() != null) {
      cause = cause.getCause();
    }
    if (cause instanceof UnknownHostException) {
      return "no se encontro el servidor '" + cause.getMessage() + "' (revise db.host o internet)";
    }
    return cause.getMessage() == null ? exception.getMessage() : cause.getMessage();
  }
}
