package com.incidentmanager.service;

import com.incidentmanager.exception.IncidenteException;
import com.incidentmanager.exception.PermisoDenegadoException;
import com.incidentmanager.fakes.InMemoryComentarioDAO;
import com.incidentmanager.fakes.InMemoryHistorialEstadoDAO;
import com.incidentmanager.fakes.InMemoryIncidenteDAO;
import com.incidentmanager.fakes.InMemoryUsuarioDAO;
import com.incidentmanager.model.HistorialEstado;
import com.incidentmanager.model.Incidente;
import com.incidentmanager.model.Usuario;
import com.incidentmanager.model.enums.EstadoIncidente;
import com.incidentmanager.model.enums.Prioridad;
import com.incidentmanager.model.enums.RolUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IncidenteServiceTest {

    private InMemoryIncidenteDAO incidentes;
    private InMemoryComentarioDAO comentarios;
    private InMemoryUsuarioDAO usuarios;
    private InMemoryHistorialEstadoDAO historial;
    private IncidenteService service;

    private Usuario admin, tecnico, otroTecnico, usuario, otroUsuario;

    @BeforeEach
    void setUp() {
        incidentes  = new InMemoryIncidenteDAO();
        comentarios = new InMemoryComentarioDAO();
        usuarios    = new InMemoryUsuarioDAO();
        historial   = new InMemoryHistorialEstadoDAO();
        service     = new IncidenteService(incidentes, comentarios, usuarios, historial);

        admin       = usuarios.agregar("Admin", RolUsuario.ADMIN);
        tecnico     = usuarios.agregar("Tecnico", RolUsuario.TECNICO);
        otroTecnico = usuarios.agregar("Otro", RolUsuario.TECNICO);
        usuario     = usuarios.agregar("Usuario", RolUsuario.USUARIO);
        otroUsuario = usuarios.agregar("Ajeno", RolUsuario.USUARIO);
    }

    private Incidente nuevo() throws IncidenteException {
        return service.crearIncidente("Impresora", "No imprime", usuario.getId(), Prioridad.MEDIA);
    }

    private Incidente enProceso() throws Exception {
        Incidente inc = nuevo();
        service.asignarTecnico(inc.getId(), tecnico.getId(), admin.getId());
        return service.getIncidentePorId(inc.getId());
    }

    private EstadoIncidente estado(Incidente inc) {
        return service.getIncidentePorId(inc.getId()).getEstado();
    }

    // ---------------------------------------------------------------------
    // Comportamiento que ya funcionaba (regresión)
    // ---------------------------------------------------------------------

    @Nested
    class FlujoBasico {
        @Test
        void crearDejaPendienteSinTecnico() throws Exception {
            Incidente inc = nuevo();
            assertEquals(EstadoIncidente.PENDIENTE, inc.getEstado());
            assertNull(inc.getTecnicoId());
        }

        @Test
        void asignarPasaAEnProceso() throws Exception {
            Incidente inc = enProceso();
            assertEquals(EstadoIncidente.EN_PROCESO, inc.getEstado());
            assertEquals(tecnico.getId(), inc.getTecnicoId());
        }

        @Test
        void soloSePuedeAsignarATecnicos() throws Exception {
            Incidente inc = nuevo();
            assertThrows(IncidenteException.class, () -> service.asignarTecnico(inc.getId(), usuario.getId(), admin.getId()));
        }

        @Test
        void soloUnAdminPuedeAsignar() throws Exception {
            Incidente inc = nuevo();
            assertThrows(PermisoDenegadoException.class,
                () -> service.asignarTecnico(inc.getId(), tecnico.getId(), tecnico.getId()));
        }

        @Test
        void tecnicoAsignadoResuelveYDejaComentarioDeSolucion() throws Exception {
            Incidente inc = enProceso();
            assertTrue(service.resolverIncidente(inc.getId(), "Cambio de tóner", tecnico.getId()));
            assertEquals(EstadoIncidente.RESUELTO, estado(inc));
            assertTrue(comentarios.datos.stream().anyMatch(c -> c.getMensaje().contains("Cambio de tóner")));
        }

        @Test
        void tecnicoNoAsignadoNoPuedeResolver() throws Exception {
            Incidente inc = enProceso();
            assertThrows(PermisoDenegadoException.class,
                () -> service.resolverIncidente(inc.getId(), "x", otroTecnico.getId()));
        }

        @Test
        void adminPuedeResolverCualquiera() throws Exception {
            Incidente inc = enProceso();
            assertTrue(service.resolverIncidente(inc.getId(), "x", admin.getId()));
        }

        @Test
        void noSePuedeSaltarDePendienteAResuelto() throws Exception {
            Incidente inc = nuevo();
            assertThrows(IncidenteException.class,
                () -> service.cambiarEstado(inc.getId(), EstadoIncidente.CERRADO, admin.getId()));
        }

        @Test
        void usuarioComentaSoloEnLosSuyos() throws Exception {
            Incidente inc = nuevo();
            assertTrue(service.agregarComentario(inc.getId(), usuario.getId(), "¿Novedades?"));
            assertThrows(PermisoDenegadoException.class,
                () -> service.agregarComentario(inc.getId(), otroUsuario.getId(), "hola"));
        }

        @Test
        void cadaRolVeSusIncidentes() throws Exception {
            Incidente inc = enProceso();
            nuevo();
            assertEquals(2, service.getIncidentesPorUsuario(admin.getId(), RolUsuario.ADMIN).size());
            assertEquals(List.of(inc.getId()),
                service.getIncidentesPorUsuario(tecnico.getId(), RolUsuario.TECNICO).stream().map(Incidente::getId).toList());
            assertEquals(0, service.getIncidentesPorUsuario(otroUsuario.getId(), RolUsuario.USUARIO).size());
        }
    }

    // ---------------------------------------------------------------------
    // Errores encontrados en la revisión del 27/11/2026
    // ---------------------------------------------------------------------

    @Nested
    class CerrarRespetaElFlujoDeEstados {
        @Test
        void noSePuedeCerrarUnIncidentePendiente() throws Exception {
            Incidente inc = nuevo();
            assertThrows(IncidenteException.class,
                () -> service.cerrarIncidente(inc.getId(), admin.getId(), RolUsuario.ADMIN));
            assertEquals(EstadoIncidente.PENDIENTE, estado(inc));
        }

        @Test
        void noSePuedeCerrarDosVeces() throws Exception {
            Incidente inc = enProceso();
            service.cerrarIncidente(inc.getId(), admin.getId(), RolUsuario.ADMIN);
            assertThrows(IncidenteException.class,
                () -> service.cerrarIncidente(inc.getId(), admin.getId(), RolUsuario.ADMIN));
        }

        @Test
        void seCierraDesdeResuelto() throws Exception {
            Incidente inc = enProceso();
            service.resolverIncidente(inc.getId(), "ok", tecnico.getId());
            assertTrue(service.cerrarIncidente(inc.getId(), tecnico.getId(), RolUsuario.TECNICO));
            assertEquals(EstadoIncidente.CERRADO, estado(inc));
        }
    }

    @Nested
    class AsignarNoReabreIncidentes {
        @Test
        void asignarUnIncidenteCerradoFalla() throws Exception {
            Incidente inc = enProceso();
            service.cerrarIncidente(inc.getId(), admin.getId(), RolUsuario.ADMIN);
            assertThrows(IncidenteException.class, () -> service.asignarTecnico(inc.getId(), otroTecnico.getId(), admin.getId()));
            assertEquals(EstadoIncidente.CERRADO, estado(inc));
        }

        @Test
        void asignarUnIncidenteResueltoFalla() throws Exception {
            Incidente inc = enProceso();
            service.resolverIncidente(inc.getId(), "ok", tecnico.getId());
            assertThrows(IncidenteException.class, () -> service.asignarTecnico(inc.getId(), otroTecnico.getId(), admin.getId()));
            assertEquals(EstadoIncidente.RESUELTO, estado(inc));
        }

        @Test
        void reasignarUnoEnProcesoCambiaElTecnico() throws Exception {
            Incidente inc = enProceso();
            assertTrue(service.asignarTecnico(inc.getId(), otroTecnico.getId(), admin.getId()));
            assertEquals(otroTecnico.getId(), service.getIncidentePorId(inc.getId()).getTecnicoId());
        }
    }

    @Nested
    class CambiarEstado {
        @Test
        void pasarAEnProcesoSinTecnicoAsignadoFalla() throws Exception {
            Incidente inc = nuevo();
            assertThrows(IncidenteException.class,
                () -> service.cambiarEstado(inc.getId(), EstadoIncidente.EN_PROCESO, admin.getId()));
            assertEquals(EstadoIncidente.PENDIENTE, estado(inc));
        }

        @Test
        void resolverPorCambiarEstadoExigeUsarResolver() throws Exception {
            // Saltarse "Resolver" dejaba el incidente resuelto sin ninguna solución escrita.
            Incidente inc = enProceso();
            assertThrows(IncidenteException.class,
                () -> service.cambiarEstado(inc.getId(), EstadoIncidente.RESUELTO, tecnico.getId()));
            assertEquals(EstadoIncidente.EN_PROCESO, estado(inc));
        }

        @Test
        void resolverExigeUnaSolucion() throws Exception {
            Incidente inc = enProceso();
            assertThrows(IncidenteException.class, () -> service.resolverIncidente(inc.getId(), "  ", tecnico.getId()));
            assertThrows(IncidenteException.class, () -> service.resolverIncidente(inc.getId(), null, tecnico.getId()));
        }
    }

    @Nested
    class TecnicoSoloAccedeASusIncidentes {
        @Test
        void tecnicoNoAsignadoNoPuedeComentar() throws Exception {
            Incidente inc = enProceso();
            assertThrows(PermisoDenegadoException.class,
                () -> service.agregarComentario(inc.getId(), otroTecnico.getId(), "hola"));
        }

        @Test
        void tecnicoNoAsignadoNoPuedeLeerComentarios() throws Exception {
            Incidente inc = enProceso();
            assertThrows(PermisoDenegadoException.class,
                () -> service.getComentarios(inc.getId(), otroTecnico.getId(), RolUsuario.TECNICO));
        }

        @Test
        void tecnicoAsignadoSiPuede() throws Exception {
            Incidente inc = enProceso();
            assertTrue(service.agregarComentario(inc.getId(), tecnico.getId(), "Voy en camino"));
            assertEquals(1, service.getComentarios(inc.getId(), tecnico.getId(), RolUsuario.TECNICO).size());
        }

        @Test
        void verDetalleDeIncidenteAjenoFalla() throws Exception {
            Incidente inc = enProceso();
            assertThrows(PermisoDenegadoException.class, () -> service.getIncidente(inc.getId(), otroUsuario));
            assertThrows(PermisoDenegadoException.class, () -> service.getIncidente(inc.getId(), otroTecnico));
            assertEquals(inc.getId(), service.getIncidente(inc.getId(), usuario).getId());
        }
    }

    @Nested
    class HistorialYFechas {
        @Test
        void cadaCambioDeEstadoQuedaEnElHistorial() throws Exception {
            Incidente inc = enProceso();
            service.resolverIncidente(inc.getId(), "ok", tecnico.getId());
            service.cerrarIncidente(inc.getId(), admin.getId(), RolUsuario.ADMIN);

            List<HistorialEstado> cambios = service.getHistorial(inc.getId());
            assertEquals(List.of(EstadoIncidente.PENDIENTE, EstadoIncidente.EN_PROCESO, EstadoIncidente.RESUELTO, EstadoIncidente.CERRADO),
                cambios.stream().map(HistorialEstado::getEstadoNuevo).toList());
            assertNull(cambios.get(0).getEstadoAnterior());
            assertEquals(EstadoIncidente.RESUELTO, cambios.get(3).getEstadoAnterior());
            assertEquals(admin.getId(), cambios.get(3).getUsuarioId());
        }

        @Test
        void resolverGuardaLaFechaDeResolucion() throws Exception {
            Incidente inc = enProceso();
            assertNull(inc.getFechaResolucion());
            service.resolverIncidente(inc.getId(), "ok", tecnico.getId());
            assertNotNull(service.getIncidentePorId(inc.getId()).getFechaResolucion());
        }
    }
}
