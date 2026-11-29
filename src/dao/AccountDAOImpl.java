package dao;

import exception.AccountNotFoundException;
import exception.InsufficientBalanceException;
import exception.InvalidAmountException;
import exception.InvalidPinException;
import exception.TransactionFailedException;
import io.SystemLogger;
import model.Account;
import model.CheckingAccount;
import model.SavingsAccount;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Chuong 9 (Lap trinh CSDL): Thao tac CRUD va Transaction SQL (commit / rollback)
 * tren bang accounts cua MySQL thong qua JDBC.
 */
public class AccountDAOImpl implements IAccountDAO {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void save(Account account) {
        String sql = "INSERT INTO accounts (account_number, account_holder, account_type, pin, balance) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String type = (account instanceof SavingsAccount) ? "SAVINGS" : "CHECKING";
            ps.setString(1, account.getAccountNumber());
            ps.setString(2, account.getAccountHolder());
            ps.setString(3, type);
            ps.setString(4, account.getPin());
            ps.setDouble(5, account.getBalance());
            ps.executeUpdate();

            SystemLogger.logInfo("Da luu tai khoan moi vao MySQL: " + account.getAccountNumber());
        } catch (Exception e) {
            SystemLogger.logError("Loi luu tai khoan " + account.getAccountNumber() + ": " + e.getMessage());
            throw new RuntimeException("Loi luu tai khoan vao CSDL: " + e.getMessage(), e);
        }
    }

    @Override
    public Account findByAccountNumber(String accountNumber) {
        String sql = "SELECT account_number, account_holder, account_type, pin, balance FROM accounts WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (Exception e) {
            SystemLogger.logError("Loi tim tai khoan " + accountNumber + ": " + e.getMessage());
            throw new RuntimeException("Loi tim kiem tai khoan trong CSDL: " + e.getMessage(), e);
        }
        return null;
    }

    @Override
    public List<Account> findAll() {
        List<Account> accounts = new ArrayList<>();
        String sql = "SELECT account_number, account_holder, account_type, pin, balance FROM accounts ORDER BY account_number";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                accounts.add(mapRow(rs));
            }
        } catch (Exception e) {
            SystemLogger.logError("Loi lay danh sach tai khoan: " + e.getMessage());
            throw new RuntimeException("Loi doc danh sach tai khoan: " + e.getMessage(), e);
        }
        return accounts;
    }

    @Override
    public void update(Account account) {
        String sql = "UPDATE accounts SET account_holder = ?, pin = ?, balance = ? WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, account.getAccountHolder());
            ps.setString(2, account.getPin());
            ps.setDouble(3, account.getBalance());
            ps.setString(4, account.getAccountNumber());
            ps.executeUpdate();

            SystemLogger.logInfo("Cap nhat so du tai khoan " + account.getAccountNumber()
                    + " -> " + String.format("%,.0f VND", account.getBalance()));
        } catch (Exception e) {
            SystemLogger.logError("Loi cap nhat tai khoan " + account.getAccountNumber() + ": " + e.getMessage());
            throw new RuntimeException("Loi cap nhat tai khoan trong CSDL: " + e.getMessage(), e);
        }
    }

    @Override
    public void delete(String accountNumber) {
        String sql = "DELETE FROM accounts WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            ps.executeUpdate();
            SystemLogger.logInfo("Da xoa tai khoan khoi MySQL: " + accountNumber);
        } catch (Exception e) {
            SystemLogger.logError("Loi xoa tai khoan " + accountNumber + ": " + e.getMessage());
            throw new RuntimeException("Loi xoa tai khoan khoi CSDL: " + e.getMessage(), e);
        }
    }

    /**
     * Xac thuc dang nhap ATM bang so tai khoan va ma PIN tu MySQL.
     */
    public Account authenticate(String accountNumber, String pin)
            throws AccountNotFoundException, InvalidPinException, TransactionFailedException {
        String sql = "SELECT account_number, account_holder, account_type, pin, balance FROM accounts WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
                }
                Account acc = mapRow(rs);
                if (!acc.getPin().equals(pin)) {
                    SystemLogger.logError("Nhap sai ma PIN cho tai khoan " + accountNumber);
                    throw new InvalidPinException("Ma PIN khong chinh xac!");
                }
                SystemLogger.logInfo("Dang nhap thanh cong tai khoan: " + accountNumber);
                return acc;
            }
        } catch (SQLException e) {
            throw new TransactionFailedException("Loi xac thuc tai khoan: " + e.getMessage());
        }
    }

    /**
     * Chuyen khoan an toan voi SQL Transaction (setAutoCommit(false) -> commit / rollback).
     * Khoa ban ghi theo thu tu accountNumber nho hon truoc (FOR UPDATE) de tranh Deadlock duoi DB.
     */
    public void transferAtomic(String fromAccNum, String toAccNum, double amount)
            throws InvalidAmountException, AccountNotFoundException,
                   InsufficientBalanceException, TransactionFailedException {

        if (amount <= 0) {
            throw new InvalidAmountException("So tien chuyen khoan phai lon hon 0!");
        }
        if (fromAccNum.equals(toAccNum)) {
            throw new InvalidAmountException("Khong the chuyen khoan cho chinh minh!");
        }

        Connection conn = null;
        try {
            conn = DatabaseManager.getConnection();
            conn.setAutoCommit(false); // Bat dau SQL Transaction

            // Lock Ordering: luon khoa tai khoan co so nho hon truoc de tranh Deadlock
            String firstLock = fromAccNum.compareTo(toAccNum) < 0 ? fromAccNum : toAccNum;
            String secondLock = fromAccNum.compareTo(toAccNum) < 0 ? toAccNum : fromAccNum;

            Account firstAcc = findForUpdate(conn, firstLock);
            Account secondAcc = findForUpdate(conn, secondLock);

            Account fromAcc = firstLock.equals(fromAccNum) ? firstAcc : secondAcc;
            Account toAcc = firstLock.equals(toAccNum) ? firstAcc : secondAcc;

            if (fromAcc == null) {
                throw new AccountNotFoundException("Khong tim thay tai khoan nguon: " + fromAccNum);
            }
            if (toAcc == null) {
                throw new AccountNotFoundException("Khong tim thay tai khoan dich: " + toAccNum);
            }
            if (fromAcc.getBalance() < amount) {
                throw new InsufficientBalanceException("So du tai khoan nguon khong du!");
            }

            // Cap nhat so du 2 tai khoan
            updateBalance(conn, fromAccNum, fromAcc.getBalance() - amount);
            updateBalance(conn, toAccNum, toAcc.getBalance() + amount);

            // Ghi 2 dong lich su giao dich
            String now = LocalDateTime.now().format(TIME_FMT);
            String baseId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            insertTransaction(conn, "TXN-" + baseId + "-OUT", fromAccNum, "TRANSFER_OUT", amount, now);
            insertTransaction(conn, "TXN-" + baseId + "-IN", toAccNum, "TRANSFER_IN", amount, now);

            conn.commit(); // Xac nhan thanh cong ca giao dich
            SystemLogger.logInfo("Chuyen khoan DB thanh cong: " + fromAccNum + " -> " + toAccNum
                    + " | " + String.format("%,.0f VND", amount));

        } catch (AccountNotFoundException | InsufficientBalanceException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            SystemLogger.logError("Rollback chuyen khoan " + fromAccNum + " -> " + toAccNum + ": " + e.getMessage());
            throw new TransactionFailedException("Giao dich chuyen khoan that bai (da rollback): " + e.getMessage());
        } finally {
            closeQuietly(conn);
        }
    }

    private Account findForUpdate(Connection conn, String accountNumber) throws SQLException {
        String sql = "SELECT account_number, account_holder, account_type, pin, balance "
                   + "FROM accounts WHERE account_number = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    private void updateBalance(Connection conn, String accountNumber, double newBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = ? WHERE account_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, newBalance);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
        }
    }

    private void insertTransaction(Connection conn, String txnId, String accNum, String type,
                                   double amount, String dateTime) throws SQLException {
        String sql = "INSERT INTO transactions (transaction_id, account_number, transaction_type, amount, date_time) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, txnId);
            ps.setString(2, accNum);
            ps.setString(3, type);
            ps.setDouble(4, amount);
            ps.setString(5, dateTime);
            ps.executeUpdate();
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        String accNum = rs.getString("account_number");
        String holder = rs.getString("account_holder");
        String type = rs.getString("account_type");
        String pin = rs.getString("pin");
        double balance = rs.getDouble("balance");

        // Da hinh (Chuong 1-3): tra ve dung lop con CheckingAccount hoac SavingsAccount
        if ("SAVINGS".equalsIgnoreCase(type)) {
            return new SavingsAccount(accNum, holder, balance, pin);
        }
        return new CheckingAccount(accNum, holder, balance, pin);
    }
}
