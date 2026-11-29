package dao;

import exception.TransactionFailedException;
import io.SystemLogger;
import model.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuong 9 (JDBC): Luu va truy van lich su giao dich trong bang transactions (MySQL).
 */
public class TransactionDAOImpl implements ITransactionDAO {

    @Override
    public void save(Transaction transaction) throws TransactionFailedException {
        String sql = "INSERT INTO transactions (transaction_id, account_number, transaction_type, amount, date_time) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, transaction.getTransactionId());
            ps.setString(2, transaction.getAccountNumber());
            ps.setString(3, transaction.getTransactionType());
            ps.setDouble(4, transaction.getAmount());
            ps.setString(5, transaction.getDateTime());
            ps.executeUpdate();

            SystemLogger.logInfo("Luu giao dich vao DB: " + transaction.getTransactionId()
                    + " | " + transaction.getTransactionType() + " | " + transaction.getAmount());

        } catch (SQLException e) {
            SystemLogger.logError("Loi luu giao dich " + transaction.getTransactionId() + ": " + e.getMessage());
            throw new TransactionFailedException("Khong the luu lich su giao dich: " + e.getMessage());
        }
    }

    @Override
    public List<Transaction> findByAccountNumber(String accountNumber) throws TransactionFailedException {
        List<Transaction> list = new ArrayList<>();
        String sql = "SELECT transaction_id, account_number, transaction_type, amount, date_time "
                   + "FROM transactions WHERE account_number = ? ORDER BY date_time DESC";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            SystemLogger.logError("Loi truy van lich su giao dich cho STK " + accountNumber + ": " + e.getMessage());
            throw new TransactionFailedException("Khong the doc lich su giao dich: " + e.getMessage());
        }
        return list;
    }

    @Override
    public List<Transaction> findAll() throws TransactionFailedException {
        List<Transaction> list = new ArrayList<>();
        String sql = "SELECT transaction_id, account_number, transaction_type, amount, date_time "
                   + "FROM transactions ORDER BY date_time DESC";

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            SystemLogger.logError("Loi truy van toan bo giao dich: " + e.getMessage());
            throw new TransactionFailedException("Khong the doc danh sach giao dich: " + e.getMessage());
        }
        return list;
    }

    private Transaction mapRow(ResultSet rs) throws SQLException {
        return new Transaction(
                rs.getString("transaction_id"),
                rs.getString("account_number"),
                rs.getString("transaction_type"),
                rs.getDouble("amount"),
                rs.getString("date_time")
        );
    }
}
