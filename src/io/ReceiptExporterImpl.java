package io;

import model.Transaction;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/**
 * Chuong 8 (Luong vao ra): Xuat bien lai giao dich ATM ra file .txt bang
 * BufferedWriter + PrintWriter va doc lai bang BufferedReader.
 */
public class ReceiptExporterImpl implements IReceiptExporter {

    @Override
    public String exportReceipt(Transaction transaction, double remainingBalance) throws IOException {
        File receiptDir = ConfigLoader.getReceiptDir();
        String safeTxnId = transaction.getTransactionId().replaceAll("[^a-zA-Z0-9_-]", "_");
        File receiptFile = new File(receiptDir, "receipt_" + safeTxnId + ".txt");

        // Ghi file bang luong ky tu co bo dem (BufferedWriter + PrintWriter, UTF-8)
        try (PrintWriter pw = new PrintWriter(
                new BufferedWriter(
                        new OutputStreamWriter(
                                new FileOutputStream(receiptFile), StandardCharsets.UTF_8)))) {

            pw.println("==========================================");
            pw.println("            BIEN LAI GIAO DICH ATM        ");
            pw.println("==========================================");
            pw.println("May ATM        : " + ConfigLoader.getAtmId());
            pw.println("Dia diem       : " + ConfigLoader.getAtmLocation());
            pw.println("------------------------------------------");
            pw.println("Ma giao dich   : " + transaction.getTransactionId());
            pw.println("Thoi gian      : " + transaction.getDateTime());
            pw.println("So tai khoan   : " + transaction.getAccountNumber());
            pw.println("Loai giao dich : " + transaction.getTransactionType());
            pw.printf ("So tien        : %,.0f VND%n", transaction.getAmount());
            pw.printf ("So du con lai  : %,.0f VND%n", remainingBalance);
            pw.println("==========================================");
            pw.println("       Cam on quy khach da su dung!       ");
            pw.println("==========================================");
        }

        SystemLogger.logInfo("Da xuat bien lai giao dich " + transaction.getTransactionId()
                + " -> " + receiptFile.getAbsolutePath());

        return receiptFile.getAbsolutePath();
    }

    @Override
    public String readReceipt(String filePath) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(
                        new FileInputStream(filePath), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append(System.lineSeparator());
            }
        }
        return sb.toString();
    }
}
