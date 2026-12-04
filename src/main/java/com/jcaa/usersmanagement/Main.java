package com.jcaa.usersmanagement;

import com.jcaa.usersmanagement.infrastructure.config.DependencyContainer;
import com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli.StartupConnector;
import com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli.UserManagementCli;
import com.jcaa.usersmanagement.infrastructure.entrypoint.desktop.cli.io.ConsoleIO;
import java.util.Optional;
import java.util.Scanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Main {

  private static final Logger log = LoggerFactory.getLogger(Main.class);
  private static final int EXIT_WITHOUT_DATABASE = 1;

  public static void main(final String[] args) {
    log.info("Starting Users Management System...");
    try (final Scanner scanner = new Scanner(System.in)) {
      final ConsoleIO console = new ConsoleIO(scanner, System.out);
      final Optional<DependencyContainer> container =
          new StartupConnector<>(DependencyContainer::new, console).connect();

      if (container.isEmpty()) {
        console.println("  La aplicacion se cerro porque no hay conexion a la base de datos.");
        System.exit(EXIT_WITHOUT_DATABASE);
        return;
      }
      new UserManagementCli(
              container.get().userController(),
              container.get().clientController(),
              container.get().ceaQueryController(),
              console)
          .start();
    }
  }
}
