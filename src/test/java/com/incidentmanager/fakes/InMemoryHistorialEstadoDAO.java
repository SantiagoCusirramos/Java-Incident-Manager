package com.incidentmanager.fakes;

import com.incidentmanager.dao.HistorialEstadoDAO;
import com.incidentmanager.model.HistorialEstado;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class InMemoryHistorialEstadoDAO implements HistorialEstadoDAO {
    public final List<HistorialEstado> datos = new ArrayList<>();

    @Override public int registrar(HistorialEstado h) { h.setId(datos.size() + 1); datos.add(h); return h.getId(); }
    @Override public List<HistorialEstado> listarPorIncidente(int id) { return datos.stream().filter(h -> h.getIncidenteId() == id).collect(Collectors.toList()); }
}
