package com.incidentmanager.service;

import com.incidentmanager.exception.UsuarioException;
import com.incidentmanager.fakes.InMemoryUsuarioDAO;
import com.incidentmanager.model.Usuario;
import com.incidentmanager.model.enums.RolUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioServiceTest {

    private InMemoryUsuarioDAO usuarios;
    private UsuarioService service;

    @BeforeEach
    void setUp() {
        usuarios = new InMemoryUsuarioDAO();
        service  = new UsuarioService(usuarios);
    }

    // --- Regresión -------------------------------------------------------

    @Test
    void registroGuardaHashBcryptYPermiteLogin() throws Exception {
        Usuario u = service.registrarUsuario("Ana", "Ana@Mail.com", "secreto1");
        assertTrue(u.getPassword().startsWith("$2a$"));
        assertEquals("ana@mail.com", u.getEmail());
        assertEquals(RolUsuario.USUARIO, u.getRol());
        assertEquals(u.getId(), service.login("ana@mail.com", "secreto1").getId());
    }

    @Test
    void loginConEmailInexistenteDaElMismoMensaje() {
        UsuarioException e = assertThrows(UsuarioException.class, () -> service.login("nadie@mail.com", "secreto1"));
        assertEquals("Credenciales incorrectas", e.getMessage());
    }

    @Test
    void cincoIntentosFallidosBloqueanLaCuenta() throws Exception {
        service.registrarUsuario("Ana", "ana@mail.com", "secreto1");
        for (int i = 0; i < 5; i++) {
            assertThrows(UsuarioException.class, () -> service.login("ana@mail.com", "malmal"));
        }
        UsuarioException e = assertThrows(UsuarioException.class, () -> service.login("ana@mail.com", "secreto1"));
        assertTrue(e.getMessage().contains("bloqueada"));
    }

    @Test
    void emailDuplicadoSeRechaza() throws Exception {
        service.registrarUsuario("Ana", "ana@mail.com", "secreto1");
        assertThrows(UsuarioException.class, () -> service.registrarUsuario("Otra", "ANA@mail.com", "secreto1"));
    }

    @Test
    void noSeEliminaElUnicoAdmin() {
        Usuario admin = usuarios.agregar("Admin", RolUsuario.ADMIN);
        assertThrows(UsuarioException.class, () -> service.eliminarUsuario(admin.getId()));
    }

    // --- Errores encontrados en la revisión del 27/11/2026 ---------------

    @Test
    void emailsConSubdominioSonValidos() throws Exception {
        // Antes se rechazaba cualquier correo institucional tipo @ucsm.edu.pe
        Usuario u = service.registrarUsuario("Santi", "alumno@ucsm.edu.pe", "secreto1");
        assertEquals("alumno@ucsm.edu.pe", u.getEmail());
    }

    @Test
    void noSePuedeQuitarElRolAlUltimoAdmin() {
        Usuario admin = usuarios.agregar("Admin", RolUsuario.ADMIN);
        assertThrows(UsuarioException.class,
            () -> service.actualizarUsuario(admin.getId(), admin.getNombre(), admin.getEmail(), RolUsuario.USUARIO));
        assertEquals(RolUsuario.ADMIN, usuarios.buscar(admin.getId()).getRol());
    }

    @Test
    void conDosAdminsSiSePuedeQuitarElRolAUno() throws Exception {
        Usuario a = usuarios.agregar("Admin", RolUsuario.ADMIN);
        usuarios.agregar("Admin2", RolUsuario.ADMIN);
        assertEquals(RolUsuario.TECNICO,
            service.actualizarUsuario(a.getId(), a.getNombre(), a.getEmail(), RolUsuario.TECNICO).getRol());
    }

    @Test
    void actualizarConRolNuloSeRechazaSinLlegarAlDAO() {
        Usuario u = usuarios.agregar("Ana", RolUsuario.USUARIO);
        assertThrows(UsuarioException.class,
            () -> service.actualizarUsuario(u.getId(), u.getNombre(), u.getEmail(), null));
    }
}
