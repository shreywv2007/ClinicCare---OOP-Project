package com.cliniccare.ui;

import com.cliniccare.dao.AppointmentDAO;
import com.cliniccare.dao.BillDAO;
import com.cliniccare.dao.DoctorDAO;
import com.cliniccare.dao.PatientDAO;
import com.cliniccare.exceptions.ClinicCareException;
import com.cliniccare.interfaces.Billable;
import com.cliniccare.model.Bill;
import com.cliniccare.util.CSVExporter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Billing screen: list of bills, payment status, pending totals and CSV export.
 *
 * This class only builds the screen and reacts to clicks. There is no SQL in
 * here: the data comes from the DAO objects passed in through the constructor,
 * and the CSV writing is done by CSVExporter.
 *
 * Member 6 creates it in MainFrame like this:
 *     new BillingPanel(billDAO, patientDAO, doctorDAO, appointmentDAO)
 * and can call refreshData() whenever the Billing page is shown.
 */
public class BillingPanel extends JPanel {

    // Colours from the GUI rules: dark navy, restrained teal, light grey.
    private static final Color NAVY = new Color(0x1F2A44);
    private static final Color TEAL = new Color(0x1A9E8F);
    private static final Color LIGHT_GREY = new Color(0xF4F6F8);
    private static final Color GREY_BUTTON = new Color(0x5F6B7A);

    private static final String FILTER_ALL = "All";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final BillDAO billDAO;
    private final PatientDAO patientDAO;
    private final DoctorDAO doctorDAO;
    private final AppointmentDAO appointmentDAO;

    private final DefaultTableModel tableModel;
    private final JTable billTable;
    private final JComboBox<String> statusFilter;
    private final JLabel pendingTotalLabel;
    private final JLabel pendingCountLabel;
    private final JLabel listedTotalLabel;

    /** One export action: write something to the chosen file, return the number of rows. */
    private interface ExportAction {
        int run(File file) throws ClinicCareException;
    }

