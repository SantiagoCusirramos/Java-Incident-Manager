package com.incidentmanager.dao;

import com.incidentmanager.model.Comentario;

import java.util.List;

public interface ComentarioDAO {
    int crear(Comentario comentario);
    List<Comentario> listarPorIncidente(int incidenteId);
    boolean eliminar(int id);
}