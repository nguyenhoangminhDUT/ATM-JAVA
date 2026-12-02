import dao.AccountDAOImpl;
import dao.AtmVaultDAOImpl;
import dao.DatabaseManager;
import dao.TransactionDAOImpl;
import exception.CardLockedException;
import exception.InvalidPinException;
import exception.TransactionFailedException;
import io.ConfigLoader;
import io.IReceiptExporter;
import io.ReceiptExporterImpl;
import io.SystemLogger;
import model.Account;
import model.AtmVault;
import model.Transaction;
import service.ATMService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Chuong trinh kiem thu rieng phan cua Thanh vien 2 (Database MySQL & I/O Streams).
 * Khi chay tren bat ky may nao da bat MySQL, chuong trinh se tu dong tao CSDL 'atm_db',
 * tao 3 bang (accounts, transactions, atm_vault), nap du lieu mau va kiem tra xuat hoa don + log.
 */
public class TestDatabaseAndIO {

    public static void main(String[] args) {
        System.out.println("======================================================");
        System.out.println("   KIEM TRA THANH VIEN 2: MYSQL DATABASE & I/O FILE   ");
        System.out.println("======================================================");

        try {
            // 1. Doc file cau hinh atm.properties (Chuong 8)
            System.out.println("[1] Thong tin cau hinh tu atm.properties:");
            System.out.println("    ATM ID   : " + ConfigLoader.getAtmId());
            System.out.println("    Dia diem : " + ConfigLoader.getAtmLocation());
            System.out.println("    MySQL DB : " + ConfigLoader.getDbHost() + ":" + ConfigLoader.getDbPort()
                    + "/" + ConfigLoader.getDbName());

            // 2. Tu dong tao Database + Bang + Du lieu mau tren MySQL (Chuong 9)
            System.out.println("\n[2] Khoi tao CSDL MySQL tu dong...");
            DatabaseManager.initDatabase();
            System.out.println("    -> Khoi tao Database '" + ConfigLoader.getDbName() + "' thanh cong!");

            // 3. Test AccountDAOImpl (doc danh sach tai khoan tu MySQL)
            AccountDAOImpl accountDAO = new AccountDAOImpl();
            List<Account> accounts = accountDAO.findAll();
            System.out.println("\n[3] Danh sach tai khoan trong MySQL (" + accounts.size() + " tai khoan):");
            for (Account acc : accounts) {
                System.out.printf("    - STK: %-6s | Chu TK: %-15s | Loai: %-8s | So du: %,.0f VND%n",
                        acc.getAccountNumber(),
                        acc.getAccountHolder(),
                        acc.getClass().getSimpleName().replace("Account", ""),
                        acc.getBalance());
            }

            // 4. Test AtmVaultDAOImpl (doc ket tien ATM tu MySQL)
            AtmVaultDAOImpl vaultDAO = new AtmVaultDAOImpl();
            AtmVault vault = vaultDAO.getVault();
            System.out.println("\n[4] Trang thai ket tien ATM trong MySQL:");
            System.out.print("    ");
            vault.displayCash();

            // 5. Test Xac thuc PIN & SQL Transaction (commit / rollback)
            System.out.println("\n[5] Test dang nhap PIN & Chuyen khoan SQL Transaction (1001 -> 1002: 500,000 VND)...");
            Account sender = accountDAO.authenticate("1001", "1234");
            System.out.println("    -> Dang nhap thanh cong: " + sender.getAccountHolder());

            accountDAO.transferAtomic("1001", "1002", 500000);
            Account updatedSender = accountDAO.findByAccountNumber("1001");
            Account updatedReceiver = accountDAO.findByAccountNumber("1002");
            System.out.printf("    -> So du moi cua 1001: %,.0f VND%n", updatedSender.getBalance());
            System.out.printf("    -> So du moi cua 1002: %,.0f VND%n", updatedReceiver.getBalance());

            // 6. Test TransactionDAOImpl (doc lich su giao dich tu MySQL)
            TransactionDAOImpl txnDAO = new TransactionDAOImpl();
            List<Transaction> txns = txnDAO.findByAccountNumber("1001");
            System.out.println("\n[6] Lich su giao dich cua STK 1001 trong MySQL (" + txns.size() + " giao dich):");
            for (Transaction t : txns) {
                System.out.printf("    - %s | %s | %,.0f VND | %s%n",
                        t.getTransactionId(), t.getTransactionType(), t.getAmount(), t.getDateTime());
            }

            // 7. Test I/O Streams: Xuat bien lai .txt & Doc lai + Ghi system.log (Chuong 8)
            System.out.println("\n[7] Test xuat bien lai ra file .txt va doc lai bang I/O Streams...");
            IReceiptExporter exporter = new ReceiptExporterImpl();
            Transaction sampleTxn = txns.isEmpty()
                    ? new Transaction("TXN-TEST01", "1001", "WITHDRAW", 500000,
                            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                    : txns.get(0);

            String receiptPath = exporter.exportReceipt(sampleTxn, updatedSender.getBalance());
            System.out.println("    -> Da xuat bien lai tai: " + receiptPath);
            System.out.println("    -> Noi dung file bien lai doc lai bang BufferedReader:");
            System.out.println(exporter.readReceipt(receiptPath));

            SystemLogger.logInfo("Hoan tat chay kiem thu TestDatabaseAndIO.");
            System.out.println("    -> Da ghi nhat ky vao: " + ConfigLoader.getLogFile().getAbsolutePath());

            // 8. Test Nap tien (depositAtomic) va Quan ly the/ma PIN (khoa 3 lan sai -> mo khoa -> doi PIN)
            System.out.println("\n[8] Test Nap tien vao tai khoan (1004: +500,000 VND) & Khoa/Mo khoa the...");
            ATMService atmService = new ATMService();
            AccountDAOImpl.WithdrawOutcome depOut = accountDAO.depositAtomic(
                    "1004", 1, 0, 0, 0, atmService, null, null);
            System.out.printf("    -> So du moi cua 1004 sau nap: %,.0f VND | Ket ATM: %,.0f VND%n",
                    depOut.getAccount().getBalance(), depOut.getVault().getTotalCash());

            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    accountDAO.authenticate("1004", "0000");
                } catch (InvalidPinException e) {
                    System.out.println("    -> Lan sai " + attempt + ": " + e.getMessage());
                } catch (CardLockedException e) {
                    System.out.println("    -> Lan sai " + attempt + " (Khoa the): " + e.getMessage());
                }
            }
            accountDAO.setCardLocked("1004", false);
            accountDAO.changePin("1004", "9999", "8888");
            Account authNewPin = accountDAO.authenticate("1004", "8888");
            System.out.println("    -> Mo khoa va doi PIN thanh cong, dang nhap lai: " + authNewPin.getAccountHolder());
            accountDAO.resetPin("1004", "9999");

        } catch (TransactionFailedException e) {
            System.err.println("LOI CSDL: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("LOI HE THONG: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
