#!/usr/bin/env bash
# Prepara el entorno y arranca Java Incident Manager.
# Soporta Arch/Manjaro/CachyOS (pacman) y Debian/Ubuntu/Kali/Mint (apt).
#
# Uso:
#   export DB_USER="incidentes"  DB_PASS="una-clave"  ADMIN_INITIAL_PASSWORD="Admin123@"
#   ./scripts/setup.sh
#
# DB_URL es opcional (por defecto: jdbc:mysql://localhost:3306/sistema_incidentes?serverTimezone=UTC).
# Las tablas las crea la aplicación al arrancar desde src/main/resources/db/schema.sql.
set -euo pipefail

R='\033[0;31m' Y='\033[1;33m' G='\033[0;32m' C='\033[0;36m' B='\033[1m' X='\033[0m'
info() { echo -e "${C}[INFO]${X}  $*"; }
ok()   { echo -e "${G}[OK]${X}    $*"; }
warn() { echo -e "${Y}[WARN]${X}  $*"; }
err()  { echo -e "${R}[ERROR]${X} $*"; exit 1; }
hdr()  { echo -e "\n${B}── $* ──${X}"; }

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DB_NAME="sistema_incidentes"

[[ $EUID -eq 0 ]] && err "No ejecutar como root (el script usa sudo cuando lo necesita)."

hdr "Variables de entorno"
export DB_URL="${DB_URL:-jdbc:mysql://localhost:3306/$DB_NAME?serverTimezone=UTC}"
[[ -z "${DB_USER:-}" ]] && err 'DB_USER no definida. Ejemplo: export DB_USER="incidentes"'
[[ -z "${DB_PASS+x}" ]] && err 'DB_PASS no definida. Ejemplo: export DB_PASS="una-clave"'
[[ -z "${ADMIN_INITIAL_PASSWORD:-}" ]] && \
    warn "ADMIN_INITIAL_PASSWORD no definida: la app fallará si todavía no existe el admin inicial."
ok "DB_URL  = $DB_URL"
ok "DB_USER = $DB_USER"

hdr "Dependencias"
if command -v pacman &>/dev/null; then
    # --needed: no reinstala lo que ya está. Sin -Sy para no provocar una actualización parcial.
    sudo pacman -S --needed --noconfirm jdk21-openjdk maven mariadb
    [[ -d /var/lib/mysql/mysql ]] || \
        sudo mariadb-install-db --user=mysql --basedir=/usr --datadir=/var/lib/mysql
elif command -v apt-get &>/dev/null; then
    sudo apt-get update -qq
    sudo apt-get install -y openjdk-21-jdk maven mariadb-server
else
    err "Distribución no soportada: se necesita pacman o apt-get."
fi
ok "Java, Maven y MariaDB instalados"

hdr "MariaDB"
sudo systemctl enable --now mariadb
for i in {1..20}; do
    sudo mariadb-admin ping --silent 2>/dev/null && break
    sleep 1
    [[ $i -eq 20 ]] && err "MariaDB no responde. Revisa: systemctl status mariadb"
done
ok "MariaDB activo"

# Se usa la autenticación por socket de root (sudo mariadb); NO se cambia su contraseña.
sql_escape() { printf "%s" "$1" | sed "s/'/''/g"; }
sudo mariadb <<SQL
CREATE DATABASE IF NOT EXISTS \`$DB_NAME\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
SQL
ok "Base '$DB_NAME' lista"

if [[ "$DB_USER" != "root" ]]; then
    U=$(sql_escape "$DB_USER"); P=$(sql_escape "$DB_PASS")
    sudo mariadb <<SQL
CREATE USER IF NOT EXISTS '$U'@'localhost' IDENTIFIED BY '$P';
ALTER USER '$U'@'localhost' IDENTIFIED BY '$P';
GRANT ALL PRIVILEGES ON \`$DB_NAME\`.* TO '$U'@'localhost';
FLUSH PRIVILEGES;
SQL
    ok "Usuario '$DB_USER' con permisos sobre '$DB_NAME'"
else
    warn "Usando root como usuario de la app. Se recomienda un usuario propio."
fi

hdr "Ejecutar"
cd "$ROOT_DIR"
info "Compilando y arrancando (mvn javafx:run)..."
mvn -q clean javafx:run
