package dao;

import exception.TransactionFailedException;
import io.ConfigLoader;
import io.SystemLogger;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Chuong 9 (Lap trinh CSDL): Quan ly ket noi MySQL qua JDBC.
 * Tu dong tao CSDL (CREATE DATABASE IF NOT EXISTS) va cac bang + du lieu mau
 * khi chay tren mot may tinh moi.
 */
public class DatabaseManager {
    private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";
    private static boolean driverLoaded = false;

    static class DriverShim implements Driver {
        private final Driver driver;

        DriverShim(Driver d) {
            this.driver = d;
        }

        public boolean acceptsURL(String u) throws SQLException { return driver.acceptsURL(u); }
        public Connection connect(String u, Properties p) throws SQLException { return driver.connect(u, p); }
        public int getMajorVersion() { return driver.getMajorVersion(); }
        public int getMinorVersion() { return driver.getMinorVersion(); }
        public DriverPropertyInfo[] getPropertyInfo(String u, Properties p) throws SQLException {
            return driver.getPropertyInfo(u, p);
        }
        public boolean jdbcCompliant() { return driver.jdbcCompliant(); }
        public Logger getParentLogger() throws SQLFeatureNotSupportedException { return driver.getParentLogger(); }
    }

    public static synchronized void ensureDriverLoaded() throws TransactionFailedException {
        if (driverLoaded) {
            return;
        }
        try {
            Class.forName(MYSQL_DRIVER);
            driverLoaded = true;
        } catch (ClassNotFoundException e) {
            // Du phong: tu tim file jar trong thu muc lib/ neu moi truong chay thieu classpath
            String[] candidatePaths = {
                "lib/mysql-connector-j-9.2.0.jar",
                "ATM-JAVA-main/lib/mysql-connector-j-9.2.0.jar",
                "../lib/mysql-connector-j-9.2.0.jar"
            };
            for (String path : candidatePaths) {
                File jar = new File(path);
                if (jar.exists()) {
                    try {
                        URLClassLoader loader = new URLClassLoader(
                                new URL[] { jar.toURI().toURL() },
                                DatabaseManager.class.getClassLoader());
                        Class<?> clazz = Class.forName(MYSQL_DRIVER, true, loader);
                        Driver d = (Driver) clazz.getDeclaredConstructor().newInstance();
                        DriverManager.registerDriver(new DriverShim(d));
                        driverLoaded = true;
                        return;
                    } catch (Exception ignored) {
                    }
                }
            }
            throw new TransactionFailedException("Khong tim thay MySQL JDBC Driver (" + MYSQL_DRIVER + ")!");
        }
    }

    private static String getServerUrl() {
        return "jdbc:mysql://" + ConfigLoader.getDbHost() + ":" + ConfigLoader.getDbPort()
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }

    private static String getDatabaseUrl() {
        return "jdbc:mysql://" + ConfigLoader.getDbHost() + ":" + ConfigLoader.getDbPort()
                + "/" + ConfigLoader.getDbName()
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }

    public static Connection getConnection() throws TransactionFailedException {
        ensureDriverLoaded();
        try {
            return DriverManager.getConnection(
                    getDatabaseUrl(),
                    ConfigLoader.getDbUser(),
                    ConfigLoader.getDbPassword());
        } catch (SQLException e) {
            SystemLogger.logError("Ket noi MySQL that bai: " + e.getMessage());
            throw new TransactionFailedException("Khong the ket noi den MySQL CSDL '"
                    + ConfigLoader.getDbName() + "': " + e.getMessage());
        }
    }

