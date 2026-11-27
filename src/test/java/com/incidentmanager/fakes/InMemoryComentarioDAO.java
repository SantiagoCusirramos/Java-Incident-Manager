package com.incidentmanager.fakes;

import com.incidentmanager.dao.ComentarioDAO;
import com.incidentmanager.model.Comentario;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class InMemoryComentarioDAO implements ComentarioDAO {
    public final List<Comentario> datos = new ArrayList<>();

    @Override public int crear(Comentario c) { c.setId(datos.size() + 1); datos.add(c); return c.getId(); }
    @Override public List<Comentario> listarPorIncidente(int id) { return datos.stream().filter(c -> c.getIncidenteId() == id).collect(Collectors.toList()); }
    @Override public boolean eliminar(int id) { return datos.removeIf(c -> c.getId() == id); }
}
