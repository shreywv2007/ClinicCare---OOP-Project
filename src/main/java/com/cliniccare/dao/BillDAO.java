package com.cliniccare.dao;

import com.cliniccare.database.DatabaseConnection;
import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.exceptions.ValidationException;
import com.cliniccare.interfaces.Repository;
import com.cliniccare.model.AppointmentStatus;
import com.cliniccare.model.Bill;
import com.cliniccare.model.ConsultationType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * All SQL for the "bills" table lives here.
 *
 * PROPOSED FILE (not in the original ownership table). It needs team approval
 * and a quick check with Member 1 that it matches the bills schema.
 *
 * Besides the shared CRUD methods from Repository<Bill>, it has the extra
 * queries billing needs: filtering by status, pending totals for the
 * dashboard, and creating a bill when an appointment is COMPLETED.
 */
public class BillDAO implements Repository<Bill> {

    // Same text format SQLite's CURRENT_TIMESTAMP uses: 2026-11-15 14:30:00
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SELECT_BILLS =
            "SELECT bill_id, appointment_id, amount, payment_status, created_at FROM bills";

    // ------------------------------------------------------------------
    // Shared CRUD methods (Repository<Bill>)
    // ------------------------------------------------------------------

    @Override
    public boolean save(Bill bill) throws ClinicCareException {
        if (bill == null) {
            throw new ValidationException("There is no bill to save.");
        }
        String sql = "INSERT INTO bills (appointment_id, amount, payment_status, created_at) "
                + "VALUES (?, ?, ?, ?)";
        LocalDateTime created = bill.getCreatedAt() != null ? bill.getCreatedAt() : LocalDateTime.now();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, bill.getAppointmentId());
            ps.setDouble(2, bill.getAmount());
            ps.setString(3, bill.getPaymentStatus());
            ps.setString(4, created.format(TIMESTAMP));

