# Roadmap: Java Incident Manager

## Contexto

- **Origen:** proyecto grupal de la UCSM de mayo de 2026, llamado "Sistema de gestión de incidentes". El equipo fue Santiago, Ángel Salas y Fabián Huamani.
- **Repo:** antes se llamaba `Sistema-de-gestion-de-inicidentes`. El 27/11/2026 se renombró a `Java-Incident-Manager`, y GitHub redirige la URL vieja.
- **Estado:** funcional, con 49 pruebas JUnit en verde y probado de punta a punta contra MariaDB.

### Qué se hizo en la revisión del 27/11/2026

**Estructura**
- Proyecto Maven estándar (`src/main/java/com/incidentmanager`), con paquetes en minúscula.
- Se quitaron los `.class`, `target/`, `.idea` y `proyecto_completo.txt` que estaban versionados.

**Errores corregidos** (cada uno tiene su prueba en `src/test`)

| # | Error | Archivo |
|---|---|---|
| 1 | Se podía cerrar un incidente PENDIENTE o cerrarlo dos veces | `IncidenteService.cerrarIncidente` |
| 2 | Asignar técnico a un incidente RESUELTO o CERRADO lo reabría | `IncidenteService.asignarTecnico` |
| 3 | "Cambiar estado" permitía EN_PROCESO sin técnico y RESUELTO sin solución | `IncidenteService.cambiarEstado` |
| 4 | Se podía resolver con una solución vacía, y quedaba "SOLUCIÓN: null" | `IncidenteService.resolverIncidente` |
| 5 | Cualquier técnico veía y comentaba incidentes que no tenía asignados | `IncidenteService` (comentarios) |
| 6 | `buscarIncidente` no tenía control de acceso | `IncidenteController` |
| 7 | Se podía quitar el rol al último ADMIN, y un rol `null` reventaba en el DAO | `UsuarioService.actualizarUsuario` |
| 8 | `historial_estados` existía, pero **nunca se escribía** | nuevo `HistorialEstadoDAO` |
| 9 | `fecha_resolucion` nunca se guardaba | `IncidenteService` y `IncidenteDAOImpl` |
| 10 | El regex de email rechazaba subdominios (`@ucsm.edu.pe`) | `Validador` |
| 11 | El diálogo "Asignar técnico" mostraba `Model.Usuario@1b2c3d` | `Usuario.toString` |
| 12 | El esquema estaba en 3 copias distintas (Java y 2 scripts). Las bases creadas con los scripts no tenían `fecha_resolucion` | `db/schema.sql` + migraciones |
| 13 | Los scripts **dejaban sin contraseña al root de MariaDB** y usaban `pacman -Sy` (actualización parcial) | `scripts/setup.sh` |
| 14 | El pool de conexiones no se cerraba al salir y se creaba al cargar la clase | `ConexionBD` y `Main.stop` |

**Testabilidad**
- Los servicios reciben los DAO por constructor.
- Las pruebas usan DAOs en memoria (`src/test/.../fakes`).

---

## Limitaciones conocidas

- **No hay pruebas de la interfaz JavaFX ni de los DAO JDBC.** Los DAO se probaron a mano contra MariaDB, pero no hay pruebas automáticas.
- **Las validaciones de longitud están repetidas** en la vista, el controlador y el servicio. Solo debería quedar la del servicio.
- **Los DAO tragan las `SQLException`:** las imprimen en `System.err` y devuelven `-1`, `false` o `null`. La interfaz no distingue "no existe" de "falló la base de datos".
- No hay logging real; se usa `System.out` y `System.err`.
- `ReporteService` todavía tiene métodos `@Deprecated` sin filtro por rol.
- La tabla `notificaciones` y las columnas `activo`, `telefono`, `ultimo_login` y `es_interno` existen, pero no se usan.
- Las bases creadas antes del 27/11 conservan la FK vieja de `historial_estados` (con `ON DELETE CASCADE`). La migración solo agrega columnas.
- La vista consulta la base en el hilo de JavaFX, así que la interfaz se congela si la base tarda en responder.

---

## Próximos pasos (de menor a mayor)

### 1. Calidad
- [ ] Pruebas de integración de los DAO con Testcontainers (MariaDB).
- [ ] Logging con SLF4J y Logback, y dejar `System.err`.
- [ ] Lanzar `BaseDeDatosException` desde los DAO en lugar de devolver `-1`/`null`, y mostrarla en la interfaz.
- [ ] Dejar las validaciones solo en el servicio y borrar los métodos `@Deprecated` de `ReporteService`.
- [ ] Hacer las consultas en segundo plano (`javafx.concurrent.Task`).
- [ ] GitHub Actions: `mvn test` en cada push.

### 2. Funciones
- [ ] **SLA por prioridad** (por ejemplo, CRITICA en 4 h y ALTA en 24 h), con alerta en la tabla cuando un incidente vence.
- [ ] **Métricas:** tiempo medio de resolución (ya se guarda `fecha_resolucion`), tickets por técnico y backlog por prioridad.
- [ ] **Exportar reportes** a PDF (OpenPDF) o Excel (Apache POI).
- [ ] **Notificaciones** dentro de la app, usando la tabla `notificaciones` que ya existe, y después por correo.
- [ ] Adjuntar capturas a un incidente.
- [ ] Comentarios internos, visibles solo para técnicos y ADMIN (la columna `es_interno` ya existe).
- [ ] Búsqueda y filtros en la tabla: estado, prioridad, técnico y fecha.
- [ ] Cambio de contraseña desde la interfaz (ya existe en el servicio).

### 3. Arquitectura
- [ ] **API REST con Spring Boot** que reutilice `model`, `service` y las interfaces `dao`, más un frontend web (React o Angular). Así sale un mini helpdesk web, más atractivo para el portafolio.
- [ ] Reemplazar JDBC a mano por Spring Data JPA y las migraciones por Flyway.
- [ ] Autenticación con JWT.

### 4. Extra
- [ ] `docker-compose.yml` con la app y MariaDB para levantarlo con un solo comando.
- [ ] Capturas o GIF en el README.
- [ ] Datos de demo (un `seed.sql` opcional).
