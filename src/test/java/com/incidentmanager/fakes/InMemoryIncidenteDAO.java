package com.incidentmanager.fakes;

import com.incidentmanager.dao.IncidenteDAO;
import com.incidentmanager.model.Incidente;
import com.incidentmanager.model.enums.EstadoIncidente;

import java.util.*;

public class InMemoryIncidenteDAO implements IncidenteDAO {
    private final Map<Integer, Incidente> datos = new LinkedHashMap<>();
    private int siguienteId = 1;

    @Override public int crear(Incidente i) { i.setId(siguienteId++); datos.put(i.getId(), copiar(i)); return i.getId(); }
    @Override public boolean actualizar(Incidente i) { if (!datos.containsKey(i.getId())) return false; datos.put(i.getId(), copiar(i)); return true; }
    @Override public Incidente buscar(int id) { Incidente i = datos.get(id); return i == null ? null : copiar(i); }
    @Override public List<Incidente> listarTodos() { return filtrar(i -> true); }
    @Override public List<Incidente> listarPorUsuario(int u) { return filtrar(i -> i.getUsuarioId() == u); }
    @Override public List<Incidente> listarPorTecnico(int t) { return filtrar(i -> Objects.equals(i.getTecnicoId(), t)); }
    @Override public List<Incidente> listarPorEstado(EstadoIncidente e) { return filtrar(i -> i.getEstado() == e); }
    @Override public boolean eliminar(int id) { return datos.remove(id) != null; }

    private List<Incidente> filtrar(java.util.function.Predicate<Incidente> p) {
        return datos.values().stream().filter(p).map(InMemoryIncidenteDAO::copiar).collect(java.util.stream.Collectors.toList());
    }

    /** Copia para que el servicio no pueda "guardar" cambios sin llamar a actualizar(). */
    private static Incidente copiar(Incidente o) {
        Incidente c = new Incidente(o.getId(), o.getTitulo(), o.getDescripcion(), o.getFechaCreacion(),
                o.getFechaActualizacion(), o.getUsuarioId(), o.getTecnicoId(), o.getEstado(), o.getPrioridad());
        c.setFechaResolucion(o.getFechaResolucion());
        return c;
    }
}
