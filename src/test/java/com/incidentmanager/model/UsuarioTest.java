package com.incidentmanager.model;

import com.incidentmanager.model.enums.RolUsuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioTest {
    @Test
    void toStringEsLegibleEnListasDeLaInterfaz() {
        // El diálogo "Asignar Técnico" mostraba "Model.Usuario@1b2c3d"
        Usuario u = new Usuario(3, "Ana", "ana@mail.com", "hash", RolUsuario.TECNICO, null);
        assertEquals("Ana (ana@mail.com)", u.toString());
        assertFalse(u.toString().contains("hash"));
    }
}
