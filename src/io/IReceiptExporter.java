package io;

import model.Transaction;
import java.io.IOException;

/**
 * Chuong 4 (Interface) & Chuong 8 (I/O Streams):
 * Dinh nghia chuc nang xuat va doc bien lai giao dich ra file .txt.
 */
public interface IReceiptExporter {

    String exportReceipt(Transaction transaction, double remainingBalance) throws IOException;

    String readReceipt(String filePath) throws IOException;
}
