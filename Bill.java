package com.cliniccare.model;

import com.cliniccare.exceptions.ValidationException;
import com.cliniccare.interfaces.Billable;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * One bill for one COMPLETED appointment. Maps to the "bills" table:
 * bill_id, appointment_id, amount, payment_status, created_at.
 *
 * PROPOSED FILE (not in the original ownership table). It needs team approval
 * before it is merged. See the notes that came with this code.
 *
 * Fee rule (single place in the whole project):
 *     charge = doctor's consultation fee x ConsultationType.getFeeMultiplier()
 * The multiplier values live in ConsultationType (Member 4), so nobody
 * invents a second rule.
 */
public final class Bill implements Billable {

    public static final String PAID = "PAID";
    public static final String UNPAID = "UNPAID";

    private int billId;              // 0 until the bill has been saved
    private int appointmentId;
    private double amount;
    private String paymentStatus;
    private LocalDateTime createdAt;

    /**
     * Creates a NEW bill. The amount is worked out here from the doctor's fee
     * and the consultation type, and the bill starts as UNPAID.
     */
    public Bill(int appointmentId, double doctorFee, ConsultationType consultationType)
            throws ValidationException {
        if (consultationType == null) {
            throw new ValidationException("A consultation type is needed to create a bill.");
        }
        if (doctorFee < 0) {
            throw new ValidationException("The doctor's fee cannot be negative.");
        }
        setAppointmentId(appointmentId);
        this.amount = applyFeeRule(doctorFee, consultationType);
        this.paymentStatus = UNPAID;
        this.createdAt = LocalDateTime.now();
    }

    /**
     * Rebuilds a bill that already exists in the database (used by BillDAO).
     */
    public Bill(int billId, int appointmentId, double amount,
                String paymentStatus, LocalDateTime createdAt) throws ValidationException {
        this.billId = billId;
        setAppointmentId(appointmentId);
        setAmount(amount);
        setPaymentStatus(paymentStatus);
        this.createdAt = createdAt;
    }

    /** The one place where the fee rule is applied. Rounded to 2 decimals. */
    private static double applyFeeRule(double doctorFee, ConsultationType type) {
        double charge = doctorFee * type.getFeeMultiplier();
        return Math.round(charge * 100.0) / 100.0;
    }

    // ---- Billable ----

    @Override
    public double calculateCharge() {
        return amount;
    }

    // ---- getters and setters ----

    public int getBillId() {
        return billId;
    }

    public void setBillId(int billId) {
        this.billId = billId;
    }

    public int getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(int appointmentId) throws ValidationException {
        if (appointmentId <= 0) {
            throw new ValidationException("A bill must belong to a valid appointment.");
        }
        this.appointmentId = appointmentId;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) throws ValidationException {
        if (amount < 0) {
            throw new ValidationException("A bill amount cannot be negative.");
        }
        this.amount = amount;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    /** Accepts only PAID or UNPAID (any letter case). */
    public void setPaymentStatus(String paymentStatus) throws ValidationException {
        this.paymentStatus = normaliseStatus(paymentStatus);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isPaid() {
        return PAID.equals(paymentStatus);
    }

    /**
     * Checks a payment status text and returns it in the exact stored form.
     * Static so BillDAO can reuse the same check.
     */
    public static String normaliseStatus(String status) throws ValidationException {
        if (status != null) {
            String cleaned = status.trim().toUpperCase(Locale.ROOT);
            if (cleaned.equals(PAID) || cleaned.equals(UNPAID)) {
                return cleaned;
            }
        }
        throw new ValidationException("Payment status must be PAID or UNPAID.");
    }

    @Override
    public String toString() {
        return "Bill #" + billId + " (appointment " + appointmentId + ", "
                + String.format(Locale.ROOT, "%.2f", amount) + ", " + paymentStatus + ")";
    }
}
