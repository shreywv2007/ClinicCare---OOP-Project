package com.cliniccare.dao;

import com.cliniccare.database.DatabaseInitializer;
import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.exceptions.ValidationException;
import com.cliniccare.model.ConsultationType;
import com.cliniccare.model.Doctor;
import com.cliniccare.model.Patient;
import com.cliniccare.service.AppointmentService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Member 3 doctor module test. Run manually with Maven exec:java; no test framework needed.
 * Uses a temporary database and fictional records only.
 */
public final class DoctorDAOSmokeTest {
    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("cliniccare-doctor-test-");
        Path file = temp.resolve("test.db");
        String previous = System.getProperty("cliniccare.db.path");
        System.setProperty("cliniccare.db.path", file.toString());
        try {
            DatabaseInitializer.initialize();
            DoctorDAO dao = new DoctorDAO();

            // Valid 1: save gives the doctor a database ID.
            Doctor smith = new Doctor("Test Smith", "0500000001", "Cardiology", 200.0);
            check(dao.save(smith), "Doctor saved");
            check(smith.getId() > 0, "Generated ID copied back into object");
            check(smith.isActive(), "New doctor starts active");

            Doctor lee = new Doctor("Test Lee", "+971500000002", "Dermatology", 150.5);
            dao.save(lee);

            // Valid 2: read back and search.
            Doctor loaded = dao.findById(smith.getId());
            check(loaded != null && loaded.getName().equals("Test Smith")
                    && loaded.getSpecialization().equals("Cardiology")
                    && loaded.getContact().equals("0500000001")
                    && loaded.getConsultationFee() == 200.0, "findById returns all fields");
            check(dao.findById(9999) == null, "Unknown ID returns null");
            check(dao.findAll().size() == 2, "findAll returns both doctors");
            check(dao.searchByName("smi").size() == 1, "Search by part of name, any case");
            check(dao.searchByName("nobody").isEmpty(), "Search with no match is empty");
            check(dao.getConsultationFee(lee.getId()) == 150.5, "Fee retrieval for billing");
            expectError(() -> dao.getConsultationFee(9999), "Fee for unknown doctor rejected");

            // Valid 3: update and active/inactive.
            lee.setConsultationFee(175.0);
            lee.setActive(false);
            check(dao.update(lee), "Doctor updated");
            Doctor leeAgain = dao.findById(lee.getId());
            check(leeAgain.getConsultationFee() == 175.0 && !leeAgain.isActive(), "Update persisted");
            List<Doctor> active = dao.findActiveDoctors();
            check(active.size() == 1 && active.get(0).getId() == smith.getId(),
                    "Inactive doctor hidden from active list");

            // Integration with Member 4: inactive doctor cannot be booked, active one can.
            Patient patient = new Patient(0, "Test Patient", "0500000009", 30, "Other", "test@example.com");
            new PatientDAO().save(patient);
            AppointmentService service = new AppointmentService();
            LocalDate future = LocalDate.now().plusDays(7);
            try {
                service.bookAppointment(patient.getId(), lee.getId(), future, LocalTime.of(10, 0),
                        ConsultationType.GENERAL);
                throw new AssertionError("FAIL: Inactive doctor was booked");
            } catch (ValidationException expected) {
                System.out.println("PASS: Inactive doctor cannot be booked");
            }
            service.bookAppointment(patient.getId(), smith.getId(), future, LocalTime.of(10, 0),
                    ConsultationType.GENERAL);
            System.out.println("PASS: Active doctor can be booked");

            // Invalid 1: database rejects a negative fee even if the UI check is skipped.
            expectError(() -> dao.save(new Doctor("Test Bad", "0500000003", "General", -5)),
                    "Negative fee rejected by database");

            // Invalid 2: doctor with appointments cannot be deleted (use deactivation).
            try {
                dao.delete(smith.getId());
                throw new AssertionError("FAIL: Doctor with appointments was deleted");
            } catch (ClinicCareException expected) {
                check(expected.getMessage().contains("inactive"), "Delete refused with friendly message");
            }
            check(dao.delete(lee.getId()), "Doctor without appointments can be deleted");
            check(dao.findById(lee.getId()) == null, "Deleted doctor is gone");

            // Persistence: reopen and data is still there.
            DatabaseInitializer.initialize();
            check(new DoctorDAO().findById(smith.getId()) != null, "Data survives re-initialization");

            System.out.println("MEMBER 3 DOCTOR SMOKE TEST PASSED");
        } finally {
            if (previous == null) System.clearProperty("cliniccare.db.path");
            else System.setProperty("cliniccare.db.path", previous);
            Files.deleteIfExists(file);
            Files.deleteIfExists(temp);
        }
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void expectError(Action action, String label) throws Exception {
        try {
            action.run();
        } catch (ClinicCareException expected) {
            System.out.println("PASS: " + label);
            return;
        }
        throw new AssertionError("FAIL: " + label);
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError("FAIL: " + label);
        }
        System.out.println("PASS: " + label);
    }
}
