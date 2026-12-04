# users-menagement-desktop-hezagonal-ddd
Ejemplo de una aplicación Desktop que hace CRUDL y control de acceso de Usuarios, escrita en Java,  arquitectura Hexagonal y enfoque DDD, usando buenas practicas y Clean code
Este es un ejemplo de Proyecto Java con hexagonal para los alumnos de UdeC

Caso de Estudio Asignado (CEA): **Agencia de Castings** (Ejercicio 3 - Modelos).

## Contenido

1. [Ejecutar la aplicación](#ejecutar-la-aplicación)
2. [Menú de consola](#menú-de-consola)
3. [Consultas del CEA](#consultas-del-cea)
4. [Exportación y aviso por correo](#exportación-y-aviso-por-correo)
5. [Base de datos externa (Supabase / PostgreSQL)](#base-de-datos-externa-supabase--postgresql)
6. [Configuración y credenciales](#configuración-y-credenciales)
7. [Manejo de fallos](#manejo-de-fallos)
8. [Arquitectura](#arquitectura)

## Ejecutar la aplicación

Requisitos: JDK 17 y Maven 3.9 o superior.

1. Copie `application-local.properties.example` como `application-local.properties` en la raíz
   del proyecto y complete las credenciales (ver [Configuración y credenciales](#configuración-y-credenciales)).
2. Desde la raíz del proyecto:

```powershell
mvn clean package
```

```powershell
mvn exec:java "-Dexec.mainClass=com.jcaa.usersmanagement.Main"
```

También se puede ejecutar la clase `com.jcaa.usersmanagement.Main` desde IntelliJ, con la raíz
del proyecto como directorio de trabajo (allí se busca `application-local.properties`).

Pruebas unitarias: `mvn test`.

## Menú de consola

| Opción | Acción |
|--------|--------|
| 1 - 6 | Usuarios: listar, buscar, crear, actualizar, eliminar e iniciar sesión |
| 7 - 11 | Clientes: listar, buscar, crear, actualizar y eliminar (CRUDL de la entidad CLIENTE) |
| 12 - 16 | Consultas 1 a 5 del CEA (ver abajo) |
| 0 | Salir |

## Consultas del CEA

Las consultas usan JDBC con `PreparedStatement` (sin ORM). Los filtros se piden por consola, se
validan con Jakarta Validation y se envían como parámetros `?`, nunca concatenados al SQL.
El código está en
[`CeaQueryRepositoryJdbc`](src/main/java/com/jcaa/usersmanagement/infrastructure/adapter/persistence/repository/CeaQueryRepositoryJdbc.java).

Los resultados esperados corresponden a los datos de prueba de `database/postgresql/02_data.sql`.

| # | Opción | Enunciado | Filtros | Técnica SQL | Resultado esperado con los datos de prueba |
|---|--------|-----------|---------|-------------|---------------------------------------------|
| 1 | 12 | Listar los castings contratados por un cliente en particular | Código del cliente (ej. `CLI101`) | `JOIN` casting - cliente | `CLI101`: 5 castings (LAB07, LAB09, LAB11, LAB14, LAB17) ordenados por fecha de contratación |
| 2 | 13 | Filtrar los candidatos por edad y género | Edad mínima, edad máxima (0 a 120) y sexo (`M`, `F` u `O`) | `JOIN` candidato - perfil_candidato, `BETWEEN` sobre la fecha de nacimiento | 18 a 30 años, `F`: 2 candidatas (CAN105 Valentina Rojas y CAN101 Mariana Zuluaga) |
| 3 | 14 | Identificar la rentabilidad de un cliente en particular | Código del cliente (ej. `CLI106`) | **Agregación**: `COUNT`, `SUM`, `AVG`, `MAX` con `LEFT JOIN` y `GROUP BY` | `CLI106`: 23 castings, ingreso total 74150000.00, costo promedio 3223913.04, casting de mayor valor 12500000.00 |
| 4 | 15 | Obtener detalles del desempeño histórico de un candidato | Código del candidato (ej. `CAN104`) | `JOIN` resultado_prueba - prueba - fase - casting | `CAN104`: 5 pruebas en CAS101 y CAS102, todas `APROBADO` |
| 5 | 16 | Listar los castings presenciales con al menos una prueba individual | Mínimo de pruebas (1 a 1000) | `JOIN` de 5 tablas, `GROUP BY` y `HAVING COUNT(...) >= ?` | Mínimo 1: 3 castings (CAS101 con 2 fases y 3 pruebas, CAS102 con 2 y 2, CAS103 con 1 y 1) |

Si un código no existe (por ejemplo `CAN999`) la consola muestra "No se encontraron registros
con esos filtros". Si un filtro es inválido (edad mínima mayor que la máxima, sexo distinto de
M/F/O) se muestran los errores de validación y se vuelve al menú.

## Exportación y aviso por correo

Después de cada consulta el menú ofrece exportar el resultado:

```
  Exportar resultado:
    [1] JSON
    [2] Excel
    [3] PDF
    [0] No exportar
```

El archivo se guarda en la carpeta `exports/` (propiedad `export.directory`, ignorada por Git)
con el nombre `consulta<N>_<aaaaMMdd_HHmmss>.<extensión>`.

La exportación aplica el **patrón Strategy**:

| Rol | Clase |
|-----|-------|
| Contrato común (estrategia) | [`ReportExporterPort`](src/main/java/com/jcaa/usersmanagement/application/port/out/ReportExporterPort.java) |
| Estrategia JSON (Jackson) | [`JsonReportExporter`](src/main/java/com/jcaa/usersmanagement/infrastructure/adapter/export/JsonReportExporter.java) |
| Estrategia Excel `.xlsx` (Apache POI) | [`ExcelReportExporter`](src/main/java/com/jcaa/usersmanagement/infrastructure/adapter/export/ExcelReportExporter.java) |
| Estrategia PDF (OpenPDF) | [`PdfReportExporter`](src/main/java/com/jcaa/usersmanagement/infrastructure/adapter/export/PdfReportExporter.java) |
| Contexto que elige la estrategia según el formato | [`ExportQueryReportService`](src/main/java/com/jcaa/usersmanagement/application/service/ExportQueryReportService.java) |

Después de exportar se envía un aviso por correo con un servidor SMTP externo (**Brevo**),
reutilizando `EmailSenderPort` y `JavaMailEmailSenderAdapter`
([`ReportExportNotificationService`](src/main/java/com/jcaa/usersmanagement/application/service/ReportExportNotificationService.java)).
El correo incluye el nombre de la consulta, la fecha, el formato, la cantidad de registros y el
nombre del archivo; no incluye contraseñas ni la ruta local del equipo.

La consola muestra los dos resultados por separado:

```
  Exportacion: OK. 5 registro(s) en ...\exports\consulta1_20261203_213530.pdf
  Enviando aviso por correo...
  Notificacion: OK, enviada a destinatario@ejemplo.com
```

## Base de datos externa (Supabase / PostgreSQL)

La aplicación usa una base **PostgreSQL alojada en Supabase**. El motor se elige con la propiedad
`db.engine` (`postgresql` o `sqlserver`); con PostgreSQL se usan los adaptadores
`UserRepositoryPostgreSql` y `ClientRepositoryPostgreSql`, y las consultas del CEA usan SQL
estándar que funciona en ambos motores.

### Scripts DDL y DML

| Script | Contenido |
|--------|-----------|
| `database/postgresql/00_create_database_local.sql` | Solo para PostgreSQL local: crea el rol `7502523001_Jarnedo` y la base `7502523001_3_MODELOS`. La contraseña se pasa como variable de `psql`. |
| `database/postgresql/01_schema.sql` | DDL: 13 tablas del caso de estudio y la tabla `users`, llaves primarias y foráneas, restricciones `CHECK` y el trigger `trg_resultados_auto`. |
| `database/postgresql/02_data.sql` | DML: datos de prueba en orden de llaves foráneas, ajuste de secuencias y el administrador inicial. |
| `database/postgresql/03_supabase_rls.sql` | Solo Supabase: activa Row Level Security en las 14 tablas para que la API pública de Supabase no exponga los datos. La aplicación se conecta por JDBC como dueño de las tablas y no se ve afectada. |

### Restaurar en Supabase

1. Cree un proyecto en [supabase.com](https://supabase.com) y guarde la contraseña de la base.
2. En **SQL Editor** ejecute, en este orden, el contenido de `01_schema.sql`, `02_data.sql` y
   `03_supabase_rls.sql`.
3. En el botón **Connect** copie los datos del **Session pooler** (host, puerto, base y usuario)
   y colóquelos en `application-local.properties`.

También se puede usar `psql` con la cadena de conexión del Session pooler:

```powershell
psql "postgresql://<usuario>@<host>:5432/postgres?sslmode=require" -f database/postgresql/01_schema.sql
```

### Restaurar en PostgreSQL local

```powershell
psql -h localhost -U postgres -d postgres -v app_password='<contraseña del rol>' -f database/postgresql/00_create_database_local.sql
```

```powershell
psql -h localhost -U 7502523001_Jarnedo -d 7502523001_3_MODELOS -f database/postgresql/01_schema.sql
```

```powershell
psql -h localhost -U 7502523001_Jarnedo -d 7502523001_3_MODELOS -f database/postgresql/02_data.sql
```

Usuario inicial para probar el login (opción 6): `admin@castings.local` / `Admin1234!`.
Conviene cambiar esa contraseña con la opción 4 después de la primera prueba.

### Modelos

El Diagrama Entidad-Relación y el Modelo Relacional están en `docs/modelos/`
(`DER_agencia_castings` y `MR_agencia_castings`, en `.drawio` y `.pdf`) y corresponden a las
tablas de `01_schema.sql`.

La tabla `users` no aparece relacionada con las demás porque no pertenece al caso de estudio:
guarda las cuentas de acceso a la aplicación (opciones 1 a 6) y la usan los casos de uso de
Usuario heredados del proyecto base.

### Base anterior en SQL Server

La actividad anterior usaba SQL Server local. Sus scripts se conservan en `database/`
(`01_agencia_castings_backup.sql` y `02_users_table.sql`) y se puede volver a ese motor con
`db.engine=sqlserver`.

## Configuración y credenciales

Las credenciales **no** están en el repositorio. Cada valor se busca en este orden:

1. Variable de entorno (la clave en mayúsculas y con `_`: `db.password` → `DB_PASSWORD`).
2. Archivo `application-local.properties` en la raíz del proyecto (ignorado por Git; plantilla en
   [`application-local.properties.example`](application-local.properties.example)).
3. `src/main/resources/application.properties` (solo valores de ejemplo).

| Parámetro | Variable de entorno | Descripción |
|-----------|---------------------|-------------|
| `db.engine` | `DB_ENGINE` | `postgresql` (Supabase o local) o `sqlserver` |
| `db.host` | `DB_HOST` | Host de la base; en Supabase, el del Session pooler |
| `db.port` | `DB_PORT` | Puerto (PostgreSQL: 5432) |
| `db.name` | `DB_NAME` | Nombre de la base (`postgres` en Supabase) |
| `db.username` | `DB_USERNAME` | Usuario de la base |
| `db.password` | `DB_PASSWORD` | Contraseña de la base |
| `smtp.host` | `SMTP_HOST` | Servidor SMTP (Brevo: `smtp-relay.brevo.com`) |
| `smtp.port` | `SMTP_PORT` | Puerto SMTP (587 con STARTTLS) |
| `smtp.username` | `SMTP_USERNAME` | Usuario (login) SMTP de Brevo |
| `smtp.password` | `SMTP_PASSWORD` | Clave SMTP generada en Brevo |
| `smtp.from.address` | `SMTP_FROM_ADDRESS` | Remitente verificado en Brevo |
| `smtp.from.name` | `SMTP_FROM_NAME` | Nombre que ve el destinatario |
| `notification.recipient.email` | `NOTIFICATION_RECIPIENT_EMAIL` | Correo que recibe el aviso de cada exportación |
| `notification.recipient.name` | `NOTIFICATION_RECIPIENT_NAME` | Nombre del destinatario |
| `export.directory` | `EXPORT_DIRECTORY` | Carpeta de los archivos exportados (por defecto `exports`) |

Para obtener los datos de Brevo: **Configuración → SMTP y API → SMTP → Generar clave SMTP**, y
verificar el remitente en **Remitentes, dominios e IP**.

## Manejo de fallos

| Situación | Comportamiento |
|-----------|----------------|
| La base remota no responde al iniciar | Se muestra la causa (servidor no encontrado, contraseña incorrecta, etc.) y se ofrece reintentar. Si no se reintenta, la aplicación termina con un mensaje claro. |
| La base remota falla durante una consulta | Se informa el error con el nombre de la consulta y se vuelve al menú. |
| Filtros inválidos | Se muestran los errores de validación y se vuelve al menú. |
| La exportación falla | Se informa "Exportacion: FALLO" con el motivo y no se envía el correo. |
| El correo falla | El archivo exportado se conserva; se muestran por separado el resultado de la exportación y el estado de la notificación. El envío espera como máximo 10 segundos. |

## Arquitectura

| Capa | Elementos principales |
|------|-----------------------|
| Dominio | Modelos `UserModel`, `ClientModel`, `QueryReport`, `ExportedReport`, `NotificationResult`; enums `CeaQuery`, `ExportFormat`; value objects y excepciones |
| Aplicación | Puertos de entrada (casos de uso de Usuario, Cliente, las 5 consultas, exportar y notificar), puertos de salida (persistencia, consultas, exportadores, archivo, correo) y servicios |
| Infraestructura | Adaptadores JDBC (PostgreSQL y SQL Server), exportadores JSON/Excel/PDF, almacenamiento local de archivos, JavaMail, `DependencyContainer`, controladores y menú de consola |

### CRUDL de Cliente

Además de los casos de uso de Usuario, el proyecto implementa el CRUDL de la entidad **CLIENTE**
(opciones 7 a 11). Con él se cubren estas consultas del caso de estudio:

1. Listar todos los clientes registrados en el sistema (opción 7).
2. Mostrar los detalles de contacto de un cliente específico (opción 8).
3. Mostrar el tipo de actividad de un cliente específico: moda o publicidad/cine (opción 8).

## Nota sobre el PR #8

El PR #8 (`feat/infrastructure-client-sqlserver-adapter`) contiene 12 archivos, por encima del
límite de 10 archivos por PR. Las ramas se crearon encadenadas (cada una sobre la anterior) y la
rama `feat/delete-client-usecase` (caso de uso Eliminar Cliente, 6 archivos) no tuvo PR propio,
por lo que sus commits se integraron junto con el adaptador SQL Server (6 archivos).

El historial conserva la separación: los commits del caso de uso de eliminar
(`feat(application): add delete client ports and command`,
`feat(application): implement delete client use case`,
`test(application): add unit tests for DeleteClientService`) son independientes de los commits
del adaptador. Se decidió no reescribir el historial de `main` para mantenerlo limpio y trazable.
