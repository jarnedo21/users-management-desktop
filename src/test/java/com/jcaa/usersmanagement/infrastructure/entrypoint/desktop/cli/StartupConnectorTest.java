package com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli;

import static org.junit.jupiter.api.Assertions.*;

import com.jcaa.usersmanagement.infrastructure.adapter.persistence.exception.PersistenceException;
import com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli.io.ConsoleIO;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("StartupConnector")
class StartupConnectorTest {

  private final ByteArrayOutputStream output = new ByteArrayOutputStream();

  private <T> StartupConnector<T> connector(final String input, final Supplier<T> startup) {
    final ConsoleIO console =
        new ConsoleIO(new Scanner(input), new PrintStream(output, true, StandardCharsets.UTF_8));
    return new StartupConnector<>(startup, console);
  }

  private String printed() {
    return output.toString(StandardCharsets.UTF_8);
  }

  private static PersistenceException connectionFailed() {
    return PersistenceException.becauseConnectionFailed(
        new SQLException("The connection attempt failed."));
  }

  @Test
  @DisplayName("si conecta a la primera retorna lo construido sin mostrar mensajes")
  void shouldReturnOnFirstTry() {
    assertEquals(Optional.of("ok"), connector("", () -> "ok").connect());
    assertEquals("", printed());
  }

  @Test
  @DisplayName("si falla la conexion muestra un mensaje claro y reintenta cuando el usuario dice s")
  void shouldRetryWhenUserAccepts() {
    final AtomicInteger attempts = new AtomicInteger();
    final Supplier<String> startup =
        () -> {
          if (attempts.incrementAndGet() == 1) {
            throw connectionFailed();
          }
          return "ok";
        };

    assertEquals(Optional.of("ok"), connector("S\n", startup).connect());
    assertEquals(2, attempts.get());
    assertTrue(printed().contains("No se pudo conectar a la base de datos."));
    assertTrue(printed().contains("Detalle: The connection attempt failed."));
    assertFalse(printed().contains("at com.jcaa"));
  }

  @Test
  @DisplayName("si el usuario no quiere reintentar retorna vacio")
  void shouldStopWhenUserDeclines() {
    final Supplier<String> startup = () -> { throw connectionFailed(); };

    assertTrue(connector("n\n", startup).connect().isEmpty());
  }

  @Test
  @DisplayName("si ya no hay entrada disponible no reintenta")
  void shouldStopWhenThereIsNoInput() {
    final Supplier<String> startup = () -> { throw connectionFailed(); };

    assertTrue(connector("", startup).connect().isEmpty());
  }

  @Test
  @DisplayName("un error de configuracion se informa sin ofrecer reintento")
  void shouldReportConfigurationError() {
    final Supplier<String> startup =
        () -> { throw new IllegalArgumentException("Unsupported db.engine: oracle"); };

    assertTrue(connector("s\n", startup).connect().isEmpty());
    assertTrue(printed().contains("La configuracion de la aplicacion no es valida"));
    assertTrue(printed().contains("oracle"));
    assertFalse(printed().contains("reintentar"));
  }

  @Test
  @DisplayName("si el servidor no existe lo explica con el nombre del host")
  void shouldExplainUnknownHost() {
    final Supplier<String> startup =
        () -> {
          throw PersistenceException.becauseConnectionFailed(
              new SQLException(
                  "The connection attempt failed.",
                  new java.net.UnknownHostException("host-que-no-existe.invalid")));
        };

    connector("n\n", startup).connect();

    assertTrue(
        printed().contains("no se encontro el servidor 'host-que-no-existe.invalid'"));
  }
}