    /**
     * Tu dong tao Database, 3 bang (accounts, transactions, atm_vault)
     * va chen du lieu mau neu database moi duoc tao tren may khac.
     */
    public static void initDatabase() throws TransactionFailedException {
        ensureDriverLoaded();
        String dbName = ConfigLoader.getDbName();

        // Buoc 1: Ket noi toi MySQL Server de tao Database neu chua ton tai
        try (Connection serverConn = DriverManager.getConnection(
                     getServerUrl(), ConfigLoader.getDbUser(), ConfigLoader.getDbPassword());
             Statement stmt = serverConn.createStatement()) {

            stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + dbName
                    + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            SystemLogger.logInfo("Da kiem tra/khoi tao Database MySQL: " + dbName);

        } catch (SQLException e) {
            SystemLogger.logError("Khong the tao Database " + dbName + ": " + e.getMessage());
            throw new TransactionFailedException("Loi khoi tao Database MySQL (kiem tra MySQL da bat chua va user/pass trong atm.properties): "
                    + e.getMessage());
        }

        // Buoc 2: Ket noi vao Database vua tao de tao cac bang va du lieu mau
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            // Bang accounts (bo sung trang thai the ACTIVE/LOCKED va so lan sai PIN)
            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS accounts ("
                + "account_number VARCHAR(20) PRIMARY KEY,"
                + "account_holder VARCHAR(100) NOT NULL,"
                + "account_type VARCHAR(20) NOT NULL,"
                + "pin VARCHAR(10) NOT NULL,"
                + "balance DOUBLE NOT NULL,"
                + "status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',"
                + "failed_attempts INT NOT NULL DEFAULT 0"
                + ")"
            );
            ensureAccountsSecurityColumns(conn);

            // Bang transactions
            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS transactions ("
                + "transaction_id VARCHAR(50) PRIMARY KEY,"
                + "account_number VARCHAR(20) NOT NULL,"
                + "transaction_type VARCHAR(30) NOT NULL,"
                + "amount DOUBLE NOT NULL,"
                + "date_time VARCHAR(30) NOT NULL,"
                + "FOREIGN KEY (account_number) REFERENCES accounts(account_number) ON DELETE CASCADE"
                + ")"
            );

            // Bang atm_vault (luu tong tien va so luong to tung menh gia)
            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS atm_vault ("
                + "id INT PRIMARY KEY,"
                + "total_cash DOUBLE NOT NULL,"
                + "count_500k INT NOT NULL,"
                + "count_200k INT NOT NULL,"
                + "count_100k INT NOT NULL,"
                + "count_50k INT NOT NULL"
                + ")"
            );

            seedInitialData(conn);
            SystemLogger.logInfo("Khoi tao cac bang va du lieu mau MySQL thanh cong.");

        } catch (SQLException e) {
            SystemLogger.logError("Loi tao bang MySQL: " + e.getMessage());
            throw new TransactionFailedException("Loi tao bang trong CSDL '" + dbName + "': " + e.getMessage());
        }
    }

    private static void ensureAccountsSecurityColumns(Connection conn) throws SQLException {
        if (!columnExists(conn, "accounts", "status")) {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("ALTER TABLE accounts ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'");
            }
        }
        if (!columnExists(conn, "accounts", "failed_attempts")) {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("ALTER TABLE accounts ADD COLUMN failed_attempts INT NOT NULL DEFAULT 0");
            }
        }
    }

    private static boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(conn.getCatalog(), null, tableName, columnName)) {
            return rs.next();
        }
    }

    private static void seedInitialData(Connection conn) throws SQLException {
        // Chen tai khoan mau neu bang accounts dang rong
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM accounts")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String insertSql = "INSERT INTO accounts (account_number, account_holder, account_type, pin, balance, status, failed_attempts) VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0)";
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    Object[][] sampleAccounts = {
                        { "1001", "Nguyen Van A", "CHECKING", "1234", 15000000.0 },
                        { "1002", "Tran Thi B",   "SAVINGS",  "1234", 20000000.0 },
                        { "1003", "Le Hoang C",   "CHECKING", "5678",  8500000.0 },
                        { "1004", "Pham Minh D",  "SAVINGS",  "9999", 12000000.0 }
                    };
                    for (Object[] row : sampleAccounts) {
                        ps.setString(1, (String) row[0]);
                        ps.setString(2, (String) row[1]);
                        ps.setString(3, (String) row[2]);
                        ps.setString(4, (String) row[3]);
                        ps.setDouble(5, (Double) row[4]);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                SystemLogger.logInfo("Da nap 4 tai khoan mau vao bang accounts.");
            }
        }

        // Chen du lieu ket tien ATM mac dinh neu bang atm_vault dang rong
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM atm_vault")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String insertVault = "INSERT INTO atm_vault (id, total_cash, count_500k, count_200k, count_100k, count_50k) VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertVault)) {
                    // 100 to 500k (50tr) + 100 to 200k (20tr) + 100 to 100k (10tr) + 100 to 50k (5tr) = 85,000,000 VND
                    ps.setInt(1, 1);
                    ps.setDouble(2, 85000000.0);
                    ps.setInt(3, 100);
                    ps.setInt(4, 100);
                    ps.setInt(5, 100);
                    ps.setInt(6, 100);
                    ps.executeUpdate();
                }
                SystemLogger.logInfo("Da khoi tao ket tien ATM mac dinh (85,000,000 VND).");
            }
        }
    }
}
