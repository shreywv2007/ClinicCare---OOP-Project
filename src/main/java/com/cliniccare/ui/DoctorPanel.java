package com.cliniccare.ui;

import com.cliniccare.dao.DoctorDAO;
import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.exceptions.ValidationException;
import com.cliniccare.model.Doctor;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class DoctorPanel extends JPanel {

    // The panel talks to the database only through the DAO.
    private final DoctorDAO doctorDAO = new DoctorDAO();

    // The doctors currently shown in the table, in the same order as the rows.
    private List<Doctor> shownDoctors = new ArrayList<>();

    // Form boxes
    private JTextField idField;
    private JTextField nameField;
    private JTextField specializationField;
    private JTextField contactField;
    private JTextField feeField;
    private JCheckBox activeBox;

    // Search bar
    private JTextField searchField;
    private JButton searchButton;
    private JButton showAllButton;
    private JButton showActiveButton;

    // Form buttons
    private JButton addButton;
    private JButton updateButton;
    private JButton clearButton;

    // Table
    private DefaultTableModel tableModel;
    private JTable doctorTable;

    public DoctorPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        add(buildSearchBar(), BorderLayout.NORTH);
        add(buildTable(), BorderLayout.CENTER);
        add(buildForm(), BorderLayout.EAST);

        connectButtons();
        refresh();
    }

    private JPanel buildSearchBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));

        searchField = new JTextField(20);
        searchButton = new JButton("Search");
        showAllButton = new JButton("Show All");
        showActiveButton = new JButton("Active Only");

        bar.add(new JLabel("Search by ID or name:"));
        bar.add(searchField);
        bar.add(searchButton);
        bar.add(showAllButton);
        bar.add(showActiveButton);
        return bar;
    }

    private JScrollPane buildTable() {
        String[] columns = { "ID", "Name", "Specialization", "Contact", "Fee", "Status" };

        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        doctorTable = new JTable(tableModel);
        doctorTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        return new JScrollPane(doctorTable);
    }

    private JPanel buildForm() {
        JPanel fields = new JPanel(new GridLayout(0, 2, 5, 8));

        idField = new JTextField(15);
        idField.setEditable(false);
        nameField = new JTextField(15);
        specializationField = new JTextField(15);
        contactField = new JTextField(15);
        feeField = new JTextField(15);
        activeBox = new JCheckBox("Active", true);

        fields.add(new JLabel("Doctor ID:"));
        fields.add(idField);
        fields.add(new JLabel("Name:"));
        fields.add(nameField);
        fields.add(new JLabel("Specialization:"));
        fields.add(specializationField);
        fields.add(new JLabel("Contact:"));
        fields.add(contactField);
        fields.add(new JLabel("Consultation fee:"));
        fields.add(feeField);
        fields.add(new JLabel("Status:"));
        fields.add(activeBox);

        addButton = new JButton("Add Doctor");
        updateButton = new JButton("Update");
        clearButton = new JButton("Clear");

        JPanel buttons = new JPanel(new FlowLayout());
        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(clearButton);

        JPanel form = new JPanel(new BorderLayout(5, 10));
        form.setBorder(BorderFactory.createTitledBorder("Doctor Details"));
        form.add(fields, BorderLayout.NORTH);
        form.add(buttons, BorderLayout.CENTER);
        return form;
    }

    private void connectButtons() {
        clearButton.addActionListener(e -> clearForm());
        addButton.addActionListener(e -> addDoctor());
        updateButton.addActionListener(e -> updateDoctor());
        searchButton.addActionListener(e -> searchDoctors());
        searchField.addActionListener(e -> searchDoctors());   // Enter key
        showAllButton.addActionListener(e -> {
            searchField.setText("");
            refresh();
        });
        showActiveButton.addActionListener(e -> showActiveDoctors());

        doctorTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
            }
        });
    }

    public void showDoctors(List<Doctor> doctors) {
        shownDoctors = new ArrayList<>(doctors);
        tableModel.setRowCount(0);
        for (Doctor d : shownDoctors) {
            tableModel.addRow(new Object[]{
                d.getId(), d.getName(), d.getSpecialization(), d.getContact(),
                String.format("%.2f", d.getConsultationFee()),
                d.isActive() ? "Active" : "Inactive"
            });
        }
    }

    /** Copies the selected doctor into the form (read from the object, not the table text). */
    private void fillFormFromSelectedRow() {
        int row = doctorTable.getSelectedRow();
        if (row == -1 || row >= shownDoctors.size()) {
            return;
        }
        Doctor d = shownDoctors.get(row);
        idField.setText(String.valueOf(d.getId()));
        nameField.setText(d.getName());
        specializationField.setText(d.getSpecialization());
        contactField.setText(d.getContact());
        feeField.setText(String.format("%.2f", d.getConsultationFee()));
        activeBox.setSelected(d.isActive());
    }

    private void clearForm() {
        idField.setText("");
        nameField.setText("");
        specializationField.setText("");
        contactField.setText("");
        feeField.setText("");
        activeBox.setSelected(true);
        doctorTable.clearSelection();
    }

    // ---------- button actions ----------

    /** Reloads every doctor from the database. Other panels can call this too. */
    public void refresh() {
        try {
            showDoctors(doctorDAO.findAll());
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    private void showActiveDoctors() {
        try {
            searchField.setText("");
            showDoctors(doctorDAO.findActiveDoctors());
            if (tableModel.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "There are no active doctors.");
            }
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    private void addDoctor() {
        try {
            Doctor d = readForm(0);            // id 0 = not saved yet
            if (doctorDAO.save(d)) {
                JOptionPane.showMessageDialog(this, "Doctor added with ID " + d.getId() + ".");
                clearForm();
                refresh();
            }
        } catch (ClinicCareException e) {      // also catches ValidationException (subclass)
            showError(e.getMessage());
        }
    }

    private void updateDoctor() {
        if (idField.getText().isBlank()) {
            showError("Select a doctor in the table first.");
            return;
        }
        try {
            int id = Integer.parseInt(idField.getText());
            Doctor d = readForm(id);

            // Warn before deactivating: the doctor disappears from new bookings.
            Doctor before = doctorDAO.findById(id);
            if (before != null && before.isActive() && !d.isActive()) {
                int answer = JOptionPane.showConfirmDialog(this,
                        "Mark " + d.getName() + " as inactive?\n"
                        + "They will no longer appear when booking new appointments.\n"
                        + "Existing appointments are not cancelled automatically.",
                        "Deactivate doctor", JOptionPane.YES_NO_OPTION);
                if (answer != JOptionPane.YES_OPTION) {
                    return;
                }
            }

            if (doctorDAO.update(d)) {
                JOptionPane.showMessageDialog(this, "Doctor #" + id + " updated.");
                clearForm();
                refresh();
            } else {
                showError("Doctor #" + id + " no longer exists.");
            }
        } catch (ClinicCareException e) {      // also catches ValidationException (subclass)
            showError(e.getMessage());
        }
    }

    /** A number searches by ID; anything else searches by name. */
    private void searchDoctors() {
        String text = searchField.getText().trim();
        if (text.isEmpty()) {
            refresh();
            return;
        }
        try {
            if (text.matches("\\d+")) {
                Doctor d = doctorDAO.findById(Integer.parseInt(text));
                showDoctors(d == null ? List.of() : List.of(d));
            } else {
                showDoctors(doctorDAO.searchByName(text));
            }
            if (tableModel.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "No doctor matches \"" + text + "\".");
            }
        } catch (NumberFormatException e) {
            showError("That ID is too large.");
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    // ---------- validation ----------

    /** Checks the form and builds a Doctor, or throws ValidationException. */
    private Doctor readForm(int id) throws ValidationException {
        String name = nameField.getText().trim();
        String specialization = specializationField.getText().trim();
        String contact = contactField.getText().trim();
        String feeText = feeField.getText().trim();
        boolean active = activeBox.isSelected();

        if (name.isEmpty()) {
            throw new ValidationException("Name is required.");
        }
        if (!name.matches("[A-Za-z .'-]+")) {
            throw new ValidationException("Name can only contain letters, spaces, . ' and -.");
        }
        if (specialization.isEmpty()) {
            throw new ValidationException("Specialization is required.");
        }
        if (!specialization.matches("[A-Za-z &,.'()-]+")) {
            throw new ValidationException("Specialization can only contain letters, spaces, & , . ' ( ) and -.");
        }
        if (!contact.matches("\\+?\\d{7,15}")) {
            throw new ValidationException("Contact must be 7 to 15 digits (a leading + is allowed).");
        }
        // Up to 7 digits before the point and 2 after: no minus sign, no currency symbol.
        if (!feeText.matches("\\d{1,7}(\\.\\d{1,2})?")) {
            throw new ValidationException("Fee must be a number like 150 or 150.50 (no currency symbol).");
        }
        double fee = Double.parseDouble(feeText);
        return new Doctor(id, name, contact, specialization, fee, active);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Doctor error", JOptionPane.ERROR_MESSAGE);
    }
}
