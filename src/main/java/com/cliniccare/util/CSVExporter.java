package com.cliniccare.util;

import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.exceptions.ValidationException;
import com.cliniccare.model.Appointment;
import com.cliniccare.model.Bill;
import com.cliniccare.model.Doctor;
import com.cliniccare.model.Patient;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Writes patients, doctors, appointments and bills to CSV files.
 *
 * Every export method takes the list to write and the file to write it to,
 * and returns how many data rows were written (the header row is not counted).
 * The first row of each file holds the column names, which match the
 * database column names.
 *
 * Fields containing a comma, a double quote or a line break are wrapped in
 * double quotes, and any double quote inside them is doubled. That is the
 * standard CSV rule, so Excel and Google Sheets read the file correctly.
 *
 * This class only formats and writes text. It never touches the database.
 */
public final class CSVExporter {

    private static final String LINE_END = "\r\n";

    // Utility class: nobody should create an object of it.
    private CSVExporter() {
    }

    // ------------------------------------------------------------------
    // The four exports
    // ------------------------------------------------------------------

    public static int exportPatients(List<Patient> patients, File file) throws ClinicCareException {
        checkInput(patients, file);
        String[] headers = {"patient_id", "name", "age", "gender", "contact", "email"};
        List<String[]> rows = new ArrayList<>();
        for (Patient p : patients) {
            rows.add(new String[]{
                    String.valueOf(p.getId()),
                    p.getName(),
                    String.valueOf(p.getAge()),
                    p.getGender(),
                    p.getContact(),
                    p.getEmail()});
        }
        return writeCsv(file, headers, rows);
    }

    public static int exportDoctors(List<Doctor> doctors, File file) throws ClinicCareException {
        checkInput(doctors, file);
        String[] headers = {"doctor_id", "name", "specialization", "contact", "consultation_fee", "is_active"};
        List<String[]> rows = new ArrayList<>();
        for (Doctor d : doctors) {
            rows.add(new String[]{
                    String.valueOf(d.getId()),
                    d.getName(),
                    d.getSpecialization(),
                    d.getContact(),
                    formatNumber(d.getConsultationFee()),
                    String.valueOf(d.isActive())});
        }
        return writeCsv(file, headers, rows);
    }

    public static int exportAppointments(List<Appointment> appointments, File file) throws ClinicCareException {
        checkInput(appointments, file);
        String[] headers = {"appointment_id", "patient_id", "doctor_id", "appointment_date",
                "appointment_time", "consultation_type", "status"};
        List<String[]> rows = new ArrayList<>();
        for (Appointment a : appointments) {
            // String.valueOf works for LocalDate, LocalTime and enums alike.
            rows.add(new String[]{
                    String.valueOf(a.getAppointmentId()),
                    String.valueOf(a.getPatientId()),
                    String.valueOf(a.getDoctorId()),
                    String.valueOf(a.getAppointmentDate()),
                    String.valueOf(a.getAppointmentTime()),
                    String.valueOf(a.getConsultationType()),
                    String.valueOf(a.getStatus())});
        }
        return writeCsv(file, headers, rows);
    }

    public static int exportBills(List<Bill> bills, File file) throws ClinicCareException {
        checkInput(bills, file);
        String[] headers = {"bill_id", "appointment_id", "amount", "payment_status", "created_at"};
        List<String[]> rows = new ArrayList<>();
        for (Bill b : bills) {
            rows.add(new String[]{
                    String.valueOf(b.getBillId()),
                    String.valueOf(b.getAppointmentId()),
                    formatNumber(b.getAmount()),
                    b.getPaymentStatus(),
                    b.getCreatedAt() == null ? "" : b.getCreatedAt().toString().replace('T', ' ')});
        }
        return writeCsv(file, headers, rows);
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    /**
     * Makes one CSV field safe to place in a file.
     * null becomes an empty field.
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        String text = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + text + "\"" : text;
    }

    /** Joins fields into one CSV line (without the line ending). */
    private static String toLine(String[] fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(fields[i]));
        }
        return line.toString();
    }

    /** Plain number with 2 decimals and a dot, whatever the computer's language settings are. */
    private static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void checkInput(List<?> records, File file) throws ValidationException {
        if (records == null) {
            throw new ValidationException("There are no records to export.");
        }
        if (file == null) {
            throw new ValidationException("Please choose a file to save the export to.");
        }
    }

    /** Writes the header and all rows. Any file problem becomes a ClinicCareException. */
    private static int writeCsv(File file, String[] headers, List<String[]> rows) throws ClinicCareException {
        File folder = file.getAbsoluteFile().getParentFile();
        if (folder != null && !folder.exists() && !folder.mkdirs()) {
            throw new ClinicCareException("Could not create the folder: " + folder.getPath());
        }

        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF'); // lets Excel recognise UTF-8 (names with accents, etc.)
            writer.write(toLine(headers));
            writer.write(LINE_END);
            for (String[] row : rows) {
                writer.write(toLine(row));
                writer.write(LINE_END);
            }
        } catch (IOException e) {
            throw new ClinicCareException("Could not write the CSV file \"" + file.getName()
                    + "\". Check that it is not open in another program. (" + e.getMessage() + ")", e);
        }
        return rows.size();
    }
}