            boolean inserted = ps.executeUpdate() > 0;
            if (inserted) {
                // Hand the new database ID back to the Bill object.
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        bill.setBillId(keys.getInt(1));
                    }
                }
                bill.setCreatedAt(created);
            }
            return inserted;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not save the bill: " + e.getMessage(), e);
        }
    }

    /** @return the bill, or null if no bill has this ID */
    @Override
    public Bill findById(int id) throws ClinicCareException {
        String sql = SELECT_BILLS + " WHERE bill_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not read the bill: " + e.getMessage(), e);
        }
    }

    /** @return every bill, newest first */
    @Override
    public List<Bill> findAll() throws ClinicCareException {
        return runListQuery(SELECT_BILLS + " ORDER BY bill_id DESC", null);
    }

    /** Updates appointment, amount and status of an existing bill. */
    @Override
    public boolean update(Bill bill) throws ClinicCareException {
        if (bill == null) {
            throw new ValidationException("There is no bill to update.");
        }
        String sql = "UPDATE bills SET appointment_id = ?, amount = ?, payment_status = ? WHERE bill_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bill.getAppointmentId());
            ps.setDouble(2, bill.getAmount());
            ps.setString(3, bill.getPaymentStatus());
            ps.setInt(4, bill.getBillId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not update the bill: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(int id) throws ClinicCareException {
        String sql = "DELETE FROM bills WHERE bill_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not delete the bill: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Extra queries for billing
    // ------------------------------------------------------------------

    /** @param status "PAID" or "UNPAID" */
    public List<Bill> findByPaymentStatus(String status) throws ClinicCareException {
        String cleanStatus = Bill.normaliseStatus(status);
        return runListQuery(SELECT_BILLS + " WHERE payment_status = ? ORDER BY bill_id DESC", cleanStatus);
    }

    /** @return the bill for this appointment, or null if it has none yet */
    public Bill findByAppointmentId(int appointmentId) throws ClinicCareException {
        String sql = SELECT_BILLS + " WHERE appointment_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, appointmentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not read the bill: " + e.getMessage(), e);
        }
    }

    /**
     * Changes only the payment status of one bill.
     *
     * @return true if a bill with this ID existed and was changed
     */
    public boolean updatePaymentStatus(int billId, String status) throws ClinicCareException {
        String cleanStatus = Bill.normaliseStatus(status);
        String sql = "UPDATE bills SET payment_status = ? WHERE bill_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cleanStatus);
            ps.setInt(2, billId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new ClinicCareException("Could not change the payment status: " + e.getMessage(), e);
        }
    }

    /** Sum of all UNPAID bills. Member 6 can use this for the dashboard. */
    public double getPendingTotal() throws ClinicCareException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM bills WHERE payment_status = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Bill.UNPAID);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not work out the pending total: " + e.getMessage(), e);
        }
    }

    /** Number of UNPAID bills. Member 6 can use this for the dashboard. */
    public int countPendingBills() throws ClinicCareException {
        String sql = "SELECT COUNT(*) FROM bills WHERE payment_status = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Bill.UNPAID);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not count the pending bills: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Creating bills for COMPLETED appointments
    // ------------------------------------------------------------------

    /**
     * Creates the bill for one COMPLETED appointment.
     *
     * Whoever sets an appointment to COMPLETED (AppointmentService, Member 4)
     * should call this right afterwards. It is safe to call twice: if the
     * appointment already has a bill, that bill is returned and nothing new
     * is created.
     *
     * @return the bill for this appointment (new or existing)
     * @throws ClinicCareException if the appointment does not exist, is not
     *                             COMPLETED, or has no usable consultation type
     */
    public Bill createBillForAppointment(int appointmentId) throws ClinicCareException {
        Bill existing = findByAppointmentId(appointmentId);
        if (existing != null) {
            return existing;
        }

        // The appointment gives us the consultation type, its doctor gives us the fee.
        String sql = "SELECT a.consultation_type, d.consultation_fee "
                + "FROM appointments a JOIN doctors d ON d.doctor_id = a.doctor_id "
                + "WHERE a.appointment_id = ? AND a.status = ?";
        String typeText;
        double doctorFee;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, appointmentId);
            ps.setString(2, AppointmentStatus.COMPLETED.name());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ClinicCareException("A bill can only be created for an existing "
                            + "COMPLETED appointment (appointment ID " + appointmentId + ").");
                }
                typeText = rs.getString("consultation_type");
                doctorFee = rs.getDouble("consultation_fee");
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not read the appointment for billing: " + e.getMessage(), e);
        }

        Bill bill = new Bill(appointmentId, doctorFee, parseConsultationType(typeText, appointmentId));
        save(bill);
        return bill;
    }

    /**
     * Creates a bill for every COMPLETED appointment that does not have one yet.
     * Used by the "Generate Missing Bills" button as a safety net.
     *
     * @return how many bills were created
     */
    public int generateMissingBills() throws ClinicCareException {
        String sql = "SELECT a.appointment_id FROM appointments a "
                + "LEFT JOIN bills b ON b.appointment_id = a.appointment_id "
                + "WHERE a.status = ? AND b.bill_id IS NULL ORDER BY a.appointment_id";
        List<Integer> appointmentIds = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, AppointmentStatus.COMPLETED.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    appointmentIds.add(rs.getInt("appointment_id"));
                }
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not look for unbilled appointments: " + e.getMessage(), e);
        }

        int created = 0;
        for (int appointmentId : appointmentIds) {
            createBillForAppointment(appointmentId);
            created++;
        }
        return created;
    }

    // ------------------------------------------------------------------
    // Private helpers
    // ------------------------------------------------------------------

    /** Runs a SELECT that returns bills. parameter may be null if the query has no "?". */
    private List<Bill> runListQuery(String sql, String parameter) throws ClinicCareException {
        List<Bill> bills = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (parameter != null) {
                ps.setString(1, parameter);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    bills.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new ClinicCareException("Could not read the bills: " + e.getMessage(), e);
        }
        return bills;
    }

    /** Turns the current row of a ResultSet into a Bill object. */
    private Bill mapRow(ResultSet rs) throws SQLException, ValidationException {
        return new Bill(
                rs.getInt("bill_id"),
                rs.getInt("appointment_id"),
                rs.getDouble("amount"),
                rs.getString("payment_status"),
                parseTimestamp(rs.getString("created_at")));
    }

    /** Reads "2026-11-15 14:30:00" (or the ISO "T" form). Returns null if empty or unreadable. */
    private LocalDateTime parseTimestamp(String text) {
        if (text == null || text.length() < 19) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.substring(0, 19).replace('T', ' '), TIMESTAMP);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private ConsultationType parseConsultationType(String text, int appointmentId) throws ClinicCareException {
        if (text == null || text.trim().isEmpty()) {
            throw new ClinicCareException("Appointment " + appointmentId
                    + " has no consultation type, so its fee cannot be calculated.");
        }
        try {
            return ConsultationType.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ClinicCareException("Appointment " + appointmentId
                    + " has an unknown consultation type: " + text, e);
        }
    }
}
