package com.cliniccare.dao;

import com.cliniccare.database.DatabaseConnection;
import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.interfaces.Repository;
import com.cliniccare.model.Doctor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** All SQL for the doctors table lives here, never in the Swing panel. */
public class DoctorDAO implements Repository<Doctor> {

    private static final String SELECT_COLUMNS =
            "SELECT doctor_id, name, specialization, contact, consultation_fee, is_active FROM doctors ";

    @Override
    public boolean save(Doctor d) throws ClinicCareException {
        String sql = "INSERT INTO doctors (name, specialization, contact, consultation_fee, is_active) "
                   + "VALUES (?, ?, ?, ?, ?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, d.getName());
            ps.setString(2, d.getSpecialization());
            ps.setString(3, d.getContact());
            ps.setDouble(4, d.getConsultationFee());
            ps.setInt(5, d.isActive() ? 1 : 0);      // SQLite has no boolean type
            boolean saved = ps.executeUpdate() > 0;
            if (saved) {
                // SQLite made the new doctor_id; copy it back into the object.
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        d.setId(keys.getInt(1));
                    }
                }
            }
            return saved;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not save doctor: " + e.getMessage(), e);
        }
    }

    @Override
    public Doctor findById(int id) throws ClinicCareException {
        String sql = SELECT_COLUMNS + "WHERE doctor_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;   // null when not found
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not find doctor: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Doctor> findAll() throws ClinicCareException {
        return runListQuery(SELECT_COLUMNS + "ORDER BY doctor_id", null);
    }

    @Override
    public boolean update(Doctor d) throws ClinicCareException {
        String sql = "UPDATE doctors SET name = ?, specialization = ?, contact = ?, "
                   + "consultation_fee = ?, is_active = ? WHERE doctor_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, d.getName());
            ps.setString(2, d.getSpecialization());
            ps.setString(3, d.getContact());
            ps.setDouble(4, d.getConsultationFee());
            ps.setInt(5, d.isActive() ? 1 : 0);
            ps.setInt(6, d.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not update doctor: " + e.getMessage(), e);
        }
    }

    /**
     * Fails if the doctor has appointments: the foreign key protects them.
     * The team rule is to deactivate doctors instead of deleting them.
     */
    @Override
    public boolean delete(int id) throws ClinicCareException {
        String sql = "DELETE FROM doctors WHERE doctor_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            String message = String.valueOf(e.getMessage());
            if (message.contains("FOREIGN KEY")) {
                throw new ClinicCareException("Doctor #" + id
                        + " has appointments and cannot be deleted. Mark the doctor inactive instead.", e);
            }
            throw new ClinicCareException("Could not delete doctor: " + message, e);
        }
    }

    // ---------- extra queries for the doctor module ----------

    /** Doctors whose name contains the text, ignoring case. */
    public List<Doctor> searchByName(String name) throws ClinicCareException {
        return runListQuery(SELECT_COLUMNS + "WHERE name LIKE ? ORDER BY name", "%" + name.trim() + "%");
    }

    /** Only active doctors, for the appointment booking drop-down. */
    public List<Doctor> findActiveDoctors() throws ClinicCareException {
        return runListQuery(SELECT_COLUMNS + "WHERE is_active = 1 ORDER BY name", null);
    }

    /** The doctor's fee, for billing. Throws if the doctor does not exist. */
    public double getConsultationFee(int doctorId) throws ClinicCareException {
        Doctor doctor = findById(doctorId);
        if (doctor == null) {
            throw new ClinicCareException("Doctor ID " + doctorId + " does not exist.");
        }
        return doctor.getConsultationFee();
    }

    // ---------- helpers ----------

    /** Runs a SELECT that returns many doctors. The parameter may be null if the SQL has no "?". */
    private List<Doctor> runListQuery(String sql, String parameter) throws ClinicCareException {
        List<Doctor> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (parameter != null) {
                ps.setString(1, parameter);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not load doctors: " + e.getMessage(), e);
        }
        return list;
    }

    /** Turns the current database row into a Doctor object. */
    private Doctor mapRow(ResultSet rs) throws SQLException {
        return new Doctor(
                rs.getInt("doctor_id"),
                rs.getString("name"),
                rs.getString("contact"),
                rs.getString("specialization"),
                rs.getDouble("consultation_fee"),
                rs.getInt("is_active") == 1);
    }
}
