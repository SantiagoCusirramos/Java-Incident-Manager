package com.incidentmanager.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SchemaTest {
    @Test
    void schemaSeLeeComoCincoCreateTable() throws Exception {
        List<String> sentencias = ConexionBD.leerSentencias("/db/schema.sql");
        assertEquals(5, sentencias.size());
        assertTrue(sentencias.stream().allMatch(s -> s.startsWith("CREATE TABLE IF NOT EXISTS")));
        assertTrue(sentencias.stream().anyMatch(s -> s.contains("fecha_resolucion")));
    }
}
