import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.Vector;
import java.io.InputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class TravelAgencyDB extends JFrame {
    private static String DB_URL;
    private static String USER;
    private static String PASS;
    static {
        Properties prop = new Properties();
        // Διαβάζουμε το αρχείο απευθείας από το src (classpath)
        try (InputStream input = TravelAgencyDB.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input == null) {
                System.err.println("Δεν βρέθηκε το config.properties στο src!");
            } else {
                prop.load(input);
                DB_URL = prop.getProperty("db.url");
                USER = prop.getProperty("db.user");
                PASS = prop.getProperty("db.password");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private final JComboBox<String> tableList;
    private final JTable dataTable;
    private final DefaultTableModel tableModel;
    private Connection conn;
    private String currentTableName;
    public TravelAgencyDB() {
        setTitle("Διαχείριση Βάσης Δεδομένων Ταξιδιωτικού Γραφείου");
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        //Top Button
        JPanel topPanel = new JPanel();
        topPanel.add(new JLabel("Επιλογή Πίνακα:"));
        tableList = new JComboBox<>();
        tableList.addActionListener(e -> loadTableData((String) tableList.getSelectedItem()));
        topPanel.add(tableList);
        //Data tables
        tableModel = new DefaultTableModel();
        dataTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(dataTable);
        //Bottom Buttons
        JPanel bottomPanel = new JPanel();
        JButton btnAdd = new JButton("Προσθήκη Εγγραφής");
        JButton btnUpdate = new JButton("Επεξεργασία");
        JButton btnDelete = new JButton("Διαγραφή Εγγραφής");
        JButton btnAssign = new JButton("Ανάθεση Οχήματος σε Ταξίδι");
        JButton btnFindStay = new JButton("Εύρεση Διαθέσιμου Καταλύματος");
        JButton btnBookStay = new JButton("Κράτηση Διαμονής");
        btnAdd.addActionListener(e -> Insert_Update_Record(true));
        btnUpdate.addActionListener(e -> Insert_Update_Record(false));
        btnDelete.addActionListener(e -> deleteRecord());
        btnAssign.addActionListener(e -> AssignVehicle());
        btnFindStay.addActionListener(e -> FindAvailableStay());
        btnBookStay.addActionListener(e -> BookStay());
        bottomPanel.add(btnAdd);
        bottomPanel.add(btnUpdate);
        bottomPanel.add(btnDelete);
        bottomPanel.add(btnAssign);
        bottomPanel.add(btnFindStay);
        bottomPanel.add(btnBookStay);
        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
        connectAndFindTables();
    }
    //Connect SQL
    private void connectAndFindTables() {
        try {
            conn = DriverManager.getConnection(DB_URL, USER, PASS);
            DatabaseMetaData meta = conn.getMetaData();
            ResultSet rs = meta.getTables("travel_agency", null, "%", new String[]{"TABLE"});
            while (rs.next()) {
                tableList.addItem(rs.getString("TABLE_NAME"));
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Σφάλμα Σύνδεσης: " + e.getMessage());
            e.printStackTrace();
        }
    }
    //Load tables
    private void loadTableData(String tableName) {
        if (tableName == null) return;
        currentTableName = tableName;
        tableModel.setRowCount(0);
        tableModel.setColumnCount(0);
        try {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery("SELECT * FROM " + tableName);
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            Vector<String> columns = new Vector<>();
            for (int i = 1; i <= columnCount; i++) {
                columns.add(metaData.getColumnName(i));
            }
            tableModel.setColumnIdentifiers(columns);
            while (rs.next()) {
                Vector<Object> row = new Vector<>();
                for (int i = 1; i <= columnCount; i++) {
                    row.add(rs.getObject(i));
                }
                tableModel.addRow(row);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Σφάλμα Φόρτωσης: " + e.getMessage());
        }
    }
    // Delete
    private void deleteRecord() {
        int selectedRow = dataTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Παρακαλώ επιλέξτε μια γραμμή.");
            return;
        }
        String pkColumnName = dataTable.getColumnName(0);
        Object pkValue = dataTable.getValueAt(selectedRow, 0);
        int confirm = JOptionPane.showConfirmDialog(this, "Διαγραφή εγγραφής με " + pkColumnName + " = " + pkValue + ";");
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                String sql = "DELETE FROM " + currentTableName + " WHERE " + pkColumnName + " = ?";
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setObject(1, pkValue);
                pstmt.executeUpdate();
                loadTableData(currentTableName);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Σφάλμα Διαγραφής: " + e.getMessage());
            }
        }
    }
    //Insert and Update
    private void Insert_Update_Record(boolean isInsert) {
        if (currentTableName == null) return;
        int selectedRow = -1;
        if (!isInsert) {
            selectedRow = dataTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(this, "Επιλέξτε μια γραμμή.");
                return;
            }
        }
        JPanel inputPanel = new JPanel(new GridLayout(0, 2, 10, 10));
        int colCount = dataTable.getColumnCount();
        JComponent[] inputs = new JComponent[colCount];
        for (int i = 0; i < colCount; i++) {
            String colName = dataTable.getColumnName(i);
            inputPanel.add(new JLabel(colName));
            JComponent comp = getEnumTypes(colName);
            if (!isInsert) {
                Object val = dataTable.getValueAt(selectedRow, i);
                String strVal = (val != null) ? val.toString() : "";

                if (comp instanceof JTextField) {
                    ((JTextField) comp).setText(strVal);
                    if (i == 0) {
                        ((JTextField) comp).setEditable(false);
                        comp.setBackground(Color.LIGHT_GRAY);
                    }
                } else if (comp instanceof JComboBox<?> combo) {
                    for (int k = 0; k < combo.getItemCount(); k++) {
                        String item = combo.getItemAt(k).toString();
                        if (item.startsWith(strVal + " ") || item.equals(strVal)) {
                            combo.setSelectedIndex(k);
                            break;
                        }
                    }
                }
            } else {
                if (i == 0 && comp instanceof JTextField) {
                    comp.setToolTipText("Αφήστε κενό αν είναι Auto Increment");
                }
            }
            inputs[i] = comp;
            inputPanel.add(comp);
        }
        JOptionPane optionPane = new JOptionPane(inputPanel, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        JDialog dialog = optionPane.createDialog((isInsert ? "Εισαγωγή: " : "Επεξεργασία: ") + currentTableName);
        dialog.setResizable(true);
        dialog.setVisible(true);
        Object selectedValue = optionPane.getValue();
        if (selectedValue != null && (int) selectedValue == JOptionPane.OK_OPTION) {
            saveRecord(isInsert, colCount, inputs, selectedRow);
        }
    }
    //Save to DB
    private void saveRecord(boolean isInsert, int colCount, JComponent[] inputs, int selectedRow) {
        try {
            StringBuilder sql;
            if (isInsert) {
                sql = new StringBuilder("INSERT INTO " + currentTableName + " VALUES (");
                for (int i = 0; i < colCount; i++) sql.append(i == 0 ? "?" : ", ?");
                sql.append(")");
            } else {
                sql = new StringBuilder("UPDATE " + currentTableName + " SET ");
                for (int i = 1; i < colCount; i++) {
                    sql.append(dataTable.getColumnName(i)).append(" = ?");
                    if (i < colCount - 1) sql.append(", ");
                }
                sql.append(" WHERE ").append(dataTable.getColumnName(0)).append(" = ?");
            }
            PreparedStatement pstmt = conn.prepareStatement(sql.toString());
            int paramIndex = 1;
            int startLoop = isInsert ? 0 : 1;
            for (int i = startLoop; i < colCount; i++) {
                String valueToSave = null;
                if (inputs[i] instanceof JTextField) {
                    valueToSave = ((JTextField) inputs[i]).getText().trim();
                } else if (inputs[i] instanceof JComboBox) {
                    Object selected = ((JComboBox<?>) inputs[i]).getSelectedItem();
                    if (selected != null) {
                        String s = selected.toString();
                        if (s.contains(" - ")) {
                            valueToSave = s.split(" - ")[0];
                        } else {
                            valueToSave = s;
                        }
                    }
                }
                if (valueToSave == null || valueToSave.isEmpty()) {
                    pstmt.setObject(paramIndex++, null);
                } else {
                    pstmt.setObject(paramIndex++, valueToSave);
                }
            }
            if (!isInsert) {
                pstmt.setObject(paramIndex, dataTable.getValueAt(selectedRow, 0));
            }
            pstmt.executeUpdate();
            loadTableData(currentTableName);
            JOptionPane.showMessageDialog(this, isInsert ? "Επιτυχής Προσθήκη!" : "Επιτυχής Ενημέρωση!");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Σφάλμα: " + e.getMessage());
        }
    }
    //Menu/Lists
    private JComponent getEnumTypes(String colName) {
        String lowerCol = colName.toLowerCase();
        switch (lowerCol) {
            case "tr_status" -> {
                return new JComboBox<>(new String[]{"PLANNED", "CONFIRMED", "ACTIVE", "COMPLETED", "CANCELLED"});
            }
            case "vhl_type" -> {
                return new JComboBox<>(new String[]{"BUS", "MINI-BUS", "VAN", "CAR"});
            }
            case "vhl_status" -> {
                return new JComboBox<>(new String[]{"AVAILABLE", "IN-USE", "MAINTENANCE"});
            }
            case "res_status" -> {
                return new JComboBox<>(new String[]{"PENDING", "CONFIRMED", "PAID", "CANCELLED"});
            }
            case "stay_type" -> {
                return new JComboBox<>(new String[]{"HOTEL", "MOTEL", "RESORT", "APARTMENT", "ROOMS"});
            }
        }
        String targetTable = null;
        String targetID = null;
        String targetShow = null;
        if (lowerCol.endsWith("br_code") && !currentTableName.equals("branch")) {
            targetTable = "branch"; targetID = "br_code"; targetShow = "br_city";
        }
        else if (lowerCol.endsWith("dst_id") && !currentTableName.equals("destination")) {
            targetTable = "destination"; targetID = "dst_id"; targetShow = "dst_name";
        }
        else if (lowerCol.endsWith("gui_at") && !currentTableName.equals("guide")) {
            targetTable = "guide JOIN worker ON guide.gui_AT = worker.wrk_AT";
            targetID = "guide.gui_AT";
            targetShow = "worker.wrk_lname";
        }
        else if (lowerCol.endsWith("drv_at") && !currentTableName.equals("driver")) {
            targetTable = "driver JOIN worker ON driver.drv_AT = worker.wrk_AT";
            targetID = "driver.drv_AT";
            targetShow = "worker.wrk_lname";
        }
        else if (lowerCol.endsWith("cust_id") && !currentTableName.equals("customer")) {
            targetTable = "customer"; targetID = "cust_id"; targetShow = "cust_lname";
        }
        else if (lowerCol.endsWith("tr_id") && !currentTableName.equals("trip")) {
            targetTable = "trip"; targetID = "tr_id"; targetShow = "tr_departure";
        }
        else if (lowerCol.endsWith("stay_id") && !currentTableName.equals("stay")) {
            targetTable = "stay"; targetID = "stay_id"; targetShow = "stay_name";
        }
        if (targetTable != null) {
            JComboBox<String> combo = new JComboBox<>();
            try {
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("SELECT " + targetID + ", " + targetShow + " FROM " + targetTable);
                while (rs.next()) {
                    combo.addItem(rs.getString(1) + " - " + rs.getString(2));
                }
            } catch (SQLException e) { e.printStackTrace(); }
            return combo;
        }
        return new JTextField();
    }
    //AssignVehicle Procedure Bonus
    private void AssignVehicle() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 10, 10));
        JComboBox<String> comboTrips = new JComboBox<>();
        panel.add(new JLabel("Επιλογή Ταξιδιού:"));
        panel.add(comboTrips);
        JComboBox<String> comboVehicles = new JComboBox<>();
        panel.add(new JLabel("Κατάλληλα Οχήματα:"));
        panel.add(comboVehicles);
        JTextField txtKm = new JTextField();
        panel.add(new JLabel("Τρέχουσα Ένδειξη Χιλιομέτρων:"));
        panel.add(txtKm);
        try {
            Statement stmt = conn.createStatement();
            ResultSet rsTrip = stmt.executeQuery("SELECT tr_id, tr_departure, tr_maxseats FROM trip WHERE tr_status = 'PLANNED' || 'CONFIRMED'");
            while (rsTrip.next()) {
                comboTrips.addItem(rsTrip.getString("tr_id") + " - " + rsTrip.getString("tr_departure") + " (Seats: " + rsTrip.getString("tr_maxseats") + ")");
            }
            rsTrip.close();
            stmt.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        comboTrips.addActionListener(e -> {
            comboVehicles.removeAllItems();
            String selectedTrip = (String) comboTrips.getSelectedItem();
            if (selectedTrip == null) return;
            try {
                String seatsPart = selectedTrip.substring(selectedTrip.indexOf("Seats: ") + 7, selectedTrip.indexOf(")"));
                int requiredSeats = Integer.parseInt(seatsPart);
                String query = "SELECT vhl_id, vhl_plate, vhl_brand, vhl_seatnum FROM vehicle " + "WHERE vhl_status = 'AVAILABLE' AND vhl_seatnum >= ?";
                PreparedStatement pstmt = conn.prepareStatement(query);
                pstmt.setInt(1, requiredSeats);
                ResultSet rsVhl = pstmt.executeQuery();
                while (rsVhl.next()) {
                    comboVehicles.addItem(rsVhl.getString("vhl_id") + " - " + rsVhl.getString("vhl_plate") +
                            " (" + rsVhl.getString("vhl_brand") + ", Seats: " + rsVhl.getInt("vhl_seatnum") + ")");
                }
                rsVhl.close();
                pstmt.close();
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
        if (comboTrips.getItemCount() > 0) {
            comboTrips.setSelectedIndex(0);
        }
        int result = JOptionPane.showConfirmDialog(this, panel, "Ανάθεση Οχήματος", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                String selectedTrip = (String) comboTrips.getSelectedItem();
                String selectedVehicle = (String) comboVehicles.getSelectedItem();
                String kmStr = txtKm.getText().trim();
                if (selectedTrip == null || selectedVehicle == null || kmStr.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Δεν βρέθηκε κατάλληλο όχημα ή λείπουν στοιχεία!");
                    return;
                }
                int tripID = Integer.parseInt(selectedTrip.split(" - ")[0]);
                int vehicleID = Integer.parseInt(selectedVehicle.split(" - ")[0]);
                int currentKm = Integer.parseInt(kmStr);
                CallableStatement cs = conn.prepareCall("{call AssignVehicle(?, ?, ?)}");
                cs.setInt(1, tripID);
                cs.setInt(2, vehicleID);
                cs.setInt(3, currentKm);
                ResultSet rs = cs.executeQuery();
                if (rs.next()) {
                    JOptionPane.showMessageDialog(this, "Μήνυμα Βάσης:\n" + rs.getString("Result"));
                }
                rs.close();
                cs.close();
                loadTableData(currentTableName);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Σφάλμα: " + e.getMessage());
            }
        }
    }
    //FindAvailableStay Procedure
    private void FindAvailableStay() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 10, 10));
        JComboBox<String> comboDest = new JComboBox<>();
        panel.add(new JLabel("Προορισμός:"));
        panel.add(comboDest);
        JTextField txtCheckIn = new JTextField("2024-06-01 14:00:00");
        panel.add(new JLabel("Check-In (YYYY-MM-DD HH:MM:SS):"));
        panel.add(txtCheckIn);
        JTextField txtCheckOut = new JTextField("2024-06-10 11:00:00");
        panel.add(new JLabel("Check-Out (YYYY-MM-DD HH:MM:SS):"));
        panel.add(txtCheckOut);
        JTextField txtRooms = new JTextField("1");
        panel.add(new JLabel("Απαιτούμενα Δωμάτια:"));
        panel.add(txtRooms);
        try {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery("SELECT dst_id, dst_name FROM destination");
            while (rs.next()) {
                comboDest.addItem(rs.getString("dst_id") + " - " + rs.getString("dst_name"));
            }
            rs.close();
            stmt.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        int result = JOptionPane.showConfirmDialog(this, panel, "Αναζήτηση Διαμονής", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                String selectedDest = (String) comboDest.getSelectedItem();
                if (selectedDest == null) return;
                int destID = Integer.parseInt(selectedDest.split(" - ")[0]);
                String checkIn = txtCheckIn.getText().trim();
                String checkOut = txtCheckOut.getText().trim();
                int rooms = Integer.parseInt(txtRooms.getText().trim());
                CallableStatement cs = conn.prepareCall("{call FindAvailableStay(?, ?, ?, ?, ?)}");
                cs.setInt(1, destID);
                cs.setString(2, checkIn);
                cs.setString(3, checkOut);
                cs.setInt(4, rooms);
                cs.registerOutParameter(5, java.sql.Types.INTEGER);
                boolean hasResults = cs.execute();
                while (!hasResults && cs.getUpdateCount() != -1) {
                    hasResults = cs.getMoreResults();
                }
                if (hasResults) {
                    ResultSet rs = cs.getResultSet();
                    DefaultTableModel resultModel = new DefaultTableModel();
                    ResultSetMetaData metaData = rs.getMetaData();
                    int colCount = metaData.getColumnCount();
                    Vector<String> columns = new Vector<>();
                    for (int i = 1; i <= colCount; i++) {
                        columns.add(metaData.getColumnLabel(i));
                    }
                    resultModel.setColumnIdentifiers(columns);
                    while (rs.next()) {
                        Vector<Object> row = new Vector<>();
                        for (int i = 1; i <= colCount; i++) {
                            row.add(rs.getObject(i));
                        }
                        resultModel.addRow(row);
                    }
                    rs.close();
                    cs.getMoreResults();
                    int bestStayId = cs.getInt(5);
                    JPanel resultPanel = new JPanel(new BorderLayout(10, 10));
                    JLabel lblBest = new JLabel();
                    lblBest.setFont(new Font("Arial", Font.BOLD, 14));
                    lblBest.setForeground(new Color(0, 102, 0));
                    if (bestStayId > 0) {
                        lblBest.setText("Η Βάση Δεδομένων προτείνει το κατάλυμα με ID: " + bestStayId);
                    } else {
                        lblBest.setText("Δεν βρέθηκε συγκεκριμένη πρόταση.");
                    }
                    resultPanel.add(lblBest, BorderLayout.NORTH);
                    resultPanel.add(new JScrollPane(new JTable(resultModel)), BorderLayout.CENTER);
                    resultPanel.setPreferredSize(new Dimension(800, 500));
                    JOptionPane.showMessageDialog(this, resultPanel, "Διαθέσιμα Καταλύματα", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this, "Δεν βρέθηκαν διαθέσιμα καταλύματα.");
                }
                cs.close();
            }   catch (SQLException e) {
                    e.printStackTrace();
                    JOptionPane.showMessageDialog(this, "Σφάλμα SQL: " + e.getMessage());
            }
        }
    }
    //BookStay Procedure
    private void BookStay() {
        JComboBox<String> comboTrips = new JComboBox<>();
        try {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery("SELECT tr_id, tr_departure FROM trip WHERE tr_status = 'PLANNED'");
            while (rs.next()) {
                comboTrips.addItem(rs.getString("tr_id") + " - " + rs.getString("tr_departure"));
            }
            rs.close();
            stmt.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        Object[] message = {"Επιλέξτε Ταξίδι για Κράτηση:", comboTrips};
        int option = JOptionPane.showConfirmDialog(this, message, "Κράτηση Διαμονής (BookStay)", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try {
                String selectedTrip = (String) comboTrips.getSelectedItem();
                if (selectedTrip == null) return;
                int tripID = Integer.parseInt(selectedTrip.split(" - ")[0]);
                CallableStatement cs = conn.prepareCall("{call BookStay(?)}");
                cs.setInt(1, tripID);
                boolean hasResults = cs.execute();
                while (!hasResults && cs.getUpdateCount() != -1) {
                    hasResults = cs.getMoreResults();
                }
                JPanel resultsPanel = new JPanel();
                resultsPanel.setLayout(new BoxLayout(resultsPanel, BoxLayout.Y_AXIS));
                boolean foundSomething = false;
                while (hasResults) {
                    ResultSet rs = cs.getResultSet();
                    foundSomething = true;
                    DefaultTableModel model = new DefaultTableModel();
                    ResultSetMetaData meta = rs.getMetaData();
                    int colCount = meta.getColumnCount();
                    Vector<String> colNames = new Vector<>();
                    for (int i = 1; i <= colCount; i++) colNames.add(meta.getColumnLabel(i));
                    model.setColumnIdentifiers(colNames);
                    while (rs.next()) {
                        Vector<Object> row = new Vector<>();
                        for (int i = 1; i <= colCount; i++) row.add(rs.getObject(i));
                        model.addRow(row);
                    }
                    rs.close();
                    if (colCount == 1 && (colNames.getFirst().equals("Αποτέλεσμα Διαδικασίας") || colNames.getFirst().equals("Error"))) {
                        String errorMsg = (String) model.getValueAt(0, 0);
                        JOptionPane.showMessageDialog(this, errorMsg, "Αποτυχία Κράτησης", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    JTable table = new JTable(model);
                    JScrollPane scroll = new JScrollPane(table);
                    scroll.setPreferredSize(new Dimension(600, 150));
                    if (colNames.contains("Συνολικό Κόστος Διαμονής Ολόκληρου Ταξιδιού")) {
                        resultsPanel.add(new JLabel("--- ΣΥΝΟΛΙΚΟ ΚΟΣΤΟΣ ---"));
                        scroll.setPreferredSize(new Dimension(600, 50));
                    } else {
                        resultsPanel.add(new JLabel("--- ΛΙΣΤΑ ΚΡΑΤΗΣΕΩΝ ---"));
                    }
                    resultsPanel.add(scroll);
                    resultsPanel.add(Box.createVerticalStrut(10));
                    hasResults = cs.getMoreResults();
                }
                if (foundSomething) {
                    JOptionPane.showMessageDialog(this, resultsPanel, "Αποτελέσματα Κράτησης", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this, "Η διαδικασία ολοκληρώθηκε χωρίς αποτελέσματα.");
                }
                cs.close();
                loadTableData(currentTableName);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Σφάλμα SQL: " + e.getMessage());
            }
        }
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TravelAgencyDB().setVisible(true));
    }
}