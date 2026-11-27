package com.incidentmanager.fakes;

import com.incidentmanager.dao.UsuarioDAO;
import com.incidentmanager.exception.UsuarioException;
import com.incidentmanager.model.Usuario;
import com.incidentmanager.model.enums.RolUsuario;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

public class InMemoryUsuarioDAO implements UsuarioDAO {
    private final Map<Integer, Usuario> datos = new LinkedHashMap<>();
    private final Map<Integer, Integer> intentos = new HashMap<>();
    private final Map<Integer, LocalDateTime> bloqueos = new HashMap<>();
    private int siguienteId = 1;

    /** Atajo para las pruebas: crea un usuario con hash ya calculado (o cualquier texto). */
    public Usuario agregar(String nombre, RolUsuario rol) {
        Usuario u = new Usuario(0, nombre, nombre.toLowerCase() + "@test.com", "x", rol, LocalDateTime.now());
        crear(u);
        return u;
    }

    @Override public int crear(Usuario u) { u.setId(siguienteId++); datos.put(u.getId(), copiar(u)); return u.getId(); }
    @Override public Usuario buscar(int id) { Usuario u = datos.get(id); return u == null ? null : copiar(u); }
    @Override public Usuario buscarPorEmail(String e) { return datos.values().stream().filter(u -> u.getEmail().equals(e)).findFirst().map(InMemoryUsuarioDAO::copiar).orElse(null); }
    @Override public List<Usuario> listarTodos() { return datos.values().stream().map(InMemoryUsuarioDAO::copiar).collect(Collectors.toList()); }
    @Override public List<Usuario> listarPorRol(RolUsuario r) { return datos.values().stream().filter(u -> u.getRol() == r).map(InMemoryUsuarioDAO::copiar).collect(Collectors.toList()); }
    @Override public boolean actualizar(Usuario u) {
        if (u.getRol() == null) throw new NullPointerException("rol null llegó al DAO");
        datos.put(u.getId(), copiar(u)); return true;
    }
    @Override public boolean eliminar(int id) { return datos.remove(id) != null; }
    @Override public int getIntentosFallidos(int id) { return intentos.getOrDefault(id, 0); }
    @Override public void setIntentosFallidos(int id, int n) { intentos.put(id, n); }
    @Override public LocalDateTime getBloqueadoHasta(int id) { return bloqueos.get(id); }
    @Override public void setBloqueadoHasta(int id, LocalDateTime h) { bloqueos.put(id, h); }
    @Override public boolean eliminarAdminSeguro(int id) throws UsuarioException {
        if (listarPorRol(RolUsuario.ADMIN).size() <= 1) throw new UsuarioException("No se puede eliminar el único administrador del sistema");
        return eliminar(id);
    }

    private static Usuario copiar(Usuario o) {
        return new Usuario(o.getId(), o.getNombre(), o.getEmail(), o.getPassword(), o.getRol(), o.getFechaRegistro());
    }
}
