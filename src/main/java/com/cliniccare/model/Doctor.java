package com.cliniccare.model;

/**
 * A doctor working at the clinic.
 * Inherits id, name and contact from Person and adds the doctor-only fields.
 */
public class Doctor extends Person {

    private String specialization;
    private double consultationFee;
    private boolean active;

    /** Full constructor, used when a row is read back from the database. */
    public Doctor(int id, String name, String contact, String specialization,
                  double consultationFee, boolean active) {
        super(id, name, contact);
        this.specialization = specialization;
        this.consultationFee = consultationFee;
        this.active = active;
    }

    /** Constructor for a new doctor: id 0 means "not saved yet", new doctors start active. */
    public Doctor(String name, String contact, String specialization, double consultationFee) {
        this(0, name, contact, specialization, consultationFee, true);
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public double getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(double consultationFee) {
        this.consultationFee = consultationFee;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String displayDetails() {
        return "Doctor #" + getId() + ": " + getName()
                + ", " + specialization
                + ", Contact " + getContact()
                + ", Fee " + String.format("%.2f", consultationFee)
                + ", " + (active ? "Active" : "Inactive");
    }
}
