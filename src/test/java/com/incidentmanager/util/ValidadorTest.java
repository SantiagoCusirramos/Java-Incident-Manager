package com.incidentmanager.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorTest {

    private final Validador v = new Validador();

    @ParameterizedTest
    @ValueSource(strings = {"a@b.co", "admin@sistema.in", "alumno@ucsm.edu.pe", "x.y+z@mail.google.com", "a@my-domain.org"})
    void emailsValidos(String email) {
        assertTrue(v.validarEmail(email), email);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "sin-arroba", "user@a", "user@.com", "user@com.", "user@dominio.c", "user@a..com", "@mail.com"})
    void emailsInvalidos(String email) {
        assertFalse(v.validarEmail(email), email);
    }
}