    public BillingPanel(BillDAO billDAO, PatientDAO patientDAO,
                        DoctorDAO doctorDAO, AppointmentDAO appointmentDAO) {
        this.billDAO = billDAO;
        this.patientDAO = patientDAO;
        this.doctorDAO = doctorDAO;
        this.appointmentDAO = appointmentDAO;

        // A table model whose cells cannot be edited by typing in them.
        this.tableModel = new DefaultTableModel(
                new String[]{"Bill ID", "Appointment ID", "Amount", "Payment Status", "Created"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        this.billTable = new JTable(tableModel);
        this.statusFilter = new JComboBox<>(new String[]{FILTER_ALL, Bill.UNPAID, Bill.PAID});
        this.pendingTotalLabel = createValueLabel();
        this.pendingCountLabel = createValueLabel();
        this.listedTotalLabel = createValueLabel();

        setLayout(new BorderLayout(0, 12));
        setBackground(LIGHT_GREY);
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(buildTopArea(), BorderLayout.NORTH);
        add(buildTableArea(), BorderLayout.CENTER);
        add(buildButtonArea(), BorderLayout.SOUTH);

        refreshData();
    }

    // ------------------------------------------------------------------
    // Building the screen
    // ------------------------------------------------------------------

    private JPanel buildTopArea() {
        JLabel title = new JLabel("Billing");
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(NAVY);

        JPanel cards = new JPanel(new GridLayout(1, 3, 12, 0));
        cards.setOpaque(false);
        cards.add(createSummaryCard("Pending payments (total)", pendingTotalLabel));
        cards.add(createSummaryCard("Unpaid bills", pendingCountLabel));
        cards.add(createSummaryCard("Total of bills listed below", listedTotalLabel));

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(title, BorderLayout.NORTH);
        top.add(cards, BorderLayout.CENTER);
        return top;
    }

    private JScrollPane buildTableArea() {
        billTable.setRowHeight(26);
        billTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        billTable.setSelectionBackground(TEAL);
        billTable.setSelectionForeground(Color.WHITE);
        billTable.getTableHeader().setReorderingAllowed(false);

        JScrollPane scrollPane = new JScrollPane(billTable);
        scrollPane.getViewport().setBackground(Color.WHITE);
        return scrollPane;
    }

    private JPanel buildButtonArea() {
        // Row 1: billing actions
        JButton refreshButton = createButton("Refresh", GREY_BUTTON);
        JButton generateButton = createButton("Generate Missing Bills", TEAL);
        JButton paidButton = createButton("Mark as Paid", TEAL);
        JButton unpaidButton = createButton("Mark as Unpaid", GREY_BUTTON);

        refreshButton.addActionListener(e -> refreshData());
        generateButton.addActionListener(e -> generateMissingBills());
        paidButton.addActionListener(e -> changeSelectedStatus(Bill.PAID));
        unpaidButton.addActionListener(e -> changeSelectedStatus(Bill.UNPAID));
        statusFilter.addActionListener(e -> refreshData());

        JPanel billingRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        billingRow.setOpaque(false);
        billingRow.add(new JLabel("Show:"));
        billingRow.add(statusFilter);
        billingRow.add(refreshButton);
        billingRow.add(generateButton);
        billingRow.add(paidButton);
        billingRow.add(unpaidButton);

        // Row 2: CSV exports
        JButton exportBills = createButton("Export Bills", NAVY);
        JButton exportPatients = createButton("Export Patients", NAVY);
        JButton exportDoctors = createButton("Export Doctors", NAVY);
        JButton exportAppointments = createButton("Export Appointments", NAVY);

        exportBills.addActionListener(e ->
                runExport("bills.csv", file -> CSVExporter.exportBills(billDAO.findAll(), file)));
        exportPatients.addActionListener(e ->
                runExport("patients.csv", file -> CSVExporter.exportPatients(patientDAO.findAll(), file)));
        exportDoctors.addActionListener(e ->
                runExport("doctors.csv", file -> CSVExporter.exportDoctors(doctorDAO.findAll(), file)));
        exportAppointments.addActionListener(e ->
                runExport("appointments.csv", file -> CSVExporter.exportAppointments(appointmentDAO.findAll(), file)));

        JPanel exportRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        exportRow.setOpaque(false);
        exportRow.add(new JLabel("Export to CSV:"));
        exportRow.add(exportBills);
        exportRow.add(exportPatients);
        exportRow.add(exportDoctors);
        exportRow.add(exportAppointments);

        JPanel buttons = new JPanel(new GridLayout(2, 1));
        buttons.setOpaque(false);
        buttons.add(billingRow);
        buttons.add(exportRow);
        return buttons;
    }

    private JLabel createValueLabel() {
        JLabel label = new JLabel("0.00");
        label.setFont(new Font("SansSerif", Font.BOLD, 20));
        label.setForeground(NAVY);
        return label;
    }

    private JPanel createSummaryCard(String caption, JLabel valueLabel) {
        JLabel captionLabel = new JLabel(caption);
        captionLabel.setForeground(GREY_BUTTON);

        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, TEAL),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        card.add(captionLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    private JButton createButton(String text, Color background) {
        JButton button = new JButton(text);
        button.setBackground(background);
        button.setForeground(Color.WHITE);
        button.setOpaque(true);
        button.setFocusPainted(false);
        return button;
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    /** Reloads the table and the three summary cards from the database. */
    public void refreshData() {
        try {
            String selected = (String) statusFilter.getSelectedItem();
            List<Bill> bills = FILTER_ALL.equals(selected)
                    ? billDAO.findAll()
                    : billDAO.findByPaymentStatus(selected);

            tableModel.setRowCount(0);
            for (Bill bill : bills) {
                tableModel.addRow(new Object[]{
                        bill.getBillId(),
                        bill.getAppointmentId(),
                        formatMoney(bill.getAmount()),
                        bill.getPaymentStatus(),
                        bill.getCreatedAt() == null ? "" : bill.getCreatedAt().format(DATE_TIME)});
            }

            pendingTotalLabel.setText(formatMoney(billDAO.getPendingTotal()));
            pendingCountLabel.setText(String.valueOf(billDAO.countPendingBills()));
            listedTotalLabel.setText(formatMoney(sumCharges(bills)));
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    private void generateMissingBills() {
        try {
            int created = billDAO.generateMissingBills();
            refreshData();
            if (created == 0) {
                showInfo("Every COMPLETED appointment already has a bill.");
            } else {
                showInfo(created + " new bill(s) created.");
            }
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    private void changeSelectedStatus(String newStatus) {
        int row = billTable.getSelectedRow();
        if (row < 0) {
            showInfo("Please select a bill in the table first.");
            return;
        }
        Integer billId = (Integer) tableModel.getValueAt(row, 0);
        String currentStatus = (String) tableModel.getValueAt(row, 3);
        if (newStatus.equals(currentStatus)) {
            showInfo("Bill " + billId + " is already " + newStatus + ".");
            return;
        }
        try {
            if (billDAO.updatePaymentStatus(billId, newStatus)) {
                refreshData();
                showInfo("Bill " + billId + " is now " + newStatus + ".");
            } else {
                showError("Bill " + billId + " could not be found. Try Refresh.");
            }
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    /**
     * Asks where to save, runs the export, and tells the user what happened.
     * The four export buttons all use this one method.
     */
    private void runExport(String defaultFileName, ExportAction action) {
        File file = chooseCsvFile(defaultFileName);
        if (file == null) {
            return; // the user cancelled
        }
        try {
            int rows = action.run(file);
            showInfo(rows + " record(s) exported to:\n" + file.getAbsolutePath());
        } catch (ClinicCareException e) {
            showError(e.getMessage());
        }
    }

    private File chooseCsvFile(String defaultFileName) {
        JFileChooser chooser = new JFileChooser(new File("exports"));
        chooser.setDialogTitle("Save CSV file");
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), defaultFileName));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        if (file.exists()) {
            int answer = JOptionPane.showConfirmDialog(this,
                    file.getName() + " already exists. Replace it?",
                    "Replace file?", JOptionPane.YES_NO_OPTION);
            if (answer != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        return file;
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------

    /**
     * Adds up the charges of anything Billable. The method only knows the
     * Billable interface, not the Bill class (polymorphism through an interface).
     */
    private double sumCharges(List<? extends Billable> items) {
        double total = 0;
        for (Billable item : items) {
            total += item.calculateCharge();
        }
        return total;
    }

    private String formatMoney(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, "Billing", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Billing problem", JOptionPane.ERROR_MESSAGE);
    }
}
