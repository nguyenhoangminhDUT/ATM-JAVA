package dao;

import exception.AccountNotFoundException;
import exception.CardLockedException;
import exception.ConcurrencyLockException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.InvalidAmountException;
import exception.InvalidPinException;
import exception.TransactionFailedException;
import io.SystemLogger;
import model.Account;
import model.AtmVault;
import model.CheckingAccount;
import model.DispenseResult;
import model.SavingsAccount;
import model.Transaction;
import service.ATMService;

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
 * Chuong 9 (Lap trinh CSDL): Thao tac CRUD, Quan ly the & ma PIN,
 * va Transaction SQL (commit / rollback) tren bang accounts cua MySQL.
 */
public class AccountDAOImpl implements IAccountDAO {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_PIN_ATTEMPTS = 3;

    @Override
    public void save(Account account) {
        String sql = "INSERT INTO accounts (account_number, account_holder, account_type, pin, balance, status, failed_attempts) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String type = (account instanceof SavingsAccount) ? "SAVINGS" : "CHECKING";
            String status = account.isLocked() ? "LOCKED" : "ACTIVE";
            ps.setString(1, account.getAccountNumber());
            ps.setString(2, account.getAccountHolder());
            ps.setString(3, type);
            ps.setString(4, account.getPin());
            ps.setDouble(5, account.getBalance());
            ps.setString(6, status);
            ps.setInt(7, account.getFailedAttempts());
            ps.executeUpdate();

            SystemLogger.logInfo("Da luu tai khoan/the moi vao MySQL: " + account.getAccountNumber());
        } catch (Exception e) {
            SystemLogger.logError("Loi luu tai khoan " + account.getAccountNumber() + ": " + e.getMessage());
            throw new RuntimeException("Loi luu tai khoan vao CSDL: " + e.getMessage(), e);
        }
    }

    /**
     * Mo the / tao tai khoan moi tu giao dien Quan tri (kiem tra trung so tai khoan va dinh dang PIN).
     */
    public void createAccount(Account account) throws InvalidPinException, InvalidAmountException, TransactionFailedException {
        if (account.getAccountNumber() == null || account.getAccountNumber().trim().isEmpty()) {
            throw new TransactionFailedException("So tai khoan khong duoc de trong!");
        }
        if (account.getAccountHolder() == null || account.getAccountHolder().trim().isEmpty()) {
            throw new TransactionFailedException("Ten chu tai khoan khong duoc de trong!");
        }
        if (account.getPin() == null || !account.getPin().matches("\\d{4,6}")) {
            throw new InvalidPinException("Ma PIN phai gom 4 den 6 chu so!");
        }
        if (account.getBalance() < 0) {
            throw new InvalidAmountException("So du ban dau khong duoc am!");
        }
        if (findByAccountNumber(account.getAccountNumber().trim()) != null) {
            throw new TransactionFailedException("So tai khoan '" + account.getAccountNumber() + "' da ton tai!");
        }
        save(account);
    }

    @Override
    public Account findByAccountNumber(String accountNumber) {
        String sql = "SELECT account_number, account_holder, account_type, pin, balance, status, failed_attempts "
                   + "FROM accounts WHERE account_number = ?";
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
        String sql = "SELECT account_number, account_holder, account_type, pin, balance, status, failed_attempts "
                   + "FROM accounts ORDER BY account_number";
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
        String sql = "UPDATE accounts SET account_holder = ?, pin = ?, balance = ?, status = ?, failed_attempts = ? "
                   + "WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, account.getAccountHolder());
            ps.setString(2, account.getPin());
            ps.setDouble(3, account.getBalance());
            ps.setString(4, account.isLocked() ? "LOCKED" : "ACTIVE");
            ps.setInt(5, account.getFailedAttempts());
            ps.setString(6, account.getAccountNumber());
            ps.executeUpdate();

            SystemLogger.logInfo("Cap nhat tai khoan " + account.getAccountNumber()
                    + " -> So du: " + String.format("%,.0f VND", account.getBalance()));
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
            SystemLogger.logInfo("Da xoa tai khoan/the khoi MySQL: " + accountNumber);
        } catch (Exception e) {
            SystemLogger.logError("Loi xoa tai khoan " + accountNumber + ": " + e.getMessage());
            throw new RuntimeException("Loi xoa tai khoan khoi CSDL: " + e.getMessage(), e);
        }
    }

    /**
     * Xac thuc dang nhap ATM: kiem tra trang thai khoa the, kiem tra ma PIN,
     * tu dong khoa the neu nhap sai 3 lan lien tiep.
     */
    public Account authenticate(String accountNumber, String pin)
            throws AccountNotFoundException, InvalidPinException,
                   CardLockedException, TransactionFailedException {

        String sql = "SELECT account_number, account_holder, account_type, pin, balance, status, failed_attempts "
                   + "FROM accounts WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
                }
                Account acc = mapRow(rs);
                if (acc.isLocked()) {
                    SystemLogger.logError("Tu choi dang nhap vi the dang bi khoa: " + accountNumber);
                    throw new CardLockedException("The ATM cua tai khoan " + accountNumber
                            + " dang bi khoa! Vui long lien he Quan tri vien de mo khoa.");
                }

                if (!acc.getPin().equals(pin)) {
                    int attempts = acc.incrementFailedAttempts();
                    boolean lockNow = attempts >= MAX_PIN_ATTEMPTS;
                    updateSecurityState(conn, accountNumber, lockNow ? "LOCKED" : "ACTIVE", attempts);

                    if (lockNow) {
                        SystemLogger.logError("Khoa the " + accountNumber + " do nhap sai PIN 3 lan lien tiep.");
                        throw new CardLockedException("Ban da nhap sai ma PIN 3 lan lien tiep! The "
                                + accountNumber + " da bi khoa. Vui long lien he Quan tri vien.");
                    } else {
                        int remaining = MAX_PIN_ATTEMPTS - attempts;
                        SystemLogger.logError("Nhap sai ma PIN cho tai khoan " + accountNumber
                                + " (lan " + attempts + "/" + MAX_PIN_ATTEMPTS + ")");
                        throw new InvalidPinException("Ma PIN khong chinh xac! Ban con "
                                + remaining + " lan thu truoc khi the bi khoa.");
                    }
                }

                // Dang nhap dung -> dat lai bo dem sai PIN ve 0
                if (acc.getFailedAttempts() > 0) {
                    acc.setFailedAttempts(0);
                    updateSecurityState(conn, accountNumber, "ACTIVE", 0);
                }
                SystemLogger.logInfo("Dang nhap thanh cong tai khoan: " + accountNumber);
                return acc;
            }
        } catch (SQLException e) {
            throw new TransactionFailedException("Loi xac thuc tai khoan: " + e.getMessage());
        }
    }

    /**
     * Doi ma PIN cho khach hang dang su dung the.
     */
    public void changePin(String accountNumber, String oldPin, String newPin)
            throws AccountNotFoundException, InvalidPinException,
                   CardLockedException, TransactionFailedException {

        Account acc = findByAccountNumber(accountNumber);
        if (acc == null) {
            throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
        }
        if (acc.isLocked()) {
            throw new CardLockedException("The dang bi khoa, khong the doi ma PIN!");
        }
        if (oldPin == null || !acc.getPin().equals(oldPin)) {
            throw new InvalidPinException("Ma PIN hien tai khong chinh xac!");
        }
        if (newPin == null || !newPin.matches("\\d{4,6}")) {
            throw new InvalidPinException("Ma PIN moi phai gom 4 den 6 chu so!");
        }
        if (newPin.equals(oldPin)) {
            throw new InvalidPinException("Ma PIN moi khong duoc trung voi ma PIN hien tai!");
        }

        String sql = "UPDATE accounts SET pin = ?, failed_attempts = 0 WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPin);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
            SystemLogger.logInfo("Khach hang doi ma PIN thanh cong cho the: " + accountNumber);
        } catch (SQLException e) {
            SystemLogger.logError("Loi doi ma PIN cho " + accountNumber + ": " + e.getMessage());
            throw new TransactionFailedException("Khong the doi ma PIN: " + e.getMessage());
        }
    }

    /**
     * Khoa hoac mo khoa the ATM tu man hinh Quan tri vien.
     */
    public void setCardLocked(String accountNumber, boolean locked)
            throws AccountNotFoundException, TransactionFailedException {
        if (findByAccountNumber(accountNumber) == null) {
            throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
        }
        String status = locked ? "LOCKED" : "ACTIVE";
        int failedAttempts = locked ? MAX_PIN_ATTEMPTS : 0;
        try (Connection conn = DatabaseManager.getConnection()) {
            updateSecurityState(conn, accountNumber, status, failedAttempts);
            SystemLogger.logInfo((locked ? "Quan tri vien da KHOA the: " : "Quan tri vien da MO KHOA the: ")
                    + accountNumber);
        } catch (SQLException e) {
            throw new TransactionFailedException("Khong the cap nhat trang thai the: " + e.getMessage());
        }
    }

    /**
     * Quan tri vien cap lai ma PIN moi va mo khoa the neu dang bi khoa.
     */
    public void resetPin(String accountNumber, String newPin)
            throws AccountNotFoundException, InvalidPinException, TransactionFailedException {
        if (findByAccountNumber(accountNumber) == null) {
            throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
        }
        if (newPin == null || !newPin.matches("\\d{4,6}")) {
            throw new InvalidPinException("Ma PIN moi phai gom 4 den 6 chu so!");
        }
        String sql = "UPDATE accounts SET pin = ?, status = 'ACTIVE', failed_attempts = 0 WHERE account_number = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPin);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
            SystemLogger.logInfo("Quan tri vien da cap lai ma PIN cho the: " + accountNumber);
        } catch (SQLException e) {
            throw new TransactionFailedException("Khong the cap lai ma PIN: " + e.getMessage());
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
            conn.setAutoCommit(false);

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

            updateBalance(conn, fromAccNum, fromAcc.getBalance() - amount);
            updateBalance(conn, toAccNum, toAcc.getBalance() + amount);

            String now = LocalDateTime.now().format(TIME_FMT);
            String baseId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            insertTransaction(conn, "TXN-" + baseId + "-OUT", fromAccNum, "TRANSFER_OUT", amount, now);
            insertTransaction(conn, "TXN-" + baseId + "-IN", toAccNum, "TRANSFER_IN", amount, now);

            conn.commit();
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

    /**
     * Ket qua tra ve cua giao dich rut tien nguyen tu (Atomic) tren MySQL.
     */
    public static class WithdrawOutcome {
        private final Account account;
        private final AtmVault vault;
        private final DispenseResult dispenseResult;
        private final Transaction transaction;

        public WithdrawOutcome(Account account, AtmVault vault,
                               DispenseResult dispenseResult, Transaction transaction) {
            this.account = account;
            this.vault = vault;
            this.dispenseResult = dispenseResult;
            this.transaction = transaction;
        }

        public Account getAccount() {
            return account;
        }

        public AtmVault getVault() {
            return vault;
        }

        public DispenseResult getDispenseResult() {
            return dispenseResult;
        }

        public Transaction getTransaction() {
            return transaction;
        }
    }

    /**
     * Rut tien an toan trong mot SQL Transaction (commit / rollback).
     */
    public WithdrawOutcome withdrawAtomic(String accountNumber, double amount, ATMService atmService,
                                          String txnId, String dateTime)
            throws InvalidAmountException, AccountNotFoundException,
                   InsufficientBalanceException, InsufficientCashException,
                   ConcurrencyLockException, TransactionFailedException {

        Connection conn = null;
        try {
            conn = DatabaseManager.getConnection();
            conn.setAutoCommit(false);

            Account freshAccount = findForUpdate(conn, accountNumber);
            if (freshAccount == null) {
                throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
            }

            AtmVault freshVault = findVaultForUpdate(conn, 1);
            if (freshVault == null) {
                throw new InsufficientCashException("Khong tim thay du lieu ket tien ATM trong CSDL.");
            }

            DispenseResult dispenseResult = atmService.withdrawCashWithBreakdown(freshAccount, freshVault, amount);

            updateBalance(conn, accountNumber, freshAccount.getBalance());
            updateVaultInTx(conn, freshVault);

            String effectiveTxnId = (txnId != null && !txnId.isEmpty())
                    ? txnId
                    : "VCB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String effectiveTime = (dateTime != null && !dateTime.isEmpty())
                    ? dateTime
                    : LocalDateTime.now().format(TIME_FMT);

            Transaction transaction = new Transaction(
                    effectiveTxnId, accountNumber, "WITHDRAW", amount, effectiveTime);
            insertTransaction(conn, effectiveTxnId, accountNumber, "WITHDRAW", amount, effectiveTime);

            conn.commit();
            SystemLogger.logInfo("Rut tien DB thanh cong: " + accountNumber
                    + " | -" + String.format("%,.0f VND", amount)
                    + " | " + dispenseResult.formatBreakdown());

            return new WithdrawOutcome(freshAccount, freshVault, dispenseResult, transaction);

        } catch (InvalidAmountException | AccountNotFoundException
                 | InsufficientBalanceException | InsufficientCashException
                 | TransactionFailedException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            SystemLogger.logError("Rollback rut tien TK " + accountNumber + ": " + e.getMessage());
            throw new TransactionFailedException("Giao dich rut tien that bai (da rollback): " + e.getMessage());
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            closeQuietly(conn);
        }
    }

    /**
     * Nap tien mat theo tung menh gia vao tai khoan khach hang va cong them vao ket ATM trong mot SQL Transaction.
     */
    public WithdrawOutcome depositAtomic(String accountNumber, int n500k, int n200k, int n100k, int n50k,
                                         ATMService atmService, String txnId, String dateTime)
            throws InvalidAmountException, AccountNotFoundException,
                   ConcurrencyLockException, TransactionFailedException {

        Connection conn = null;
        try {
            conn = DatabaseManager.getConnection();
            conn.setAutoCommit(false);

            Account freshAccount = findForUpdate(conn, accountNumber);
            if (freshAccount == null) {
                throw new AccountNotFoundException("Khong tim thay tai khoan: " + accountNumber);
            }

            AtmVault freshVault = findVaultForUpdate(conn, 1);
            if (freshVault == null) {
                throw new TransactionFailedException("Khong tim thay du lieu ket tien ATM trong CSDL.");
            }

            double depositAmount = atmService.depositCash(freshAccount, freshVault, n500k, n200k, n100k, n50k);

            updateBalance(conn, accountNumber, freshAccount.getBalance());
            updateVaultInTx(conn, freshVault);

            String effectiveTxnId = (txnId != null && !txnId.isEmpty())
                    ? txnId
                    : "VCB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String effectiveTime = (dateTime != null && !dateTime.isEmpty())
                    ? dateTime
                    : LocalDateTime.now().format(TIME_FMT);

            Transaction transaction = new Transaction(
                    effectiveTxnId, accountNumber, "DEPOSIT", depositAmount, effectiveTime);
            insertTransaction(conn, effectiveTxnId, accountNumber, "DEPOSIT", depositAmount, effectiveTime);

            conn.commit();
            DispenseResult breakdown = new DispenseResult(depositAmount, n500k, n200k, n100k, n50k, true);
            SystemLogger.logInfo("Nap tien DB thanh cong: " + accountNumber
                    + " | +" + String.format("%,.0f VND", depositAmount)
                    + " | " + breakdown.formatBreakdown());

            return new WithdrawOutcome(freshAccount, freshVault, breakdown, transaction);

        } catch (InvalidAmountException | AccountNotFoundException | TransactionFailedException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            SystemLogger.logError("Rollback nap tien TK " + accountNumber + ": " + e.getMessage());
            throw new TransactionFailedException("Giao dich nap tien that bai (da rollback): " + e.getMessage());
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            closeQuietly(conn);
        }
    }

    private void updateSecurityState(Connection conn, String accountNumber, String status, int failedAttempts)
            throws SQLException {
        String sql = "UPDATE accounts SET status = ?, failed_attempts = ? WHERE account_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, failedAttempts);
            ps.setString(3, accountNumber);
            ps.executeUpdate();
        }
    }

    private Account findForUpdate(Connection conn, String accountNumber) throws SQLException {
        String sql = "SELECT account_number, account_holder, account_type, pin, balance, status, failed_attempts "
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

    private AtmVault findVaultForUpdate(Connection conn, int vaultId) throws SQLException {
        String sql = "SELECT total_cash, count_500k, count_200k, count_100k, count_50k "
                   + "FROM atm_vault WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vaultId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    AtmVault vault = new AtmVault(
                            rs.getInt("count_500k"),
                            rs.getInt("count_200k"),
                            rs.getInt("count_100k"),
                            rs.getInt("count_50k")
                    );
                    vault.setTotalCash(rs.getDouble("total_cash"));
                    return vault;
                }
            }
        }
        return null;
    }

    private void updateVaultInTx(Connection conn, AtmVault vault) throws SQLException {
        String sql = "UPDATE atm_vault SET total_cash = ?, count_500k = ?, count_200k = ?, count_100k = ?, count_50k = ? WHERE id = 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, vault.getTotalCash());
            ps.setInt(2, vault.getCount500k());
            ps.setInt(3, vault.getCount200k());
            ps.setInt(4, vault.getCount100k());
            ps.setInt(5, vault.getCount50k());
            ps.executeUpdate();
        }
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
        boolean locked = "LOCKED".equalsIgnoreCase(rs.getString("status"));
        int failedAttempts = rs.getInt("failed_attempts");

        // Da hinh (Chuong 1-3): tra ve dung lop con CheckingAccount hoac SavingsAccount
        if ("SAVINGS".equalsIgnoreCase(type)) {
            return new SavingsAccount(accNum, holder, balance, pin, locked, failedAttempts);
        }
        return new CheckingAccount(accNum, holder, balance, pin, locked, failedAttempts);
    }
}
