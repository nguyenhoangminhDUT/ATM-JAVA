package io;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Chuong 8 (Luong vao ra): Doc cau hinh may ATM va thong tin ket noi MySQL
 * tu file atm.properties su dung FileInputStream + Properties.
 */
public class ConfigLoader {
    private static final String CONFIG_FILE_NAME = "atm.properties";
    private static Properties properties;
    private static File projectBaseDir;

    static {
        loadConfig();
    }

    private static File resolveBaseDir() {
        File cwdConfig = new File(CONFIG_FILE_NAME);
        if (cwdConfig.exists()) {
            return new File(".").getAbsoluteFile().getParentFile();
        }
        File subDir = new File("ATM-JAVA-main");
        if (subDir.exists() && subDir.isDirectory()) {
            return subDir.getAbsoluteFile();
        }
        return new File(".").getAbsoluteFile().getParentFile();
    }

    public static synchronized void loadConfig() {
        properties = new Properties();
        projectBaseDir = resolveBaseDir();
        File configFile = new File(projectBaseDir, CONFIG_FILE_NAME);

        if (!configFile.exists()) {
            // Neu chay tren may khac chua co file cau hinh -> tu dong tao file mac dinh
            setDefaultProperties(properties);
            try (FileOutputStream fos = new FileOutputStream(configFile)) {
                properties.store(fos, "Cau hinh he thong ATM & MySQL mac dinh");
            } catch (IOException e) {
                System.err.println("Khong the tao file cau hinh mac dinh: " + e.getMessage());
            }
            return;
        }

        // Doc cau hinh bang luong byte FileInputStream (Chuong 8)
        try (FileInputStream fis = new FileInputStream(configFile)) {
            properties.load(fis);
        } catch (IOException e) {
            System.err.println("Loi doc file atm.properties, su dung gia tri mac dinh: " + e.getMessage());
            setDefaultProperties(properties);
        }
    }

    private static void setDefaultProperties(Properties props) {
        props.setProperty("atm.id", "ATM-01");
        props.setProperty("atm.location", "Da Nang - Chi nhanh Trung tam");
        props.setProperty("atm.max.withdraw", "10000000");
        props.setProperty("atm.receipt.dir", "receipts");
        props.setProperty("atm.log.file", "logs/system.log");
        props.setProperty("db.host", "127.0.0.1");
        props.setProperty("db.port", "3306");
        props.setProperty("db.name", "atm_db");
        props.setProperty("db.user", "root");
        props.setProperty("db.password", "root");
    }

    public static String get(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue).trim();
    }

    public static String getAtmId() {
        return get("atm.id", "ATM-01");
    }

    public static String getAtmLocation() {
        return get("atm.location", "Da Nang");
    }

    public static double getMaxWithdraw() {
        try {
            return Double.parseDouble(get("atm.max.withdraw", "10000000"));
        } catch (NumberFormatException e) {
            return 10000000;
        }
    }

    public static File getReceiptDir() {
        File dir = new File(projectBaseDir, get("atm.receipt.dir", "receipts"));
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File getLogFile() {
        File logFile = new File(projectBaseDir, get("atm.log.file", "logs/system.log"));
        File parent = logFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        return logFile;
    }

    public static String getDbHost() {
        return get("db.host", "127.0.0.1");
    }

    public static String getDbPort() {
        return get("db.port", "3306");
    }

    public static String getDbName() {
        return get("db.name", "atm_db");
    }

    public static String getDbUser() {
        return get("db.user", "root");
    }

    public static String getDbPassword() {
        return get("db.password", "root");
    }
}
