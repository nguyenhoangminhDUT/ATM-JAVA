package dao;

import exception.TransactionFailedException;
import model.Transaction;
import java.util.List;

/**
 * Chuong 4 (Interface) & Chuong 9 (JDBC):
 * Giao dien truy xuat lich su giao dich tu MySQL.
 */
public interface ITransactionDAO {

    void save(Transaction transaction) throws TransactionFailedException;

    List<Transaction> findByAccountNumber(String accountNumber) throws TransactionFailedException;

    List<Transaction> findAll() throws TransactionFailedException;
}
