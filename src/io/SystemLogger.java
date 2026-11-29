package io;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Chuong 7 (Synchronized) & Chuong 8 (Luong ghi file):
 * Ghi nhat ky he thong (system.log) an toan khi nhieu luong truy cap cung luc.
 */
public class SystemLogger {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void logInfo(String message) {
        log("INFO", message);
    }

    public static void logError(String message) {
        log("ERROR", message);
    }

    // Tu khoa synchronized dam bao nhieu Thread cung ghi log khong bi de len nhau
    public static synchronized void log(String level, String message) {
        File logFile = ConfigLoader.getLogFile();
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String threadName = Thread.currentThread().getName();
        String line = String.format("[%s] [%s] [%s] %s", timestamp, level, threadName, message);

        try (PrintWriter pw = new PrintWriter(
                new BufferedWriter(
                        new OutputStreamWriter(
                                new FileOutputStream(logFile, true), StandardCharsets.UTF_8)))) {
            pw.println(line);
        } catch (IOException e) {
            System.err.println("Loi ghi log ra file: " + e.getMessage());
        }
    }
}
