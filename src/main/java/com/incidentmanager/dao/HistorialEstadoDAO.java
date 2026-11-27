package com.incidentmanager.dao;

import com.incidentmanager.model.HistorialEstado;

import java.util.List;

public interface HistorialEstadoDAO {
    int registrar(HistorialEstado cambio);
    List<HistorialEstado> listarPorIncidente(int incidenteId);
}
