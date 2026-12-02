package com.cliniccare.interfaces;

/**
 * Anything that can produce a charge for the clinic.
 *
 * This is the shared contract from section 7 of the ClinicCare context file:
 * one method, no parameters, returns the charge as a double.
 *
 * Bill (com.cliniccare.model) is the class that implements it.
 */
public interface Billable {

    /**
     * @return the amount to charge, as a plain number (no currency symbol)
     */
    double calculateCharge();
}
