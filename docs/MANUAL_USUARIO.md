# Manual de usuario: Java Incident Manager

## 1. Requisitos

- **Java** JDK 21 o superior.
- **MariaDB** 10.5+ o **MySQL** 8+.
- **Maven** 3.9+.

---

## 2. Instalación y ejecución

### 2.1 Variables de entorno

La aplicación lee la conexión desde variables de entorno (no hay contraseñas en el código):

```bash
export DB_URL="jdbc:mysql://localhost:3306/sistema_incidentes?serverTimezone=UTC"
export DB_USER="incidentes"
export DB_PASS="una-clave"
export ADMIN_INITIAL_PASSWORD="Admin123@"   # solo se usa la primera vez
```

`DB_URL` es opcional si se usa el script (2.2).

### 2.2 Opción A: script automático (Arch o Debian/Ubuntu)

```bash
./scripts/setup.sh
```

El script:

1. Instala JDK 21, Maven y MariaDB con `pacman` o `apt`, según la distribución.
2. Arranca MariaDB.
3. Crea la base `sistema_incidentes` y el usuario `DB_USER` con permisos solo sobre esa base.
   **No modifica la contraseña de root.**
4. Compila y ejecuta la aplicación (`mvn clean javafx:run`).

### 2.3 Opción B: manual

```bash
sudo mariadb -e "CREATE DATABASE IF NOT EXISTS sistema_incidentes CHARACTER SET utf8mb4;
                 CREATE USER IF NOT EXISTS 'incidentes'@'localhost' IDENTIFIED BY 'una-clave';
                 GRANT ALL PRIVILEGES ON sistema_incidentes.* TO 'incidentes'@'localhost';"
mvn clean javafx:run
```

> En el primer arranque, la aplicación crea las tablas a partir de `src/main/resources/db/schema.sql`.
> Si la base se creó con una versión anterior, agrega las columnas que falten.
> Luego crea el administrador inicial.

### 2.4 Pruebas

```bash
mvn test
```

Las pruebas usan DAOs en memoria, así que no necesitan base de datos.

---

## 3. Credenciales iniciales

| Rol | Email | Contraseña |
|---|---|---|
| **ADMIN** | `admin@sistema.in` | El valor de `ADMIN_INITIAL_PASSWORD` |

---

## 4. Roles y permisos

| Acción | ADMIN | TECNICO | USUARIO |
|---|---|---|---|
| Crear incidente | ✓ | ✓ | ✓ |
| Ver incidentes | Todos | Los asignados a él | Los que creó |
| Ver detalle, historial y comentarios | Todos | Los asignados a él | Los que creó |
| Comentar | Todos | Los asignados a él | Los que creó |
| Asignar o reasignar técnico | ✓ | ✗ | ✗ |
| Resolver | ✓ | Los asignados a él | ✗ |
| Cambiar estado o cerrar | ✓ | Los asignados a él | ✗ |
| Pestaña Reportes | Global | Sus incidentes | ✗ |
| Administrar roles de usuarios | ✓ | ✗ | ✗ |

Reglas adicionales:

- No se puede quitar el rol ADMIN ni eliminar al **último administrador**.
- Si una cuenta acumula 5 intentos fallidos de login, queda bloqueada por 5 minutos.
- El registro público siempre crea cuentas con rol USUARIO.

---

## 5. Uso

### 5.1 Login y registro

- **Iniciar sesión:** escribir el email y la contraseña.
- **Registrarse:** escribir nombre, email y contraseña (mínimo 6 caracteres) y confirmarla.
  Se aceptan correos con subdominios, por ejemplo `@ucsm.edu.pe`.

### 5.2 Panel principal

Tiene tres pestañas:

- **Incidentes**
- **Reportes**: solo para TECNICO y ADMIN.
- **Usuarios**: solo para ADMIN. Sirve para promover a técnico o quitar ese rol.

### 5.3 Incidentes

