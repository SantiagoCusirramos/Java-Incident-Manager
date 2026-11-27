package com.incidentmanager.service;

import com.incidentmanager.dao.ComentarioDAO;
import com.incidentmanager.dao.HistorialEstadoDAO;
import com.incidentmanager.dao.IncidenteDAO;
import com.incidentmanager.dao.UsuarioDAO;
import com.incidentmanager.dao.impl.ComentarioDAOImpl;
import com.incidentmanager.dao.impl.HistorialEstadoDAOImpl;
import com.incidentmanager.dao.impl.IncidenteDAOImpl;
import com.incidentmanager.dao.impl.UsuarioDAOImpl;
import com.incidentmanager.exception.IncidenteException;
import com.incidentmanager.exception.PermisoDenegadoException;
import com.incidentmanager.model.Comentario;
import com.incidentmanager.model.HistorialEstado;
import com.incidentmanager.model.Incidente;
import com.incidentmanager.model.Usuario;
import com.incidentmanager.model.enums.EstadoIncidente;
import com.incidentmanager.model.enums.Prioridad;
import com.incidentmanager.model.enums.RolUsuario;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reglas de negocio de los incidentes.
 *
 * Flujo de estados (único punto de verdad: {@link #validarTransicion}):
 * <pre>
 *   PENDIENTE ──asignar técnico──▶ EN_PROCESO ──resolver──▶ RESUELTO ──cerrar──▶ CERRADO
 *                                      └────────────cerrar───────────────────────▲
 * </pre>
 *
 * Permisos:
 *  - ADMIN: todo.
 *  - TECNICO: solo los incidentes que tiene asignados.
 *  - USUARIO: solo los incidentes que creó (ver y comentar).
 *
 * Cada cambio de estado queda registrado en historial_estados.
 */
public class IncidenteService {

    static final int MAX_TITULO      = 200;
    static final int MAX_DESCRIPCION = 5000;
    static final int MAX_COMENTARIO  = 2000;
    static final int MAX_SOLUCION    = 3000;

    private final IncidenteDAO incidenteDAO;
    private final ComentarioDAO comentarioDAO;
    private final UsuarioDAO usuarioDAO;
    private final HistorialEstadoDAO historialDAO;

    public IncidenteService() {
        this(new IncidenteDAOImpl(), new ComentarioDAOImpl(),
             new UsuarioDAOImpl(), new HistorialEstadoDAOImpl());
    }

    public IncidenteService(IncidenteDAO incidenteDAO, ComentarioDAO comentarioDAO,
                            UsuarioDAO usuarioDAO, HistorialEstadoDAO historialDAO) {
        this.incidenteDAO  = incidenteDAO;
        this.comentarioDAO = comentarioDAO;
        this.usuarioDAO    = usuarioDAO;
        this.historialDAO  = historialDAO;
    }

    // -------------------------------------------------------------------------
    // Crear
    // -------------------------------------------------------------------------

    public Incidente crearIncidente(String titulo, String descripcion,
                                    int usuarioId, Prioridad prioridad)
            throws IncidenteException {

        validarTexto(titulo, "El título", MAX_TITULO);
        validarTexto(descripcion, "La descripción", MAX_DESCRIPCION);
        if (prioridad == null) {
            throw new IncidenteException(
                "La prioridad es obligatoria. Valores válidos: BAJA, MEDIA, ALTA, CRITICA");
        }

        Incidente inc = new Incidente();
        inc.setTitulo(titulo.trim());
        inc.setDescripcion(descripcion.trim());
        inc.setUsuarioId(usuarioId);
        inc.setPrioridad(prioridad);
        inc.setEstado(EstadoIncidente.PENDIENTE);
        inc.setFechaCreacion(LocalDateTime.now());

        int id = incidenteDAO.crear(inc);
        if (id == -1) {
            throw new IncidenteException("No se pudo guardar el incidente en la base de datos.");
        }
        registrarCambio(id, null, EstadoIncidente.PENDIENTE, usuarioId);
        return incidenteDAO.buscar(id);
    }

    // -------------------------------------------------------------------------
    // Asignar técnico
    // -------------------------------------------------------------------------

    /**
     * Asigna (o reasigna) un técnico. Solo un ADMIN puede hacerlo y solo sobre
     * incidentes abiertos: asignar uno RESUELTO o CERRADO lo reabría sin control.
     */
    public boolean asignarTecnico(int incidenteId, int tecnicoId, int actorId)
            throws IncidenteException, PermisoDenegadoException {

        Usuario actor = buscarActor(actorId);
        if (actor.getRol() != RolUsuario.ADMIN) {
            throw new PermisoDenegadoException("Solo los administradores pueden asignar técnicos");
        }

        Incidente inc = buscarIncidente(incidenteId);
        EstadoIncidente anterior = inc.getEstado();
        if (anterior != EstadoIncidente.PENDIENTE && anterior != EstadoIncidente.EN_PROCESO) {
            throw new IncidenteException(
                "Solo se puede asignar un técnico a incidentes PENDIENTES o EN_PROCESO. " +
                "Estado actual: " + anterior.name());
        }

        Usuario candidato = usuarioDAO.buscar(tecnicoId);
        if (candidato == null) {
            throw new IncidenteException("El usuario con ID " + tecnicoId + " no existe");
        }
        if (candidato.getRol() != RolUsuario.TECNICO) {
            throw new IncidenteException(
                "El usuario '" + candidato.getNombre() + "' no tiene rol de TECNICO");
        }

        inc.setTecnicoId(tecnicoId);
        inc.setEstado(EstadoIncidente.EN_PROCESO);
        boolean ok = incidenteDAO.actualizar(inc);
        if (ok && anterior != EstadoIncidente.EN_PROCESO) {
            registrarCambio(incidenteId, anterior, EstadoIncidente.EN_PROCESO, actorId);
        }
        return ok;
    }

    // -------------------------------------------------------------------------
    // Resolver
    // -------------------------------------------------------------------------

    /**
     * Solo el técnico asignado o un ADMIN, solo desde EN_PROCESO y siempre con
     * una solución escrita (queda como comentario "SOLUCIÓN: ...").
     */
    public boolean resolverIncidente(int incidenteId, String solucion, int usuarioId)
            throws IncidenteException, PermisoDenegadoException {

        Incidente inc = buscarIncidente(incidenteId);
        Usuario actor = buscarActor(usuarioId);
        exigirAdminOTecnicoAsignado(inc, actor,
            "Solo el técnico asignado o un administrador puede resolver este incidente");

        if (inc.getEstado() == EstadoIncidente.RESUELTO) {
            throw new IncidenteException("El incidente ya fue resuelto anteriormente");
        }
        validarTransicion(inc.getEstado(), EstadoIncidente.RESUELTO);
        validarTexto(solucion, "La solución", MAX_SOLUCION);

        Comentario comentario = new Comentario();
        comentario.setIncidenteId(incidenteId);
        comentario.setUsuarioId(usuarioId);
        comentario.setMensaje("SOLUCIÓN: " + solucion.trim());
        comentario.setFecha(LocalDateTime.now());
        comentarioDAO.crear(comentario);

        return aplicarEstado(inc, EstadoIncidente.RESUELTO, usuarioId);
    }

    // -------------------------------------------------------------------------
    // Cerrar
    // -------------------------------------------------------------------------

    /**
     * Cierra desde EN_PROCESO o RESUELTO. Antes no validaba el estado: se podía
     * cerrar un incidente PENDIENTE (sin técnico) o cerrar dos veces.
     */
    public boolean cerrarIncidente(int incidenteId, int usuarioId, RolUsuario rol)
            throws IncidenteException, PermisoDenegadoException {

        Incidente inc = buscarIncidente(incidenteId);

        boolean esAdmin           = rol == RolUsuario.ADMIN;
        boolean esTecnicoAsignado = rol == RolUsuario.TECNICO &&
                                    Objects.equals(inc.getTecnicoId(), usuarioId);
        if (!esAdmin && !esTecnicoAsignado) {
            throw new PermisoDenegadoException("No está autorizado para cerrar este incidente");
        }

        validarTransicion(inc.getEstado(), EstadoIncidente.CERRADO);
        return aplicarEstado(inc, EstadoIncidente.CERRADO, usuarioId);
    }

    // -------------------------------------------------------------------------
    // Cambiar estado (diálogo genérico de la UI)
    // -------------------------------------------------------------------------

    /**
     * Cambio de estado genérico. Delega en las mismas reglas que las acciones
     * específicas: no permite pasar a EN_PROCESO sin técnico ni marcar RESUELTO
     * sin escribir una solución.
     */
    public boolean cambiarEstado(int incidenteId, EstadoIncidente nuevoEstado, int usuarioId)
            throws IncidenteException, PermisoDenegadoException {

        if (nuevoEstado == null) {
            throw new IncidenteException("El estado no es válido");
        }

        Incidente inc = buscarIncidente(incidenteId);
        Usuario actor = buscarActor(usuarioId);
        exigirAdminOTecnicoAsignado(inc, actor,
            "No está autorizado para cambiar el estado de este incidente. " +
            "Solo el técnico asignado o un administrador puede hacerlo.");

        validarTransicion(inc.getEstado(), nuevoEstado);

        if (nuevoEstado == EstadoIncidente.EN_PROCESO && inc.getTecnicoId() == null) {
            throw new IncidenteException(
                "Asigne un técnico para pasar el incidente a EN_PROCESO");
        }
        if (nuevoEstado == EstadoIncidente.RESUELTO) {
            throw new IncidenteException(
                "Para marcar un incidente como RESUELTO use la acción \"Resolver\" y describa la solución");
        }

        return aplicarEstado(inc, nuevoEstado, usuarioId);
    }

    // -------------------------------------------------------------------------
    // Consultas
    // -------------------------------------------------------------------------

    public List<Incidente> getIncidentesPorUsuario(int usuarioId, RolUsuario rol) {
        if (rol == RolUsuario.ADMIN) {
            return incidenteDAO.listarTodos();
        } else if (rol == RolUsuario.TECNICO) {
            return incidenteDAO.listarPorTecnico(usuarioId);
        } else {
            return incidenteDAO.listarPorUsuario(usuarioId);
        }
    }

    /** Uso interno (sin control de acceso). Desde la UI usar {@link #getIncidente}. */
    public Incidente getIncidentePorId(int id) {
        return incidenteDAO.buscar(id);
    }

    /** Devuelve el incidente solo si el actor tiene acceso a él. */
    public Incidente getIncidente(int id, Usuario actor)
            throws IncidenteException, PermisoDenegadoException {
        Incidente inc = buscarIncidente(id);
        if (!puedeAcceder(inc, actor)) {
            throw new PermisoDenegadoException("No tiene acceso a este incidente");
        }
        return inc;
    }

    public List<HistorialEstado> getHistorial(int incidenteId) {
        return historialDAO.listarPorIncidente(incidenteId);
    }

    // -------------------------------------------------------------------------
    // Comentarios
    // -------------------------------------------------------------------------

    public boolean agregarComentario(int incidenteId, int usuarioId, String mensaje)
            throws IncidenteException, PermisoDenegadoException {

        Incidente inc = buscarIncidente(incidenteId);
        if (inc.getEstado() == EstadoIncidente.CERRADO) {
            throw new IncidenteException("No se pueden agregar comentarios a un incidente cerrado");
        }
        validarTexto(mensaje, "El comentario", MAX_COMENTARIO);

        Usuario usuario = buscarActor(usuarioId);
        if (!puedeAcceder(inc, usuario)) {
            throw new PermisoDenegadoException("No tiene permiso para comentar en este incidente");
        }

        Comentario comentario = new Comentario();
        comentario.setIncidenteId(incidenteId);
        comentario.setUsuarioId(usuarioId);
        comentario.setMensaje(mensaje.trim());
        comentario.setFecha(LocalDateTime.now());
        return comentarioDAO.crear(comentario) > 0;
    }

    public List<String> getComentarios(int incidenteId, int usuarioId, RolUsuario rol)
            throws IncidenteException, PermisoDenegadoException {

        Incidente inc = buscarIncidente(incidenteId);
        if (!puedeAcceder(inc, usuarioId, rol)) {
            throw new PermisoDenegadoException(
                "No tiene permiso para ver los comentarios de este incidente");
        }

        List<String> resultado = new ArrayList<>();
        for (Comentario c : comentarioDAO.listarPorIncidente(incidenteId)) {
            Usuario autor = usuarioDAO.buscar(c.getUsuarioId());
            String nombre = autor != null ? autor.getNombre() : "Usuario " + c.getUsuarioId();
            resultado.add("[" + c.getFecha().withNano(0) + "] " + nombre + ": " + c.getMensaje());
        }
        return resultado;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Incidente buscarIncidente(int id) throws IncidenteException {
        Incidente inc = incidenteDAO.buscar(id);
        if (inc == null) {
            throw new IncidenteException("Incidente no encontrado");
        }
        return inc;
    }

    private Usuario buscarActor(int usuarioId) throws PermisoDenegadoException {
        Usuario actor = usuarioDAO.buscar(usuarioId);
        if (actor == null) {
            throw new PermisoDenegadoException("Usuario no encontrado");
        }
        return actor;
    }

    private boolean puedeAcceder(Incidente inc, Usuario actor) {
        return actor != null && puedeAcceder(inc, actor.getId(), actor.getRol());
    }

    /** ADMIN: todos. TECNICO: los asignados. USUARIO: los propios. */
    private boolean puedeAcceder(Incidente inc, int usuarioId, RolUsuario rol) {
        if (rol == RolUsuario.ADMIN) return true;
        if (rol == RolUsuario.TECNICO) return Objects.equals(inc.getTecnicoId(), usuarioId);
        return inc.getUsuarioId() == usuarioId;
    }

    private void exigirAdminOTecnicoAsignado(Incidente inc, Usuario actor, String mensaje)
            throws PermisoDenegadoException {
        boolean esAdmin           = actor.getRol() == RolUsuario.ADMIN;
        boolean esTecnicoAsignado = actor.getRol() == RolUsuario.TECNICO &&
                                    Objects.equals(inc.getTecnicoId(), actor.getId());
        if (!esAdmin && !esTecnicoAsignado) {
            throw new PermisoDenegadoException(mensaje);
        }
    }

    private static void validarTexto(String texto, String campo, int max) throws IncidenteException {
        if (texto == null || texto.trim().isEmpty()) {
            throw new IncidenteException(campo + " es obligatorio/a");
        }
        if (texto.trim().length() > max) {
            throw new IncidenteException(campo + " no puede superar " + max + " caracteres");
        }
    }

    /** Persiste el nuevo estado, guarda la fecha de resolución y registra el historial. */
    private boolean aplicarEstado(Incidente inc, EstadoIncidente nuevo, int usuarioId) {
        EstadoIncidente anterior = inc.getEstado();
        LocalDateTime ahora = LocalDateTime.now();

        inc.setEstado(nuevo);
        inc.setFechaActualizacion(ahora);
        if (nuevo == EstadoIncidente.RESUELTO) {
            inc.setFechaResolucion(ahora);
        }

        boolean ok = incidenteDAO.actualizar(inc);
        if (ok) {
            registrarCambio(inc.getId(), anterior, nuevo, usuarioId);
        }
        return ok;
    }

    private void registrarCambio(int incidenteId, EstadoIncidente anterior,
                                 EstadoIncidente nuevo, int usuarioId) {
        historialDAO.registrar(new HistorialEstado(
            0, incidenteId, anterior, nuevo, usuarioId, LocalDateTime.now()));
    }

    /**
     * Transiciones válidas:
     *   PENDIENTE  → EN_PROCESO
     *   EN_PROCESO → RESUELTO | CERRADO
     *   RESUELTO   → CERRADO
     *   CERRADO    → (ninguna)
     */
    private void validarTransicion(EstadoIncidente actual, EstadoIncidente nuevo)
            throws IncidenteException {

        if (actual == nuevo) {
            throw new IncidenteException("El incidente ya se encuentra en estado " + actual.name());
        }

        boolean valida = switch (actual) {
            case PENDIENTE  -> nuevo == EstadoIncidente.EN_PROCESO;
            case EN_PROCESO -> nuevo == EstadoIncidente.RESUELTO || nuevo == EstadoIncidente.CERRADO;
            case RESUELTO   -> nuevo == EstadoIncidente.CERRADO;
            case CERRADO    -> false;
        };

        if (!valida) {
            throw new IncidenteException(
                "Transición de estado no permitida: " + actual.name() + " → " + nuevo.name() + ". " +
                "Flujo válido: PENDIENTE → EN_PROCESO → RESUELTO → CERRADO");
        }
    }
}
