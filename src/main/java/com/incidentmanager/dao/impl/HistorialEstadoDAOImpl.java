package com.incidentmanager.dao.impl;

import com.incidentmanager.dao.HistorialEstadoDAO;
import com.incidentmanager.model.HistorialEstado;
import com.incidentmanager.model.enums.EstadoIncidente;
import com.incidentmanager.util.ConexionBD;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HistorialEstadoDAOImpl implements HistorialEstadoDAO {

    @Override
    public int registrar(HistorialEstado cambio) {
        String sql = "INSERT INTO historial_estados " +
                     "(incidente_id, estado_anterior, estado_nuevo, usuario_id, fecha_cambio) " +
                     "VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = ConexionBD.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setInt(1, cambio.getIncidenteId());
            if (cambio.getEstadoAnterior() != null) {
                pstmt.setString(2, cambio.getEstadoAnterior().name());
            } else {
                pstmt.setNull(2, Types.VARCHAR);
            }
            pstmt.setString(3, cambio.getEstadoNuevo().name());
            pstmt.setInt(4, cambio.getUsuarioId());
            pstmt.setTimestamp(5, Timestamp.valueOf(cambio.getFechaCambio()));
            pstmt.executeUpdate();

            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("[HistorialEstadoDAOImpl] Error al registrar cambio de estado: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public List<HistorialEstado> listarPorIncidente(int incidenteId) {
        List<HistorialEstado> historial = new ArrayList<>();
        String sql = "SELECT * FROM historial_estados WHERE incidente_id = ? ORDER BY fecha_cambio, id";

        try (Connection conn = ConexionBD.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, incidenteId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String anterior = rs.getString("estado_anterior");
                    historial.add(new HistorialEstado(
                        rs.getInt("id"),
                        rs.getInt("incidente_id"),
                        anterior != null ? EstadoIncidente.valueOf(anterior) : null,
                        EstadoIncidente.valueOf(rs.getString("estado_nuevo")),
                        rs.getInt("usuario_id"),
                        rs.getTimestamp("fecha_cambio").toLocalDateTime()));
                }
            }
        } catch (SQLException e) {
            System.err.println("[HistorialEstadoDAOImpl] Error al listar historial: " + e.getMessage());
        }
        return historial;
    }
}