1. **Nuevo incidente:** título, descripción y prioridad (Baja, Media, Alta o Crítica).
2. **Ver detalle:** muestra los datos, quién lo reportó, el técnico, la fecha de resolución, el **historial de estados** y los comentarios.
3. **Asignar técnico** (ADMIN): solo en incidentes PENDIENTES o EN_PROCESO. El incidente pasa a EN_PROCESO.
4. **Resolver** (técnico asignado o ADMIN): pide una solución. El incidente pasa a RESUELTO y se guarda la fecha de resolución.
5. **Cambiar estado:** sigue el flujo de la sección 6. Para marcar RESUELTO hay que usar "Resolver".
6. **Cerrar:** desde EN_PROCESO o RESUELTO.
7. **Agregar comentario:** no se puede comentar en incidentes cerrados.

### 5.4 Reportes

- Tarjetas con el número de incidentes por estado.
- Gráfico de pastel por prioridad y gráfico de barras por estado.
- Tabla con los 15 incidentes más recientes.

---

## 6. Flujo de estados

```
PENDIENTE ──(asignar técnico)──▶ EN_PROCESO ──(resolver)──▶ RESUELTO ──(cerrar)──▶ CERRADO
                                     └───────────────(cerrar)─────────────────────▲
```

- Cualquier otra transición se rechaza.
- Un incidente CERRADO ya no cambia.
- Cada transición queda en `historial_estados`, con el usuario que la hizo y la fecha.

---

## 7. Arquitectura

```
view (JavaFX) ──▶ controller ──▶ service ──▶ dao (interfaces) ──▶ dao.impl (JDBC + HikariCP) ──▶ MariaDB
                                    │
                                    └── model / model.enums / exception / util
```

| Capa | Responsabilidad |
|---|---|
| `view` | Ventanas, tablas, diálogos y gráficos |
| `controller` | Sesión actual y validaciones de entrada |
| `service` | Reglas de negocio: permisos, flujo de estados, historial y contraseñas BCrypt |
| `dao` / `dao.impl` | Acceso a datos con `PreparedStatement` |
| `util` | Conexión (`ConexionBD`), carga del esquema, migraciones y validaciones |

Los servicios reciben los DAO por constructor. Así, las pruebas usan implementaciones en memoria (`src/test/.../fakes`).

---

## 8. Base de datos

El esquema completo está en [`src/main/resources/db/schema.sql`](../src/main/resources/db/schema.sql).

| Tabla | Contenido |
|---|---|
| `usuarios` | Cuentas, rol, hash BCrypt y control de intentos fallidos |
| `incidentes` | Título, descripción, estado, prioridad, creador, técnico y fechas de creación, actualización y resolución |
| `comentarios` | Comentarios de cada incidente (la solución se guarda como `SOLUCIÓN: ...`) |
| `historial_estados` | Cada cambio de estado. Si se borra el usuario, el registro se conserva con `usuario_id = NULL` |
| `notificaciones` | Reservada para una función futura (ver `ROADMAP.md`) |

```
usuarios 1 ──< incidentes (creador)      usuarios 1 ──< incidentes (técnico)
incidentes 1 ──< comentarios             incidentes 1 ──< historial_estados
```

---

## 9. Problemas frecuentes

| Problema | Causa | Solución |
|---|---|---|
| `Variable de entorno DB_URL no configurada` | Faltan las variables | Ver 2.1 |
| `ADMIN_INITIAL_PASSWORD no configurada` | Es el primer arranque y no existe el admin | `export ADMIN_INITIAL_PASSWORD="..."` |
| `Access denied for user ...` | Usuario o clave incorrectos, o sin permisos | Repetir 2.3 con los mismos `DB_USER`/`DB_PASS` |
| `Unknown database 'sistema_incidentes'` | No se creó la base | Ver 2.3 |
| `Connection refused` | MariaDB no está corriendo | `sudo systemctl start mariadb` |
| La ventana no abre con `java -jar` | JavaFX necesita sus módulos | Usar `mvn javafx:run` |

### Comandos útiles

```bash
# Reiniciar la base desde cero (borra todos los datos)
sudo mariadb -e "DROP DATABASE IF EXISTS sistema_incidentes; CREATE DATABASE sistema_incidentes;"

# Consultar datos
mariadb -u "$DB_USER" -p sistema_incidentes -e "SELECT id, nombre, email, rol FROM usuarios;"
```
