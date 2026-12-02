package ui;

import dao.AccountDAOImpl;
import dao.AtmVaultDAOImpl;
import dao.DatabaseManager;
import dao.TransactionDAOImpl;
import exception.AccountNotFoundException;
import exception.CardLockedException;
import exception.ConcurrencyLockException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.InvalidAmountException;
import exception.InvalidPinException;
import exception.TransactionFailedException;
import io.ConfigLoader;
import io.IReceiptExporter;
import io.ReceiptExporterImpl;
import io.SystemLogger;
import model.Account;
import model.AtmVault;
import model.CheckingAccount;
import model.DispenseResult;
import model.SavingsAccount;
import model.Transaction;
import service.ATMService;
import service.AccountService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static ui.VietcombankTheme.BEZEL_DARK;
import static ui.VietcombankTheme.BORDER_LIGHT;
import static ui.VietcombankTheme.CARD_BG;
import static ui.VietcombankTheme.ERROR_BG;
import static ui.VietcombankTheme.ERROR_TEXT;
import static ui.VietcombankTheme.SCREEN_ALT;
import static ui.VietcombankTheme.SCREEN_BG;
import static ui.VietcombankTheme.SUCCESS_BG;
import static ui.VietcombankTheme.SUCCESS_TEXT;
import static ui.VietcombankTheme.TEXT_DARK;
import static ui.VietcombankTheme.TEXT_MUTED;
import static ui.VietcombankTheme.VCB_DARK_GREEN;
import static ui.VietcombankTheme.VCB_GOLD;
import static ui.VietcombankTheme.VCB_GREEN;
import static ui.VietcombankTheme.VCB_GREEN_HOVER;
import static ui.VietcombankTheme.VCB_LIME;
import static ui.VietcombankTheme.font;
import static ui.VietcombankTheme.formatMoney;
import static ui.VietcombankTheme.label;
import static ui.VietcombankTheme.readOnlyModel;
import static ui.VietcombankTheme.styleInput;
import static ui.VietcombankTheme.styleTable;

/**
 * Giao dien may ATM mo phong phong cach Vietcombank bang Java Swing (CardLayout).
 * Ket noi truc tiep voi tang Service & DAO, bat va hien thi day du thong bao loi tu Exception.
 */
public class ATMApplication extends JFrame {
    private static final String MAIN_KIOSK = "kiosk";
    private static final String MAIN_ADMIN = "admin";

    private static final String CARD_LOGIN = "login";
    private static final String CARD_MENU = "menu";
    private static final String CARD_WITHDRAW = "withdraw";
    private static final String CARD_OTHER_AMOUNT = "other_amount";
    private static final String CARD_CONFIRM_RECEIPT = "confirm_receipt";
    private static final String CARD_RESULT = "result";
    private static final String CARD_BALANCE = "balance";
    private static final String CARD_HISTORY = "history";
    private static final String CARD_TRANSFER = "transfer";
    private static final String CARD_DEPOSIT = "deposit";
    private static final String CARD_CHANGE_PIN = "change_pin";

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss  •  dd/MM/yyyy");

    private final AccountDAOImpl accountDAO = new AccountDAOImpl();
    private final AtmVaultDAOImpl vaultDAO = new AtmVaultDAOImpl();
    private final TransactionDAOImpl transactionDAO = new TransactionDAOImpl();
    private final ATMService atmService = new ATMService();
    private final AccountService accountService = new AccountService();
    private final IReceiptExporter receiptExporter = new ReceiptExporterImpl();

    private boolean demoMode;
    private final List<Account> demoAccounts = new ArrayList<>();
    private final List<Transaction> demoTransactions = new ArrayList<>();
    private final AtmVault demoVault = new AtmVault(50, 50, 50, 50);

    private final CardLayout mainLayout = new CardLayout();
    private final JPanel mainCards = new JPanel(mainLayout);
    private final CardLayout screenLayout = new CardLayout();
    private final JPanel screenCards = new JPanel(screenLayout);

    // Header components
    private final JLabel clockLabel = label("", 12, new Color(215, 240, 224), false);
    private final JLabel connectionStatus = label("●  Đang kết nối CSDL...", 12, VCB_GOLD, true);
    private final VietcombankTheme.AtmButton headerAdminBtn = new VietcombankTheme.AtmButton(
            "Admin / Monitor", VCB_DARK_GREEN, new Color(0, 92, 54), Color.WHITE,
            new Color(102, 178, 134), 8);

    // Physical side bezel keys (4 trai, 4 phai)
    private final VietcombankTheme.BezelKeyButton[] leftBezelKeys = new VietcombankTheme.BezelKeyButton[4];
    private final VietcombankTheme.BezelKeyButton[] rightBezelKeys = new VietcombankTheme.BezelKeyButton[4];
    private final Runnable[] leftBezelActions = new Runnable[4];
    private final Runnable[] rightBezelActions = new Runnable[4];

    // Login screen
    private final JTextField accountField = new JTextField();
    private final JPasswordField pinField = new JPasswordField();
    private final JLabel loginStatusLabel = label("Đang khởi tạo máy ATM...", 12, TEXT_MUTED, false);
    private final JLabel loginErrorBanner = createAlertBanner();
    private final VietcombankTheme.AtmButton loginButton = new VietcombankTheme.AtmButton(
            "ĐĂNG NHẬP", VCB_GREEN, VCB_GREEN_HOVER, Color.WHITE);

    // Menu screen
    private final JLabel menuCustomerLabel = label("KHÁCH HÀNG", 17, TEXT_DARK, true);
    private final JLabel menuAccountLabel = label("Số TK: —", 12, TEXT_MUTED, false);
    private final JLabel menuBalanceLabel = label("•••••••• VND", 16, VCB_GREEN, true);
    private boolean balanceVisible = true;

    // Other amount screen
    private final JTextField otherAmountField = new JTextField();
    private final JLabel otherAmountError = createAlertBanner();

    // Confirm receipt screen
    private final JLabel confirmAccLabel = label("—", 13, TEXT_DARK, true);
    private final JLabel confirmHolderLabel = label("—", 13, TEXT_DARK, true);
    private final JLabel confirmAmountLabel = label("0 VND", 20, VCB_GREEN, true);

    // Result screen
    private final JLabel resultTitleLabel = label("GIAO DỊCH THÀNH CÔNG", 20, SUCCESS_TEXT, true);
    private final JLabel resultAmountTitleLabel = label("Số tiền giao dịch:", 12, TEXT_MUTED, false);
    private final JLabel resultNotesTitleLabel = label("Cơ cấu tiền mặt:", 12, TEXT_MUTED, false);
    private final JLabel resultTxnLabel = label("—", 12, TEXT_DARK, true);
    private final JLabel resultAmountLabel = label("0 VND", 18, VCB_GREEN, true);
    private final JLabel resultBalanceLabel = label("0 VND", 14, TEXT_DARK, true);
    private final JLabel resultNotesLabel = label("—", 12, VCB_DARK_GREEN, true);
    private final JLabel resultReceiptPathLabel = label("", 11, TEXT_MUTED, false);
    private final JTextArea receiptPreviewArea = new JTextArea(7, 36);

    // Deposit screen
    private final JSpinner depNote500 = new JSpinner(new SpinnerNumberModel(0, 0, 1000, 1));
    private final JSpinner depNote200 = new JSpinner(new SpinnerNumberModel(0, 0, 1000, 1));
    private final JSpinner depNote100 = new JSpinner(new SpinnerNumberModel(0, 0, 1000, 1));
    private final JSpinner depNote50 = new JSpinner(new SpinnerNumberModel(0, 0, 1000, 1));
    private final JLabel depTotalLabel = label("0 VND", 20, VCB_GREEN, true);
    private final JCheckBox depPrintReceiptCheck = new JCheckBox("In biên lai giao dịch (.txt)", true);
    private final JLabel depErrorBanner = createAlertBanner();

    // Change PIN screen
    private final JPasswordField oldPinField = new JPasswordField();
    private final JPasswordField newPinField = new JPasswordField();
    private final JPasswordField confirmPinField = new JPasswordField();
    private final JLabel changePinErrorBanner = createAlertBanner();

    // Balance screen
    private final JLabel balHolderLabel = label("—", 15, TEXT_DARK, true);
    private final JLabel balNumberLabel = label("—", 14, TEXT_DARK, true);
    private final JLabel balTypeLabel = label("—", 13, TEXT_MUTED, false);
    private final JLabel balAmountLabel = label("0 VND", 26, VCB_GREEN, true);
    private final JLabel balTimeLabel = label("—", 11, TEXT_MUTED, false);

    // History screen
    private final DefaultTableModel historyModel = readOnlyModel(
            "Mã GD", "Loại giao dịch", "Số tiền", "Thời gian");
    private final JTable historyTable = new JTable(historyModel);

    // Transfer screen
    private final JTextField transferTargetField = new JTextField();
    private final JTextField transferAmountField = new JTextField();
    private final JLabel transferErrorBanner = createAlertBanner();

    // Hardware & Admin
    private AtmHardwarePanel hardwarePanel;
    private AdminMonitorPanel adminPanel;

    private String currentMainCard = MAIN_KIOSK;
    private String currentScreenCard = CARD_LOGIN;
    private JTextField activeInputField = accountField;
    private Account currentAccount;
    private long pendingWithdrawAmount;
    private boolean databaseReady;
    private boolean busy;
    private ExecutorService demoExecutor;
    private Timer demoMonitor;
    private Timer clockTimer;

    public static void main(String[] args) {
        boolean demoMode = args.length > 0 && "--demo".equalsIgnoreCase(args[0]);
        SwingUtilities.invokeLater(() -> new ATMApplication(demoMode).setVisible(true));
    }

    public ATMApplication() {
        this(false);
    }

    public ATMApplication(boolean demoMode) {
        super("Vietcombank ATM • " + ConfigLoader.getAtmId());
        this.demoMode = demoMode;
        initializeDemoData();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 760));
        setSize(1180, 820);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BEZEL_DARK);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);

        adminPanel = new AdminMonitorPanel(new AdminMonitorPanel.Listener() {
            @Override
            public void onRefresh() {
                loadAdminData();
            }

            @Override
            public void onDepositNotes(int n500, int n200, int n100, int n50) {
                depositCash(n500, n200, n100, n50);
            }

            @Override
            public void onRunConcurrentDemo() {
                runConcurrentDemo();
            }

            @Override
            public void onRunTransferDemo() {
                runTransferDeadlockDemo();
            }

            @Override
            public void onCreateCard(String accountNumber, String holder, String type, String pin, double initialBalance) {
                createCardAccount(accountNumber, holder, type, pin, initialBalance);
            }

            @Override
            public void onToggleLockCard(String accountNumber, boolean currentlyLocked) {
                toggleCardLock(accountNumber, currentlyLocked);
            }

            @Override
            public void onResetPin(String accountNumber, String newPin) {
                resetCardPin(accountNumber, newPin);
            }

            @Override
            public void onDeleteCard(String accountNumber) {
                deleteCardAccount(accountNumber);
            }

            @Override
            public void onBackToAtm() {
                switchToKiosk(currentAccount == null ? CARD_LOGIN : CARD_MENU);
            }
        });

        mainCards.add(buildKioskPanel(), MAIN_KIOSK);
        mainCards.add(adminPanel, MAIN_ADMIN);
        add(mainCards, BorderLayout.CENTER);

        startClock();
        bindFocusTracking();
        switchToKiosk(CARD_LOGIN);

        if (demoMode) {
            activateDemoMode();
        } else {
            initializeDatabase();
        }
    }

    private void activateDemoMode() {
        this.demoMode = true;
        databaseReady = true;
        connectionStatus.setText("●  Chế độ mô phỏng Offline");
        connectionStatus.setForeground(new Color(172, 245, 198));
        loginStatusLabel.setText("Sẵn sàng (Offline) • Tài khoản thử: 1001 / PIN: 1234");
        accountField.setText("1001");
        pinField.setText("1234");
        loginButton.setEnabled(true);
        loadAdminData();
    }

    private void initializeDemoData() {
        demoAccounts.add(new CheckingAccount("1001", "Nguyen Van A", 15_000_000, "1234"));
        demoAccounts.add(new SavingsAccount("1002", "Tran Thi B", 20_000_000, "1234"));
        demoAccounts.add(new CheckingAccount("1003", "Le Hoang C", 8_500_000, "5678"));
        demoAccounts.add(new SavingsAccount("1004", "Pham Minh D", 12_000_000, "9999"));
        demoTransactions.add(new Transaction("VCB-0001", "1001", "WITHDRAW",
                500_000, LocalDateTime.now().minusHours(1).format(TIME_FMT)));
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(VCB_GREEN);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, VCB_GOLD),
                BorderFactory.createEmptyBorder(8, 20, 8, 20)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        left.add(new VietcombankTheme.VietcombankLogo(true));
        JLabel atmInfo = label("  |   " + ConfigLoader.getAtmId() + "  •  " + ConfigLoader.getAtmLocation(),
                12, new Color(224, 245, 232), false);
        left.add(atmInfo);
        header.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 4));
        right.setOpaque(false);
        JPanel statusStack = new JPanel(new GridLayout(2, 1, 0, 2));
        statusStack.setOpaque(false);
        clockLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        connectionStatus.setHorizontalAlignment(SwingConstants.RIGHT);
        statusStack.add(clockLabel);
        statusStack.add(connectionStatus);
        right.add(statusStack);

        headerAdminBtn.addActionListener(e -> toggleAdminView());
        right.add(headerAdminBtn);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildKioskPanel() {
        JPanel kiosk = new JPanel(new BorderLayout());
        kiosk.setBackground(BEZEL_DARK);

        // Khung giua gom: 4 nut bezel trai + Man hinh LCD Vietcombank + 4 nut bezel phai
        JPanel bezelFrame = new JPanel(new BorderLayout(10, 0));
        bezelFrame.setBackground(BEZEL_DARK);
        bezelFrame.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        bezelFrame.add(buildBezelColumn(true), BorderLayout.WEST);
        bezelFrame.add(buildScreenFrame(), BorderLayout.CENTER);
        bezelFrame.add(buildBezelColumn(false), BorderLayout.EAST);

        kiosk.add(bezelFrame, BorderLayout.CENTER);

        hardwarePanel = new AtmHardwarePanel(
                () -> activeInputField,
                this::handleHardwareEnter,
                this::handleHardwareCancel);
        kiosk.add(hardwarePanel, BorderLayout.SOUTH);
        return kiosk;
    }

    private JPanel buildBezelColumn(boolean leftSide) {
        JPanel col = new JPanel(new BorderLayout());
        col.setOpaque(false);
        col.setPreferredSize(new Dimension(56, 100));

        // Khoang trong tren cung de 4 nut ben canh khop voi 4 hang nut cua man hinh Menu / Rut tien
        JPanel topSpacer = new JPanel();
        topSpacer.setOpaque(false);
        topSpacer.setPreferredSize(new Dimension(56, 162));
        col.add(topSpacer, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridLayout(4, 1, 0, 14));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 4, 18, 4));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            VietcombankTheme.BezelKeyButton btn = new VietcombankTheme.BezelKeyButton(leftSide);
            btn.addActionListener(e -> {
                Runnable action = leftSide ? leftBezelActions[idx] : rightBezelActions[idx];
                if (action != null) {
                    action.run();
                }
            });
            if (leftSide) {
                leftBezelKeys[i] = btn;
            } else {
                rightBezelKeys[i] = btn;
            }
            buttons.add(btn);
        }
        col.add(buttons, BorderLayout.CENTER);
        return col;
    }

    private JPanel buildScreenFrame() {
        VietcombankTheme.RoundedPanel outerScreen = new VietcombankTheme.RoundedPanel(
                14, SCREEN_BG, new Color(84, 114, 98));
        outerScreen.setLayout(new BorderLayout());
        outerScreen.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        screenCards.setOpaque(false);
        screenCards.add(buildLoginScreen(), CARD_LOGIN);
        screenCards.add(buildMenuScreen(), CARD_MENU);
        screenCards.add(buildWithdrawScreen(), CARD_WITHDRAW);
        screenCards.add(buildOtherAmountScreen(), CARD_OTHER_AMOUNT);
        screenCards.add(buildConfirmReceiptScreen(), CARD_CONFIRM_RECEIPT);
        screenCards.add(buildResultScreen(), CARD_RESULT);
        screenCards.add(buildBalanceScreen(), CARD_BALANCE);
        screenCards.add(buildHistoryScreen(), CARD_HISTORY);
        screenCards.add(buildTransferScreen(), CARD_TRANSFER);
        screenCards.add(buildDepositScreen(), CARD_DEPOSIT);
        screenCards.add(buildChangePinScreen(), CARD_CHANGE_PIN);

        outerScreen.add(screenCards, BorderLayout.CENTER);
        return outerScreen;
    }

    // ==================== CAC MAN HINH ATM VIETCOMBANK ====================

    private JPanel buildLoginScreen() {
        JPanel screen = createScreenBase(
                "KÍNH CHÀO QUÝ KHÁCH ĐẾN VỚI VIETCOMBANK",
                "Vui lòng đưa thẻ vào khe đọc hoặc nhập số tài khoản & mã PIN để giao dịch");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel formCard = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        formCard.setLayout(new BorderLayout(0, 12));
        formCard.setBorder(BorderFactory.createEmptyBorder(18, 28, 18, 28));
        formCard.setPreferredSize(new Dimension(510, 355));

        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 8));
        fields.setOpaque(false);

        JPanel quickRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        quickRow.setOpaque(false);
        quickRow.add(label("Tài khoản mẫu:", 11, TEXT_MUTED, true));
        for (Account acc : demoAccounts) {
            VietcombankTheme.AtmButton chip = new VietcombankTheme.AtmButton(
                    acc.getAccountNumber(), SCREEN_BG, new Color(206, 234, 217),
                    VCB_DARK_GREEN, BORDER_LIGHT, 6);
            chip.setFont(font(11, true));
            chip.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
            chip.addActionListener(e -> {
                accountField.setText(acc.getAccountNumber());
                pinField.setText(acc.getPin());
                hideAlert(loginErrorBanner);
            });
            quickRow.add(chip);
        }
        fields.add(quickRow);

        fields.add(label("SỐ TÀI KHOẢN / SỐ THẺ ATM", 11, TEXT_MUTED, true));
        styleInput(accountField);
        fields.add(accountField);

        fields.add(label("MÃ PIN (BẢO MẬT)", 11, TEXT_MUTED, true));
        styleInput(pinField);
        pinField.addActionListener(e -> login());
        fields.add(pinField);

        fields.add(loginErrorBanner);
        formCard.add(fields, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        loginButton.setEnabled(false);
        loginButton.addActionListener(e -> login());
        JPanel btnGrid = new JPanel(new GridLayout(1, 2, 10, 0));
        btnGrid.setOpaque(false);
        VietcombankTheme.AtmButton clearBtn = new VietcombankTheme.AtmButton(
                "XÓA NHẬP LẠI", SCREEN_ALT, new Color(216, 234, 224), VCB_DARK_GREEN, BORDER_LIGHT, 10);
        clearBtn.addActionListener(e -> {
            accountField.setText("");
            pinField.setText("");
            hideAlert(loginErrorBanner);
            accountField.requestFocusInWindow();
        });
        btnGrid.add(clearBtn);
        btnGrid.add(loginButton);
        bottom.add(btnGrid, BorderLayout.NORTH);

        loginStatusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        bottom.add(loginStatusLabel, BorderLayout.SOUTH);
        formCard.add(bottom, BorderLayout.SOUTH);

        centerWrap.add(formCard);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildMenuScreen() {
        JPanel screen = createScreenBase(
                "XIN VUI LÒNG LỰA CHỌN GIAO DỊCH",
                "Nhấn nút chức năng trên màn hình hoặc phím vật lý hai bên");

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(8, 14, 14, 14));

        // The thong tin khach hang
        VietcombankTheme.RoundedPanel infoStrip = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        infoStrip.setLayout(new BorderLayout(12, 0));
        infoStrip.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        infoStrip.setPreferredSize(new Dimension(100, 74));

        JPanel leftInfo = new JPanel(new GridLayout(2, 1, 0, 2));
        leftInfo.setOpaque(false);
        leftInfo.add(menuCustomerLabel);
        leftInfo.add(menuAccountLabel);
        infoStrip.add(leftInfo, BorderLayout.WEST);

        JPanel rightInfo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        rightInfo.setOpaque(false);
        JPanel balStack = new JPanel(new GridLayout(2, 1, 0, 1));
        balStack.setOpaque(false);
        JLabel balTitle = label("SỐ DƯ KHẢ DỤNG", 10, TEXT_MUTED, true);
        balTitle.setHorizontalAlignment(SwingConstants.RIGHT);
        menuBalanceLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        balStack.add(balTitle);
        balStack.add(menuBalanceLabel);
        rightInfo.add(balStack);

        VietcombankTheme.AtmButton toggleEye = new VietcombankTheme.AtmButton(
                "Ẩn/Hiện", SCREEN_BG, new Color(214, 236, 223), VCB_DARK_GREEN, BORDER_LIGHT, 8);
        toggleEye.setFont(font(11, true));
        toggleEye.addActionListener(e -> {
            balanceVisible = !balanceVisible;
            updateBalanceLabels();
        });
        rightInfo.add(toggleEye);
        infoStrip.add(rightInfo, BorderLayout.EAST);
        body.add(infoStrip, BorderLayout.NORTH);

        // Luoi 4 trai - 4 phai dac trung ATM Vietcombank
        JPanel columns = new JPanel(new GridLayout(1, 2, 70, 0));
        columns.setOpaque(false);

        JPanel leftCol = new JPanel(new GridLayout(4, 1, 0, 14));
        leftCol.setOpaque(false);
        leftCol.add(vcbMenuButton("◄   RÚT TIỀN NHANH", true, true, () -> showScreen(CARD_WITHDRAW)));
        leftCol.add(vcbMenuButton("◄   NẠP TIỀN VÀO TK", true, true, this::openDepositScreen));
        leftCol.add(vcbMenuButton("◄   VẤN TIN SỐ DƯ", true, false, () -> {
            refreshBalance(false);
            showScreen(CARD_BALANCE);
        }));
        leftCol.add(vcbMenuButton("◄   SAO KÊ / LỊCH SỬ", true, false, () -> {
            loadAccountHistory();
            showScreen(CARD_HISTORY);
        }));

        JPanel rightCol = new JPanel(new GridLayout(4, 1, 0, 14));
        rightCol.setOpaque(false);
        rightCol.add(vcbMenuButton("RÚT SỐ TIỀN KHÁC   ►", false, true, () -> {
            otherAmountField.setText("");
            hideAlert(otherAmountError);
            showScreen(CARD_OTHER_AMOUNT);
        }));
        rightCol.add(vcbMenuButton("CHUYỂN KHOẢN   ►", false, false, () -> {
            transferTargetField.setText("");
            transferAmountField.setText("");
            hideAlert(transferErrorBanner);
            showScreen(CARD_TRANSFER);
        }));
        rightCol.add(vcbMenuButton("ĐỔI MÃ PIN   ►", false, false, this::openChangePinScreen));
        rightCol.add(vcbMenuButton("TRẢ THẺ / THOÁT   ►", false, false, this::logout));

        columns.add(leftCol);
        columns.add(rightCol);
        body.add(columns, BorderLayout.CENTER);

        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildWithdrawScreen() {
        JPanel screen = createScreenBase(
                "QUÝ KHÁCH VUI LÒNG CHỌN SỐ TIỀN CẦN RÚT",
                "Hạn mức mỗi lần rút: " + formatMoney(ConfigLoader.getMaxWithdraw()) + " • Bội số 50,000 VND");

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(8, 14, 14, 14));

        VietcombankTheme.RoundedPanel noteTip = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        noteTip.setLayout(new BorderLayout(12, 0));
        noteTip.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        noteTip.setPreferredSize(new Dimension(100, 74));
        noteTip.add(label("Mệnh giá chi trả: 500,000  •  200,000  •  100,000  •  50,000 VND",
                12, VCB_DARK_GREEN, true), BorderLayout.WEST);
        noteTip.add(label("Phí giao dịch: 0 VND", 12, SUCCESS_TEXT, true), BorderLayout.EAST);
        body.add(noteTip, BorderLayout.NORTH);

        JPanel columns = new JPanel(new GridLayout(1, 2, 70, 0));
        columns.setOpaque(false);

        JPanel leftCol = new JPanel(new GridLayout(4, 1, 0, 14));
        leftCol.setOpaque(false);
        leftCol.add(vcbMenuButton("◄   500,000 VND", true, true, () -> prepareWithdrawal(500_000)));
        leftCol.add(vcbMenuButton("◄   1,000,000 VND", true, true, () -> prepareWithdrawal(1_000_000)));
        leftCol.add(vcbMenuButton("◄   2,000,000 VND", true, true, () -> prepareWithdrawal(2_000_000)));
        leftCol.add(vcbMenuButton("◄   QUAY LẠI", true, false, () -> showScreen(CARD_MENU)));

        JPanel rightCol = new JPanel(new GridLayout(4, 1, 0, 14));
        rightCol.setOpaque(false);
        rightCol.add(vcbMenuButton("3,000,000 VND   ►", false, true, () -> prepareWithdrawal(3_000_000)));
        rightCol.add(vcbMenuButton("5,000,000 VND   ►", false, true, () -> prepareWithdrawal(5_000_000)));
        rightCol.add(vcbMenuButton("SỐ TIỀN KHÁC   ►", false, false, () -> {
            otherAmountField.setText("");
            hideAlert(otherAmountError);
            showScreen(CARD_OTHER_AMOUNT);
        }));
        rightCol.add(vcbMenuButton("HỦY GIAO DỊCH   ►", false, false, () -> showScreen(CARD_MENU)));

        columns.add(leftCol);
        columns.add(rightCol);
        body.add(columns, BorderLayout.CENTER);

        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildOtherAmountScreen() {
        JPanel screen = createScreenBase(
                "NHẬP SỐ TIỀN CẦN RÚT",
                "Sử dụng bàn phím hoặc bàn phím số ATM bên dưới để nhập số tiền");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        card.setLayout(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(20, 26, 20, 26));
        card.setPreferredSize(new Dimension(540, 300));

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 8));
        top.setOpaque(false);
        top.add(label("SỐ TIỀN MUỐN RÚT (VND)", 12, TEXT_MUTED, true));
        styleInput(otherAmountField);
        otherAmountField.setFont(font(22, true));
        otherAmountField.setHorizontalAlignment(SwingConstants.RIGHT);
        otherAmountField.addActionListener(e -> submitOtherAmount());
        top.add(otherAmountField);

        JPanel chips = new JPanel(new GridLayout(1, 4, 8, 0));
        chips.setOpaque(false);
        for (int preset : new int[]{200_000, 1_500_000, 4_000_000, 10_000_000}) {
            VietcombankTheme.AtmButton chip = new VietcombankTheme.AtmButton(
                    String.format("%,d", preset), SCREEN_BG, new Color(206, 234, 217),
                    VCB_DARK_GREEN, BORDER_LIGHT, 8);
            chip.setFont(font(12, true));
            chip.addActionListener(e -> {
                otherAmountField.setText(String.valueOf(preset));
                hideAlert(otherAmountError);
            });
            chips.add(chip);
        }
        top.add(chips);
        top.add(label("Lưu ý: Số tiền phải là bội số của 50,000 VND và ≤ "
                + formatMoney(ConfigLoader.getMaxWithdraw()), 11, TEXT_MUTED, false));
        top.add(otherAmountError);
        card.add(top, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 3, 10, 0));
        actions.setOpaque(false);
        VietcombankTheme.AtmButton backBtn = new VietcombankTheme.AtmButton(
                "← QUAY LẠI", SCREEN_ALT, new Color(216, 234, 224), VCB_DARK_GREEN, BORDER_LIGHT, 8);
        backBtn.addActionListener(e -> showScreen(CARD_WITHDRAW));

        VietcombankTheme.AtmButton clearBtn = new VietcombankTheme.AtmButton(
                "XÓA", new Color(255, 244, 214), new Color(255, 232, 175),
                new Color(145, 95, 0), new Color(235, 196, 95), 8);
        clearBtn.addActionListener(e -> {
            otherAmountField.setText("");
            hideAlert(otherAmountError);
        });

        VietcombankTheme.AtmButton okBtn = new VietcombankTheme.AtmButton(
                "TIẾP TỤC →", VCB_GREEN, VCB_GREEN_HOVER, Color.WHITE);
        okBtn.addActionListener(e -> submitOtherAmount());

        actions.add(backBtn);
        actions.add(clearBtn);
        actions.add(okBtn);
        card.add(actions, BorderLayout.SOUTH);

        centerWrap.add(card);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildConfirmReceiptScreen() {
        JPanel screen = createScreenBase(
                "XÁC NHẬN GIAO DỊCH & IN BIÊN LAI",
                "Quý khách có muốn in biên lai giấy cho giao dịch này không?");

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(10, 24, 14, 24));

        VietcombankTheme.RoundedPanel summary = new VietcombankTheme.RoundedPanel(12, CARD_BG, BORDER_LIGHT);
        summary.setLayout(new GridLayout(4, 2, 12, 8));
        summary.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));
        summary.add(label("Số tài khoản:", 13, TEXT_MUTED, false));
        summary.add(confirmAccLabel);
        summary.add(label("Chủ tài khoản:", 13, TEXT_MUTED, false));
        summary.add(confirmHolderLabel);
        summary.add(label("Số tiền rút:", 13, TEXT_MUTED, false));
        summary.add(confirmAmountLabel);
        summary.add(label("Phí giao dịch:", 13, TEXT_MUTED, false));
        summary.add(label("0 VND (Miễn phí Vietcombank)", 13, SUCCESS_TEXT, true));
        body.add(summary, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 18, 12));
        actions.setOpaque(false);
        actions.setPreferredSize(new Dimension(100, 118));
        actions.add(vcbMenuButton("◄   THAY ĐỔI SỐ TIỀN", true, false, () -> showScreen(CARD_WITHDRAW)));
        actions.add(vcbMenuButton("CÓ - IN BIÊN LAI   ►", false, true, () -> executeWithdrawal(true)));
        actions.add(vcbMenuButton("◄   HỦY GIAO DỊCH", true, false, () -> showScreen(CARD_MENU)));
        actions.add(vcbMenuButton("KHÔNG IN BIÊN LAI   ►", false, true, () -> executeWithdrawal(false)));
        body.add(actions, BorderLayout.SOUTH);

        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildResultScreen() {
        JPanel screen = createScreenBase(
                "KẾT QUẢ GIAO DỊCH RÚT TIỀN",
                "Xin vui lòng nhận tiền mặt và kiểm tra lại biên lai (nếu có)");

        JPanel body = new JPanel(new BorderLayout(14, 10));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(10, 20, 14, 20));

        // Ben trai: Thong tin chi tiet giao dich & menh gia tien tra ra
        VietcombankTheme.RoundedPanel leftCard = new VietcombankTheme.RoundedPanel(12, CARD_BG, BORDER_LIGHT);
        leftCard.setLayout(new BorderLayout(0, 10));
        leftCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        VietcombankTheme.RoundedPanel banner = new VietcombankTheme.RoundedPanel(8, SUCCESS_BG, new Color(150, 218, 175));
        banner.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 8));
        banner.add(resultTitleLabel);
        leftCard.add(banner, BorderLayout.NORTH);

        JPanel details = new JPanel(new GridLayout(4, 2, 8, 8));
        details.setOpaque(false);
        details.add(label("Mã giao dịch:", 12, TEXT_MUTED, false));
        details.add(resultTxnLabel);
        details.add(resultAmountTitleLabel);
        details.add(resultAmountLabel);
        details.add(label("Số dư còn lại:", 12, TEXT_MUTED, false));
        details.add(resultBalanceLabel);
        details.add(resultNotesTitleLabel);
        details.add(resultNotesLabel);
        leftCard.add(details, BorderLayout.CENTER);

        leftCard.add(resultReceiptPathLabel, BorderLayout.SOUTH);
        body.add(leftCard, BorderLayout.CENTER);

        // Ben phai: Xem truoc bien lai
        VietcombankTheme.RoundedPanel receiptCard = new VietcombankTheme.RoundedPanel(12, new Color(252, 253, 248), BORDER_LIGHT);
        receiptCard.setPreferredSize(new Dimension(330, 100));
        receiptCard.setLayout(new BorderLayout(0, 6));
        receiptCard.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        receiptCard.add(label("BIÊN LAI GIAO DỊCH", 11, VCB_DARK_GREEN, true), BorderLayout.NORTH);

        receiptPreviewArea.setEditable(false);
        receiptPreviewArea.setFont(new java.awt.Font("Consolas", java.awt.Font.PLAIN, 11));
        receiptPreviewArea.setBackground(new Color(252, 253, 248));
        receiptPreviewArea.setForeground(TEXT_DARK);
        JScrollPane scroll = new JScrollPane(receiptPreviewArea);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        receiptCard.add(scroll, BorderLayout.CENTER);
        body.add(receiptCard, BorderLayout.EAST);

        JPanel footer = new JPanel(new GridLayout(1, 2, 24, 0));
        footer.setOpaque(false);
        footer.add(vcbMenuButton("◄   GIAO DỊCH KHÁC", true, true, () -> showScreen(CARD_MENU)));
        footer.add(vcbMenuButton("TRẢ THẺ / KẾT THÚC   ►", false, false, this::logout));
        body.add(footer, BorderLayout.SOUTH);

        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildBalanceScreen() {
        JPanel screen = createScreenBase(
                "VẤN TIN SỐ DƯ TÀI KHOẢN",
                "Thông tin số dư khả dụng mới nhất từ hệ thống Vietcombank");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        card.setPreferredSize(new Dimension(540, 290));
        card.setLayout(new BorderLayout(0, 14));
        card.setBorder(BorderFactory.createEmptyBorder(20, 26, 20, 26));

        JPanel info = new JPanel(new GridLayout(5, 2, 10, 8));
        info.setOpaque(false);
        info.add(label("Chủ tài khoản:", 13, TEXT_MUTED, false));
        info.add(balHolderLabel);
        info.add(label("Số tài khoản:", 13, TEXT_MUTED, false));
        info.add(balNumberLabel);
        info.add(label("Loại tài khoản:", 13, TEXT_MUTED, false));
        info.add(balTypeLabel);
        info.add(label("Số dư khả dụng:", 13, TEXT_MUTED, false));
        info.add(balAmountLabel);
        info.add(label("Thời gian truy vấn:", 12, TEXT_MUTED, false));
        info.add(balTimeLabel);
        card.add(info, BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(1, 2, 14, 0));
        btns.setOpaque(false);
        btns.add(vcbMenuButton("◄   QUAY LẠI MENU", true, false, () -> showScreen(CARD_MENU)));
        btns.add(vcbMenuButton("RÚT TIỀN NGAY   ►", false, true, () -> showScreen(CARD_WITHDRAW)));
        card.add(btns, BorderLayout.SOUTH);

        centerWrap.add(card);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildHistoryScreen() {
        JPanel screen = createScreenBase(
                "SAO KÊ / LỊCH SỬ GIAO DỊCH",
                "Danh sách các giao dịch gần nhất của tài khoản đang đăng nhập");

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(10, 22, 14, 22));

        styleTable(historyTable);
        JScrollPane scroll = new JScrollPane(historyTable);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        body.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridLayout(1, 2, 24, 0));
        footer.setOpaque(false);
        footer.add(vcbMenuButton("◄   QUAY LẠI MENU", true, false, () -> showScreen(CARD_MENU)));
        footer.add(vcbMenuButton("LÀM MỚI SAO KÊ   ►", false, true, this::loadAccountHistory));
        body.add(footer, BorderLayout.SOUTH);

        screen.add(body, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildTransferScreen() {
        JPanel screen = createScreenBase(
                "CHUYỂN KHOẢN NỘI BỘ VIETCOMBANK",
                "Thực hiện giao dịch chuyển tiền an toàn (SQL Transaction / Atomic)");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        card.setPreferredSize(new Dimension(520, 305));
        card.setLayout(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(20, 26, 20, 26));

        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 8));
        fields.setOpaque(false);
        fields.add(label("SỐ TÀI KHOẢN NGƯỜI NHẬN", 11, TEXT_MUTED, true));
        styleInput(transferTargetField);
        fields.add(transferTargetField);

        fields.add(label("SỐ TIỀN CHUYỂN (VND)", 11, TEXT_MUTED, true));
        styleInput(transferAmountField);
        transferAmountField.addActionListener(e -> executeTransfer());
        fields.add(transferAmountField);

        fields.add(transferErrorBanner);
        card.add(fields, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridLayout(1, 2, 14, 0));
        footer.setOpaque(false);
        footer.add(vcbMenuButton("◄   QUAY LẠI", true, false, () -> showScreen(CARD_MENU)));
        footer.add(vcbMenuButton("XÁC NHẬN CHUYỂN   ►", false, true, this::executeTransfer));
        card.add(footer, BorderLayout.SOUTH);

        centerWrap.add(card);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private JPanel buildDepositScreen() {
        JPanel screen = createScreenBase(
                "NẠP TIỀN MẶT VÀO TÀI KHOẢN",
                "Đưa từng mệnh giá tiền vào khe hoặc chọn nhanh số tiền cần nạp");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        card.setPreferredSize(new Dimension(560, 355));
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);

        JPanel presetRow = new JPanel(new GridLayout(1, 4, 8, 0));
        presetRow.setOpaque(false);
        int[][] presets = {
                {500_000, 1, 0, 0, 0},
                {1_000_000, 2, 0, 0, 0},
                {2_000_000, 4, 0, 0, 0},
                {5_000_000, 10, 0, 0, 0}
        };
        for (int[] p : presets) {
            VietcombankTheme.AtmButton chip = new VietcombankTheme.AtmButton(
                    String.format("%,d", p[0]), SCREEN_BG, new Color(206, 234, 217),
                    VCB_DARK_GREEN, BORDER_LIGHT, 8);
            chip.setFont(font(12, true));
            chip.addActionListener(e -> {
                depNote500.setValue(p[1]);
                depNote200.setValue(p[2]);
                depNote100.setValue(p[3]);
                depNote50.setValue(p[4]);
                updateDepositTotalPreview();
            });
            presetRow.add(chip);
        }
        top.add(presetRow, BorderLayout.NORTH);

        JPanel spinnerGrid = new JPanel(new GridLayout(4, 2, 12, 8));
        spinnerGrid.setOpaque(false);
        addDepositSpinnerRow(spinnerGrid, "Số tờ 500,000 VND:", depNote500);
        addDepositSpinnerRow(spinnerGrid, "Số tờ 200,000 VND:", depNote200);
        addDepositSpinnerRow(spinnerGrid, "Số tờ 100,000 VND:", depNote100);
        addDepositSpinnerRow(spinnerGrid, "Số tờ 50,000 VND:", depNote50);
        top.add(spinnerGrid, BorderLayout.CENTER);

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        JPanel totalLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        totalLeft.setOpaque(false);
        totalLeft.add(label("Tổng tiền nạp: ", 13, TEXT_MUTED, true));
        totalLeft.add(depTotalLabel);
        totalRow.add(totalLeft, BorderLayout.WEST);

        depPrintReceiptCheck.setOpaque(false);
        depPrintReceiptCheck.setFont(font(12, false));
        depPrintReceiptCheck.setForeground(TEXT_DARK);
        totalRow.add(depPrintReceiptCheck, BorderLayout.EAST);

        JPanel summaryStack = new JPanel(new GridLayout(0, 1, 0, 4));
        summaryStack.setOpaque(false);
        summaryStack.add(totalRow);
        summaryStack.add(depErrorBanner);
        top.add(summaryStack, BorderLayout.SOUTH);

        card.add(top, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridLayout(1, 3, 10, 0));
        footer.setOpaque(false);
        footer.add(vcbMenuButton("◄   QUAY LẠI", true, false, () -> showScreen(CARD_MENU)));
        footer.add(vcbMenuButton("ĐẶT LẠI", true, false, this::resetDepositScreenFields));
        footer.add(vcbMenuButton("XÁC NHẬN NẠP   ►", false, true, this::executeDeposit));
        card.add(footer, BorderLayout.SOUTH);

        centerWrap.add(card);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private void addDepositSpinnerRow(JPanel grid, String title, JSpinner spinner) {
        grid.add(label(title, 12, TEXT_DARK, true));
        spinner.setFont(font(13, true));
        spinner.addChangeListener(e -> updateDepositTotalPreview());
        grid.add(spinner);
    }

    private void updateDepositTotalPreview() {
        long total = (Integer) depNote500.getValue() * 500_000L
                + (Integer) depNote200.getValue() * 200_000L
                + (Integer) depNote100.getValue() * 100_000L
                + (Integer) depNote50.getValue() * 50_000L;
        depTotalLabel.setText(formatMoney(total));
        hideAlert(depErrorBanner);
    }

    private void resetDepositScreenFields() {
        depNote500.setValue(0);
        depNote200.setValue(0);
        depNote100.setValue(0);
        depNote50.setValue(0);
        depPrintReceiptCheck.setSelected(true);
        updateDepositTotalPreview();
    }

    private void openDepositScreen() {
        resetDepositScreenFields();
        showScreen(CARD_DEPOSIT);
    }

    private JPanel buildChangePinScreen() {
        JPanel screen = createScreenBase(
                "ĐỔI MÃ PIN THẺ ATM",
                "Mã PIN mới phải gồm từ 4 đến 6 chữ số và khác mã PIN hiện tại");

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(14, CARD_BG, BORDER_LIGHT);
        card.setPreferredSize(new Dimension(520, 345));
        card.setLayout(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(18, 26, 18, 26));

        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 6));
        fields.setOpaque(false);
        fields.add(label("MÃ PIN HIỆN TẠI", 11, TEXT_MUTED, true));
        styleInput(oldPinField);
        fields.add(oldPinField);

        fields.add(label("MÃ PIN MỚI (4 - 6 CHỮ SỐ)", 11, TEXT_MUTED, true));
        styleInput(newPinField);
        fields.add(newPinField);

        fields.add(label("NHẬP LẠI MÃ PIN MỚI", 11, TEXT_MUTED, true));
        styleInput(confirmPinField);
        confirmPinField.addActionListener(e -> executeChangePin());
        fields.add(confirmPinField);

        fields.add(changePinErrorBanner);
        card.add(fields, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridLayout(1, 2, 14, 0));
        footer.setOpaque(false);
        footer.add(vcbMenuButton("◄   QUAY LẠI", true, false, () -> showScreen(CARD_MENU)));
        footer.add(vcbMenuButton("XÁC NHẬN ĐỔI PIN   ►", false, true, this::executeChangePin));
        card.add(footer, BorderLayout.SOUTH);

        centerWrap.add(card);
        screen.add(centerWrap, BorderLayout.CENTER);
        return screen;
    }

    private void openChangePinScreen() {
        oldPinField.setText("");
        newPinField.setText("");
        confirmPinField.setText("");
        hideAlert(changePinErrorBanner);
        showScreen(CARD_CHANGE_PIN);
    }

    private JPanel createScreenBase(String title, String subtitle) {
        JPanel screen = new JPanel(new BorderLayout());
        screen.setBackground(SCREEN_BG);

        JPanel topBanner = new JPanel(new GridLayout(2, 1, 0, 3));
        topBanner.setBackground(VCB_DARK_GREEN);
        topBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, VCB_GOLD),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        JLabel titleLbl = label(title, 17, Color.WHITE, true);
        titleLbl.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel subLbl = label(subtitle, 12, new Color(204, 236, 216), false);
        subLbl.setHorizontalAlignment(SwingConstants.CENTER);
        topBanner.add(titleLbl);
        topBanner.add(subLbl);

        screen.add(topBanner, BorderLayout.NORTH);
        return screen;
    }

    private VietcombankTheme.AtmButton vcbMenuButton(String text, boolean leftAlign, boolean primary, Runnable action) {
        Color bg = primary ? VCB_GREEN : Color.WHITE;
        Color hover = primary ? VCB_GREEN_HOVER : new Color(224, 242, 231);
        Color fg = primary ? Color.WHITE : VCB_DARK_GREEN;
        Color border = primary ? VCB_DARK_GREEN : VCB_GREEN;

        VietcombankTheme.AtmButton btn = new VietcombankTheme.AtmButton(text, bg, hover, fg, border, 10);
        btn.setFont(font(14, true));
        btn.setHorizontalAlignment(leftAlign ? SwingConstants.LEFT : SwingConstants.RIGHT);
        btn.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        btn.addActionListener(e -> action.run());
        return btn;
    }

    private JLabel createAlertBanner() {
        JLabel banner = label("", 12, ERROR_TEXT, true);
        banner.setOpaque(true);
        banner.setBackground(ERROR_BG);
        banner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(239, 154, 154)),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        banner.setVisible(false);
        return banner;
    }

    private void showAlert(JLabel banner, String message) {
        banner.setText("⚠  " + message);
        banner.setVisible(true);
        banner.revalidate();
        banner.repaint();
    }

    private void hideAlert(JLabel banner) {
        banner.setText("");
        banner.setVisible(false);
    }

    // ==================== DIEU HUONG CARDLAYOUT & BEZEL ====================

    private void switchToKiosk(String screenName) {
        currentMainCard = MAIN_KIOSK;
        mainLayout.show(mainCards, MAIN_KIOSK);
        headerAdminBtn.setText("Admin / Monitor");
        showScreen(screenName);
    }

    private void openAdminView() {
        currentMainCard = MAIN_ADMIN;
        mainLayout.show(mainCards, MAIN_ADMIN);
        headerAdminBtn.setText("← Màn hình ATM");
        loadAdminData();
    }

    private void toggleAdminView() {
        if (MAIN_ADMIN.equals(currentMainCard)) {
            switchToKiosk(currentAccount == null ? CARD_LOGIN : CARD_MENU);
        } else {
            openAdminView();
        }
    }

    private void showScreen(String name) {
        currentScreenCard = name;
        screenLayout.show(screenCards, name);
        bindBezelKeys(name);
        if (CARD_LOGIN.equals(name)) {
            activeInputField = accountField;
        } else if (CARD_OTHER_AMOUNT.equals(name)) {
            activeInputField = otherAmountField;
            SwingUtilities.invokeLater(otherAmountField::requestFocusInWindow);
        } else if (CARD_TRANSFER.equals(name)) {
            activeInputField = transferTargetField;
            SwingUtilities.invokeLater(transferTargetField::requestFocusInWindow);
        } else if (CARD_CHANGE_PIN.equals(name)) {
            activeInputField = oldPinField;
            SwingUtilities.invokeLater(oldPinField::requestFocusInWindow);
        }
    }

    private void bindBezelKeys(String card) {
        for (int i = 0; i < 4; i++) {
            leftBezelActions[i] = null;
            rightBezelActions[i] = null;
        }
        if (CARD_LOGIN.equals(card)) {
            leftBezelActions[3] = this::openAdminView;
            rightBezelActions[2] = this::login;
            rightBezelActions[3] = () -> {
                accountField.setText("");
                pinField.setText("");
                hideAlert(loginErrorBanner);
            };
        } else if (CARD_MENU.equals(card)) {
            leftBezelActions[0] = () -> showScreen(CARD_WITHDRAW);
            leftBezelActions[1] = this::openDepositScreen;
            leftBezelActions[2] = () -> {
                refreshBalance(false);
                showScreen(CARD_BALANCE);
            };
            leftBezelActions[3] = () -> {
                loadAccountHistory();
                showScreen(CARD_HISTORY);
            };

            rightBezelActions[0] = () -> {
                otherAmountField.setText("");
                hideAlert(otherAmountError);
                showScreen(CARD_OTHER_AMOUNT);
            };
            rightBezelActions[1] = () -> {
                transferTargetField.setText("");
                transferAmountField.setText("");
                hideAlert(transferErrorBanner);
                showScreen(CARD_TRANSFER);
            };
            rightBezelActions[2] = this::openChangePinScreen;
            rightBezelActions[3] = this::logout;
        } else if (CARD_WITHDRAW.equals(card)) {
            leftBezelActions[0] = () -> prepareWithdrawal(500_000);
            leftBezelActions[1] = () -> prepareWithdrawal(1_000_000);
            leftBezelActions[2] = () -> prepareWithdrawal(2_000_000);
            leftBezelActions[3] = () -> showScreen(CARD_MENU);

            rightBezelActions[0] = () -> prepareWithdrawal(3_000_000);
            rightBezelActions[1] = () -> prepareWithdrawal(5_000_000);
            rightBezelActions[2] = () -> {
                otherAmountField.setText("");
                hideAlert(otherAmountError);
                showScreen(CARD_OTHER_AMOUNT);
            };
            rightBezelActions[3] = () -> showScreen(CARD_MENU);
        } else if (CARD_OTHER_AMOUNT.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_WITHDRAW);
            rightBezelActions[2] = this::submitOtherAmount;
            rightBezelActions[3] = () -> {
                otherAmountField.setText("");
                hideAlert(otherAmountError);
            };
        } else if (CARD_CONFIRM_RECEIPT.equals(card)) {
            leftBezelActions[2] = () -> showScreen(CARD_WITHDRAW);
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[2] = () -> executeWithdrawal(true);
            rightBezelActions[3] = () -> executeWithdrawal(false);
        } else if (CARD_RESULT.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[3] = this::logout;
        } else if (CARD_BALANCE.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[3] = () -> showScreen(CARD_WITHDRAW);
        } else if (CARD_HISTORY.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[3] = this::loadAccountHistory;
        } else if (CARD_TRANSFER.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[3] = this::executeTransfer;
        } else if (CARD_DEPOSIT.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[2] = this::resetDepositScreenFields;
            rightBezelActions[3] = this::executeDeposit;
        } else if (CARD_CHANGE_PIN.equals(card)) {
            leftBezelActions[3] = () -> showScreen(CARD_MENU);
            rightBezelActions[3] = this::executeChangePin;
        }

        for (int i = 0; i < 4; i++) {
            leftBezelKeys[i].setEnabled(leftBezelActions[i] != null);
            rightBezelKeys[i].setEnabled(rightBezelActions[i] != null);
        }
    }

    private void handleHardwareEnter() {
        if (CARD_LOGIN.equals(currentScreenCard)) {
            login();
        } else if (CARD_OTHER_AMOUNT.equals(currentScreenCard)) {
            submitOtherAmount();
        } else if (CARD_CONFIRM_RECEIPT.equals(currentScreenCard)) {
            executeWithdrawal(true);
        } else if (CARD_TRANSFER.equals(currentScreenCard)) {
            executeTransfer();
        } else if (CARD_DEPOSIT.equals(currentScreenCard)) {
            executeDeposit();
        } else if (CARD_CHANGE_PIN.equals(currentScreenCard)) {
            executeChangePin();
        }
    }

    private void handleHardwareCancel() {
        if (CARD_LOGIN.equals(currentScreenCard)) {
            accountField.setText("");
            pinField.setText("");
            hideAlert(loginErrorBanner);
        } else if (CARD_MENU.equals(currentScreenCard) || CARD_RESULT.equals(currentScreenCard)) {
            logout();
        } else {
            showScreen(CARD_MENU);
        }
    }

    private void bindFocusTracking() {
        FocusAdapter tracker = new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (e.getComponent() instanceof JTextField) {
                    activeInputField = (JTextField) e.getComponent();
                }
            }
        };
        accountField.addFocusListener(tracker);
        pinField.addFocusListener(tracker);
        otherAmountField.addFocusListener(tracker);
        transferTargetField.addFocusListener(tracker);
        transferAmountField.addFocusListener(tracker);
        oldPinField.addFocusListener(tracker);
        newPinField.addFocusListener(tracker);
        confirmPinField.addFocusListener(tracker);
    }

    private void startClock() {
        clockLabel.setText(LocalDateTime.now().format(CLOCK_FMT));
        clockTimer = new Timer(1000, e -> clockLabel.setText(LocalDateTime.now().format(CLOCK_FMT)));
        clockTimer.start();
    }

    @Override
    public void dispose() {
        if (clockTimer != null) {
            clockTimer.stop();
        }
        if (demoMonitor != null) {
            demoMonitor.stop();
        }
        super.dispose();
    }

    // ==================== NGHIỆP VỤ & KẾT NỐI SERVICE / EXCEPTION ====================

    private void initializeDatabase() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                DatabaseManager.initDatabase();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    databaseReady = true;
                    loginButton.setEnabled(true);
                    connectionStatus.setText("●  MySQL đã kết nối");
                    connectionStatus.setForeground(new Color(172, 245, 198));
                    loginStatusLabel.setText("Sẵn sàng phục vụ quý khách • Có thể chọn nhanh TK mẫu bên trên");
                    loadAdminData();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Khởi tạo CSDL bị gián đoạn.");
                } catch (ExecutionException exception) {
                    connectionStatus.setText("●  Không kết nối được MySQL");
                    connectionStatus.setForeground(new Color(255, 175, 175));
                    loginStatusLabel.setText("Kiểm tra MySQL và cấu hình atm.properties.");
                    String errMsg = rootMessage(exception);
                    SystemLogger.logError("Khoi tao MySQL that bai: " + errMsg);
                    int choice = JOptionPane.showConfirmDialog(
                            ATMApplication.this,
                            "Không thể kết nối MySQL:\n" + errMsg
                                    + "\n\nBạn có muốn chuyển sang Chế độ Mô phỏng Offline (không cần MySQL) không?",
                            "Lỗi kết nối MySQL",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE);
                    if (choice == JOptionPane.YES_OPTION) {
                        activateDemoMode();
                    }
                }
            }
        }.execute();
    }

    private void login() {
        hideAlert(loginErrorBanner);
        if (!databaseReady) {
            showAlert(loginErrorBanner, "Hệ thống CSDL chưa sẵn sàng. Vui lòng đợi hoặc kiểm tra MySQL.");
            return;
        }
        String accountNumber = accountField.getText().trim();
        String pin = new String(pinField.getPassword()).trim();
        if (accountNumber.isEmpty() || pin.isEmpty()) {
            showAlert(loginErrorBanner, "Vui lòng nhập đầy đủ Số tài khoản và Mã PIN.");
            return;
        }
        runAsyncTask("Đang xác thực thẻ...", () -> {
            if (demoMode) {
                Account acc = findDemoAccount(accountNumber);
                if (acc == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản: " + accountNumber);
                }
                if (acc.isLocked()) {
                    throw new CardLockedException("Thẻ ATM của tài khoản " + accountNumber
                            + " đang bị khóa! Vui lòng mở khóa ở Admin / Monitor.");
                }
                if (!acc.getPin().equals(pin)) {
                    int attempts = acc.incrementFailedAttempts();
                    if (attempts >= 3) {
                        SystemLogger.logError("Khoa the (Offline Demo) do sai PIN 3 lan: " + accountNumber);
                        throw new CardLockedException("Bạn đã nhập sai mã PIN 3 lần liên tiếp! Thẻ "
                                + accountNumber + " đã bị khóa.");
                    }
                    int remaining = 3 - attempts;
                    throw new InvalidPinException("Mã PIN không chính xác! Bạn còn "
                            + remaining + " lần thử trước khi thẻ bị khóa.");
                }
                acc.setFailedAttempts(0);
                return acc;
            }
            return accountDAO.authenticate(accountNumber, pin);
        }, account -> {
            currentAccount = account;
            pinField.setText("");
            hardwarePanel.setCardInserted(true, account.getAccountNumber());
            hardwarePanel.resetDispenserStatus();
            updateCustomerHeader(account);
            loadAdminData();
            showScreen(CARD_MENU);
        }, ex -> {
            String msg = rootMessage(ex);
            showAlert(loginErrorBanner, msg);
            loadAdminData();
            showError(msg);
        });
    }

    private void refreshBalance(boolean showDialog) {
        if (currentAccount == null) {
            return;
        }
        runAsyncTask("Đang cập nhật số dư...", () -> {
            Account account = demoMode
                    ? findDemoAccount(currentAccount.getAccountNumber())
                    : accountDAO.findByAccountNumber(currentAccount.getAccountNumber());
            if (account == null) {
                throw new AccountNotFoundException("Không tìm thấy tài khoản trong hệ thống.");
            }
            return account;
        }, account -> {
            currentAccount = account;
            updateCustomerHeader(account);
            if (showDialog) {
                JOptionPane.showMessageDialog(this,
                        "Số dư khả dụng hiện tại: " + formatMoney(account.getBalance()),
                        "Thông tin số dư Vietcombank", JOptionPane.INFORMATION_MESSAGE);
            }
        }, ex -> showError(rootMessage(ex)));
    }

    private void submitOtherAmount() {
        hideAlert(otherAmountError);
        String raw = otherAmountField.getText().trim().replace(",", "").replace(".", "");
        long amount;
        try {
            amount = Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            String msg = new InvalidAmountException("Số tiền không hợp lệ. Vui lòng chỉ nhập chữ số.").getMessage();
            showAlert(otherAmountError, msg);
            return;
        }
        try {
            validateWithdrawAmount(amount);
            prepareWithdrawal(amount);
        } catch (InvalidAmountException ex) {
            showAlert(otherAmountError, ex.getMessage());
            showError(ex.getMessage());
        }
    }

    private void prepareWithdrawal(long amount) {
        try {
            validateWithdrawAmount(amount);
            pendingWithdrawAmount = amount;
            confirmAccLabel.setText(currentAccount.getAccountNumber());
            confirmHolderLabel.setText(currentAccount.getAccountHolder());
            confirmAmountLabel.setText(formatMoney(amount));
            showScreen(CARD_CONFIRM_RECEIPT);
        } catch (InvalidAmountException ex) {
            showError(ex.getMessage());
        }
    }

    private void validateWithdrawAmount(long amount) throws InvalidAmountException {
        if (amount <= 0) {
            throw new InvalidAmountException("Số tiền rút phải lớn hơn 0 VND.");
        }
        if (amount > ConfigLoader.getMaxWithdraw()) {
            throw new InvalidAmountException("Vượt hạn mức mỗi giao dịch ("
                    + formatMoney(ConfigLoader.getMaxWithdraw()) + ").");
        }
        if (amount % 50_000 != 0) {
            throw new InvalidAmountException("Số tiền rút phải là bội số của 50,000 VND.");
        }
    }

    private void executeWithdrawal(boolean printReceipt) {
        if (currentAccount == null) {
            return;
        }
        final long amount = pendingWithdrawAmount;
        runAsyncTask("Đang xử lý rút tiền...", () -> {
            validateWithdrawAmount(amount);
            String dateTime = LocalDateTime.now().format(TIME_FMT);
            String txnId = "VCB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            Account account;
            AtmVault vault;
            DispenseResult dispense;
            Transaction transaction;

            if (demoMode) {
                account = findDemoAccount(currentAccount.getAccountNumber());
                if (account == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản.");
                }
                vault = demoVault;
                dispense = atmService.withdrawCashWithBreakdown(account, vault, amount);
                transaction = new Transaction(txnId, account.getAccountNumber(), "WITHDRAW", amount, dateTime);
                demoTransactions.add(0, transaction);
                SystemLogger.logInfo("Rut tien (Offline Demo): " + account.getAccountNumber()
                        + " | -" + String.format("%,.0f VND", (double) amount)
                        + " | " + dispense.formatBreakdown());
            } else {
                AccountDAOImpl.WithdrawOutcome outcome = accountDAO.withdrawAtomic(
                        currentAccount.getAccountNumber(), amount, atmService, txnId, dateTime);
                account = outcome.getAccount();
                vault = outcome.getVault();
                dispense = outcome.getDispenseResult();
                transaction = outcome.getTransaction();
            }

            String receiptPath = null;
            String receiptContent = null;
            if (printReceipt) {
                try {
                    receiptPath = receiptExporter.exportReceipt(transaction, account.getBalance());
                    receiptContent = receiptExporter.readReceipt(receiptPath);
                } catch (IOException ex) {
                    SystemLogger.logError("Loi xuat bien lai: " + ex.getMessage());
                    receiptContent = buildFallbackReceipt(transaction, account.getBalance());
                }
            }
            return new WithdrawalResult(account, vault, transaction, dispense, receiptPath, receiptContent);
        }, res -> {
            currentAccount = res.account;
            updateCustomerHeader(res.account);
            populateResultScreen(res);
            hardwarePanel.pulseDispense(res.receiptContent != null);
            showScreen(CARD_RESULT);
            loadAdminData();
        }, ex -> {
            String msg = rootMessage(ex);
            SystemLogger.logError("Rut tien that bai: " + msg);
            showError(msg);
        });
    }

    private void executeTransfer() {
        hideAlert(transferErrorBanner);
        if (currentAccount == null) {
            return;
        }
        String targetAcc = transferTargetField.getText().trim();
        String rawAmount = transferAmountField.getText().trim().replace(",", "").replace(".", "");
        if (targetAcc.isEmpty() || rawAmount.isEmpty()) {
            showAlert(transferErrorBanner, "Vui lòng nhập đầy đủ Số tài khoản nhận và Số tiền.");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(rawAmount);
        } catch (NumberFormatException ex) {
            showAlert(transferErrorBanner, "Số tiền chuyển khoản không hợp lệ.");
            return;
        }

        runAsyncTask("Đang thực hiện chuyển khoản...", () -> {
            if (demoMode) {
                Account from = findDemoAccount(currentAccount.getAccountNumber());
                Account to = findDemoAccount(targetAcc);
                if (from == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản nguồn.");
                }
                if (to == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản nhận: " + targetAcc);
                }
                accountService.transfer(from, to, amount);
                String now = LocalDateTime.now().format(TIME_FMT);
                String baseId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                demoTransactions.add(0, new Transaction(
                        "VCB-" + baseId + "-IN", targetAcc, "TRANSFER_IN", amount, now));
                demoTransactions.add(0, new Transaction(
                        "VCB-" + baseId + "-OUT", from.getAccountNumber(), "TRANSFER_OUT", amount, now));
                SystemLogger.logInfo("Chuyen khoan (Offline Demo): " + from.getAccountNumber()
                        + " -> " + targetAcc + " | " + formatMoney(amount));
                return from;
            } else {
                accountDAO.transferAtomic(currentAccount.getAccountNumber(), targetAcc, amount);
                return accountDAO.findByAccountNumber(currentAccount.getAccountNumber());
            }
        }, updatedFrom -> {
            currentAccount = updatedFrom;
            updateCustomerHeader(updatedFrom);
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    "Chuyển khoản thành công!\nNgười nhận: " + targetAcc
                            + "\nSố tiền: " + formatMoney(amount)
                            + "\nSố dư mới: " + formatMoney(updatedFrom.getBalance()),
                    "Chuyển khoản Vietcombank", JOptionPane.INFORMATION_MESSAGE);
            showScreen(CARD_MENU);
        }, ex -> {
            String msg = rootMessage(ex);
            showAlert(transferErrorBanner, msg);
            showError(msg);
        });
    }

    private void executeDeposit() {
        hideAlert(depErrorBanner);
        if (currentAccount == null) {
            return;
        }
        final int n500 = (Integer) depNote500.getValue();
        final int n200 = (Integer) depNote200.getValue();
        final int n100 = (Integer) depNote100.getValue();
        final int n50 = (Integer) depNote50.getValue();
        final boolean printReceipt = depPrintReceiptCheck.isSelected();

        if (n500 + n200 + n100 + n50 <= 0) {
            showAlert(depErrorBanner, "Vui lòng chọn ít nhất một tờ tiền cần nạp vào tài khoản.");
            return;
        }

        runAsyncTask("Đang nạp tiền vào tài khoản...", () -> {
            String dateTime = LocalDateTime.now().format(TIME_FMT);
            String txnId = "VCB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            Account account;
            AtmVault vault;
            DispenseResult breakdown;
            Transaction transaction;

            if (demoMode) {
                account = findDemoAccount(currentAccount.getAccountNumber());
                if (account == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản.");
                }
                vault = demoVault;
                double totalAmount = atmService.depositCash(account, vault, n500, n200, n100, n50);
                breakdown = new DispenseResult(totalAmount, n500, n200, n100, n50, true);
                transaction = new Transaction(txnId, account.getAccountNumber(), "DEPOSIT", totalAmount, dateTime);
                demoTransactions.add(0, transaction);
                SystemLogger.logInfo("Nap tien TK (Offline Demo): " + account.getAccountNumber()
                        + " | +" + String.format("%,.0f VND", totalAmount)
                        + " | " + breakdown.formatBreakdown());
            } else {
                AccountDAOImpl.WithdrawOutcome outcome = accountDAO.depositAtomic(
                        currentAccount.getAccountNumber(), n500, n200, n100, n50, atmService, txnId, dateTime);
                account = outcome.getAccount();
                vault = outcome.getVault();
                breakdown = outcome.getDispenseResult();
                transaction = outcome.getTransaction();
            }

            String receiptPath = null;
            String receiptContent = null;
            if (printReceipt) {
                try {
                    receiptPath = receiptExporter.exportReceipt(transaction, account.getBalance());
                    receiptContent = receiptExporter.readReceipt(receiptPath);
                } catch (IOException ex) {
                    SystemLogger.logError("Loi xuat bien lai nap tien: " + ex.getMessage());
                    receiptContent = buildFallbackReceipt(transaction, account.getBalance());
                }
            }
            return new WithdrawalResult(account, vault, transaction, breakdown, receiptPath, receiptContent);
        }, res -> {
            currentAccount = res.account;
            updateCustomerHeader(res.account);
            populateResultScreen(res);
            hardwarePanel.pulseDispense(res.receiptContent != null);
            showScreen(CARD_RESULT);
            loadAdminData();
        }, ex -> {
            String msg = rootMessage(ex);
            showAlert(depErrorBanner, msg);
            SystemLogger.logError("Nap tien TK that bai: " + msg);
            showError(msg);
        });
    }

    private void executeChangePin() {
        hideAlert(changePinErrorBanner);
        if (currentAccount == null) {
            return;
        }
        String oldPin = new String(oldPinField.getPassword()).trim();
        String newPin = new String(newPinField.getPassword()).trim();
        String confirmPin = new String(confirmPinField.getPassword()).trim();

        if (oldPin.isEmpty() || newPin.isEmpty() || confirmPin.isEmpty()) {
            showAlert(changePinErrorBanner, "Vui lòng nhập đầy đủ mã PIN hiện tại và mã PIN mới.");
            return;
        }
        if (!newPin.equals(confirmPin)) {
            showAlert(changePinErrorBanner, "Mã PIN nhập lại không trùng khớp.");
            return;
        }

        runAsyncTask("Đang cập nhật mã PIN...", () -> {
            if (demoMode) {
                Account acc = findDemoAccount(currentAccount.getAccountNumber());
                if (acc == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản.");
                }
                accountService.changePin(acc, oldPin, newPin);
                SystemLogger.logInfo("Doi ma PIN (Offline Demo): " + acc.getAccountNumber());
                return acc;
            } else {
                accountDAO.changePin(currentAccount.getAccountNumber(), oldPin, newPin);
                return accountDAO.findByAccountNumber(currentAccount.getAccountNumber());
            }
        }, updated -> {
            currentAccount = updated;
            oldPinField.setText("");
            newPinField.setText("");
            confirmPinField.setText("");
            JOptionPane.showMessageDialog(this,
                    "Đổi mã PIN thành công cho thẻ " + updated.getAccountNumber() + "!",
                    "Đổi mã PIN Vietcombank", JOptionPane.INFORMATION_MESSAGE);
            showScreen(CARD_MENU);
        }, ex -> {
            String msg = rootMessage(ex);
            showAlert(changePinErrorBanner, msg);
            showError(msg);
        });
    }

    private void createCardAccount(String accountNumber, String holder, String type,
                                   String pin, double initialBalance) {
        runAsyncTask("Đang mở thẻ mới...", () -> {
            Account newAcc = "SAVINGS".equalsIgnoreCase(type)
                    ? new SavingsAccount(accountNumber, holder, initialBalance, pin)
                    : new CheckingAccount(accountNumber, holder, initialBalance, pin);
            if (demoMode) {
                if (accountNumber.isEmpty() || holder.isEmpty()) {
                    throw new TransactionFailedException("Số tài khoản và tên chủ thẻ không được để trống!");
                }
                if (!pin.matches("\\d{4,6}")) {
                    throw new InvalidPinException("Mã PIN phải gồm 4 đến 6 chữ số!");
                }
                if (initialBalance < 0) {
                    throw new InvalidAmountException("Số dư ban đầu không được âm!");
                }
                if (findDemoAccount(accountNumber) != null) {
                    throw new TransactionFailedException("Số tài khoản '" + accountNumber + "' đã tồn tại!");
                }
                demoAccounts.add(newAcc);
            } else {
                accountDAO.createAccount(newAcc);
            }
            return newAcc;
        }, created -> {
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    "Mở thẻ mới thành công!\nSố thẻ: " + created.getAccountNumber()
                            + "\nChủ thẻ: " + created.getAccountHolder(),
                    "Quản lý thẻ ATM", JOptionPane.INFORMATION_MESSAGE);
        }, ex -> showError(rootMessage(ex)));
    }

    private void toggleCardLock(String accountNumber, boolean currentlyLocked) {
        final boolean targetLocked = !currentlyLocked;
        runAsyncTask(targetLocked ? "Đang khóa thẻ..." : "Đang mở khóa thẻ...", () -> {
            if (demoMode) {
                Account acc = findDemoAccount(accountNumber);
                if (acc == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản: " + accountNumber);
                }
                if (targetLocked) {
                    acc.setLocked(true);
                    acc.setFailedAttempts(3);
                } else {
                    acc.resetSecurityState();
                }
            } else {
                accountDAO.setCardLocked(accountNumber, targetLocked);
            }
            return targetLocked;
        }, locked -> {
            if (locked && currentAccount != null && currentAccount.getAccountNumber().equals(accountNumber)) {
                logout();
            }
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    (locked ? "Đã KHÓA thẻ " : "Đã MỞ KHÓA thẻ ") + accountNumber + "!",
                    "Quản lý thẻ ATM", JOptionPane.INFORMATION_MESSAGE);
        }, ex -> showError(rootMessage(ex)));
    }

    private void resetCardPin(String accountNumber, String newPin) {
        runAsyncTask("Đang cấp lại mã PIN...", () -> {
            if (demoMode) {
                Account acc = findDemoAccount(accountNumber);
                if (acc == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản: " + accountNumber);
                }
                if (newPin == null || !newPin.matches("\\d{4,6}")) {
                    throw new InvalidPinException("Mã PIN mới phải gồm 4 đến 6 chữ số!");
                }
                acc.setPin(newPin);
                acc.resetSecurityState();
            } else {
                accountDAO.resetPin(accountNumber, newPin);
            }
            return accountNumber;
        }, accNum -> {
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    "Đã cấp lại mã PIN mới (và mở khóa nếu bị khóa) cho thẻ " + accNum + "!",
                    "Quản lý mã PIN", JOptionPane.INFORMATION_MESSAGE);
        }, ex -> showError(rootMessage(ex)));
    }

    private void deleteCardAccount(String accountNumber) {
        if (currentAccount != null && currentAccount.getAccountNumber().equals(accountNumber)) {
            showError("Không thể xóa thẻ đang đăng nhập phiên hiện tại. Vui lòng thoát thẻ trước.");
            return;
        }
        runAsyncTask("Đang xóa thẻ...", () -> {
            if (demoMode) {
                Account target = findDemoAccount(accountNumber);
                if (target == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản: " + accountNumber);
                }
                demoAccounts.remove(target);
            } else {
                accountDAO.delete(accountNumber);
            }
            return accountNumber;
        }, accNum -> {
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    "Đã xóa thẻ " + accNum + " khỏi hệ thống!",
                    "Quản lý thẻ ATM", JOptionPane.INFORMATION_MESSAGE);
        }, ex -> showError(rootMessage(ex)));
    }

    private void loadAccountHistory() {
        if (currentAccount == null) {
            return;
        }
        runAsyncTask("Đang tải sao kê...", () -> {
            if (demoMode) {
                List<Transaction> filtered = new ArrayList<>();
                for (Transaction t : demoTransactions) {
                    if (t.getAccountNumber().equals(currentAccount.getAccountNumber())) {
                        filtered.add(t);
                    }
                }
                return filtered;
            }
            return transactionDAO.findByAccountNumber(currentAccount.getAccountNumber());
        }, list -> {
            historyModel.setRowCount(0);
            for (Transaction t : list) {
                historyModel.addRow(new Object[]{
                        t.getTransactionId(),
                        t.getTransactionType(),
                        formatMoney(t.getAmount()),
                        t.getDateTime()
                });
            }
        }, ex -> showError(rootMessage(ex)));
    }

    private void depositCash(int n500, int n200, int n100, int n50) {
        if (n500 + n200 + n100 + n50 <= 0) {
            showError("Vui lòng nhập số lượng tờ tiền cần nạp vào két ATM.");
            return;
        }
        runAsyncTask("Đang nạp tiền vào két...", () -> {
            AtmVault vault = demoMode ? demoVault : vaultDAO.getVault();
            vault.addNotes(n500, n200, n100, n50);
            if (!demoMode) {
                vaultDAO.updateVault(vault);
            }
            return vault;
        }, vault -> {
            adminPanel.resetSpinners();
            adminPanel.updateVault(vault);
            loadAdminData();
            JOptionPane.showMessageDialog(this,
                    "Đã nạp tiền thành công!\nTổng quỹ két ATM hiện tại: " + formatMoney(vault.getTotalCash()),
                    "Nạp tiền két ATM", JOptionPane.INFORMATION_MESSAGE);
        }, ex -> showError(rootMessage(ex)));
    }

    private void loadAdminData() {
        if (!databaseReady || busy) {
            return;
        }
        if (demoMode) {
            adminPanel.updateAccounts(demoAccounts);
            adminPanel.updateTransactions(demoTransactions);
            adminPanel.updateVault(demoVault);
            adminPanel.setActiveThreads(0, Thread.activeCount());
            return;
        }
        runAsyncTask("Đang tải dữ liệu Admin...", () -> new AdminSnapshot(
                accountDAO.findAll(), transactionDAO.findAll(), vaultDAO.getVault()), snapshot -> {
            adminPanel.updateAccounts(snapshot.accounts);
            adminPanel.updateTransactions(snapshot.transactions);
            adminPanel.updateVault(snapshot.vault);
            adminPanel.setActiveThreads(0, Thread.activeCount());
        }, ex -> showError(rootMessage(ex)));
    }

    // ==================== DEMO 10 GIAO DICH DONG THOI (THREAD MONITOR) ====================

    private void runConcurrentDemo() {
        if (busy || demoExecutor != null) {
            return;
        }
        Account seed = currentAccount;
        runAsyncTask("Đang chuẩn bị 10 luồng kiểm thử...", () -> {
            if (demoMode) {
                return new AdminSnapshot(demoAccounts, demoTransactions, demoVault);
            }
            if (seed != null) {
                Account fresh = accountDAO.findByAccountNumber(seed.getAccountNumber());
                if (fresh == null) {
                    throw new AccountNotFoundException("Không tìm thấy tài khoản kiểm thử.");
                }
                return new AdminSnapshot(List.of(fresh), List.of(), vaultDAO.getVault());
            }
            List<Account> accounts = accountDAO.findAll();
            if (accounts.isEmpty()) {
                throw new AccountNotFoundException("Cần ít nhất một tài khoản trong CSDL để chạy demo.");
            }
            return new AdminSnapshot(accounts, List.of(), vaultDAO.getVault());
        }, this::startDemoThreads, ex -> showError(rootMessage(ex)));
    }

    private void startDemoThreads(AdminSnapshot snapshot) {
        Account source = snapshot.accounts.get(0);
        Account simulatedAccount = new CheckingAccount(
                source.getAccountNumber(), source.getAccountHolder(), source.getBalance());
        boolean hasNoteCounts = snapshot.vault.getCount500k() > 0 || snapshot.vault.getCount200k() > 0
                || snapshot.vault.getCount100k() > 0 || snapshot.vault.getCount50k() > 0;
        AtmVault simulatedVault = hasNoteCounts
                ? new AtmVault(snapshot.vault.getCount500k(), snapshot.vault.getCount200k(),
                        snapshot.vault.getCount100k(), snapshot.vault.getCount50k())
                : new AtmVault(snapshot.vault.getTotalCash());

        final int totalTasks = 10;
        AtomicInteger completed = new AtomicInteger(0);
        adminPanel.initDemoRows(totalTasks);
        adminPanel.setDemoRunning(true,
                "Đang chạy 10 giao dịch đồng thời trên bản sao TK " + source.getAccountNumber()
                        + " (Số dư ban đầu: " + formatMoney(source.getBalance()) + ")");
        SystemLogger.logInfo("Bat dau demo 10 luong rut tien dong thoi tren ban sao TK " + source.getAccountNumber());

        demoExecutor = Executors.newFixedThreadPool(10);
        demoMonitor = new Timer(120, e -> {
            int active = demoExecutor instanceof ThreadPoolExecutor
                    ? ((ThreadPoolExecutor) demoExecutor).getActiveCount() : 0;
            adminPanel.setActiveThreads(active, Thread.activeCount());
        });
        demoMonitor.start();

        for (int i = 0; i < totalTasks; i++) {
            final int rowIndex = i;
            final long amount = ThreadLocalRandom.current().nextInt(1, 11) * 50_000L;
            demoExecutor.submit(() -> {
                String threadName = Thread.currentThread().getName();
                SwingUtilities.invokeLater(() -> adminPanel.updateDemoRow(
                        rowIndex, threadName, "ĐANG CHẠY", amount, "Đang xin ReentrantLock qua TransactionLockManager"));

                try {
                    // Tao do tre nho de giang vien quan sat truc tiep danh sach Thread dang chay
                    Thread.sleep(ThreadLocalRandom.current().nextInt(220, 620));
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }

                String status;
                String detail;
                try {
                    DispenseResult dispense = atmService.withdrawCashWithBreakdown(
                            simulatedAccount, simulatedVault, amount);
                    status = "THÀNH CÔNG";
                    detail = dispense.formatBreakdown() + " | Còn: " + formatMoney(simulatedAccount.getBalance());
                    SystemLogger.logInfo("Demo luong rut thanh cong " + formatMoney(amount)
                            + " -> " + dispense.formatBreakdown());
                } catch (InvalidAmountException | InsufficientBalanceException
                         | InsufficientCashException | ConcurrencyLockException ex) {
                    status = "LỖI";
                    detail = ex.getClass().getSimpleName() + ": " + ex.getMessage();
                    SystemLogger.logError("Demo luong rut loi: " + detail);
                }

                final String finalStatus = status;
                final String finalDetail = detail;
                int doneCount = completed.incrementAndGet();
                SwingUtilities.invokeLater(() -> {
                    adminPanel.updateDemoRow(rowIndex, threadName, finalStatus, amount, finalDetail);
                    if (doneCount < totalTasks) {
                        adminPanel.setDemoRunning(true,
                                "Đang chạy đồng thời... Hoàn tất " + doneCount + "/" + totalTasks + " luồng");
                    }
                });
            });
        }

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                demoExecutor.shutdown();
                while (!demoExecutor.isTerminated()) {
                    Thread.sleep(60);
                }
                return null;
            }

            @Override
            protected void done() {
                if (demoMonitor != null) {
                    demoMonitor.stop();
                }
                demoExecutor = null;
                adminPanel.setActiveThreads(0, Thread.activeCount());
                adminPanel.setDemoRunning(false,
                        "Hoàn tất 10/10 luồng rút tiền • Số dư sau test: "
                                + formatMoney(simulatedAccount.getBalance())
                                + " • Két còn: " + formatMoney(simulatedVault.getTotalCash())
                                + " (Bản sao mô phỏng)");
                SystemLogger.logInfo("Hoan tat demo 10 luong rut tien dong thoi.");
            }
        }.execute();
    }

    private void runTransferDeadlockDemo() {
        if (busy || demoExecutor != null) {
            return;
        }

        final Account accA = new CheckingAccount("1001-TEST", "Tai khoan A", 10_000_000, "1234");
        final Account accB = new SavingsAccount("1002-TEST", "Tai khoan B", 10_000_000, "1234");
        final int totalThreads = 10;
        final int transfersPerThread = 10;
        final double stepAmount = 100_000;
        final AtomicInteger completed = new AtomicInteger(0);

        adminPanel.initDemoRows(totalThreads);
        adminPanel.setDemoRunning(true,
                "Đang chạy 10 luồng chuyển khoản chéo (50 lần A→B & 50 lần B→A) bằng Lock Ordering...");
        SystemLogger.logInfo("Bat dau demo chuyen khoan cheo chong Deadlock (Lock Ordering).");

        demoExecutor = Executors.newFixedThreadPool(totalThreads);
        demoMonitor = new Timer(120, e -> {
            int active = demoExecutor instanceof ThreadPoolExecutor
                    ? ((ThreadPoolExecutor) demoExecutor).getActiveCount() : 0;
            adminPanel.setActiveThreads(active, Thread.activeCount());
        });
        demoMonitor.start();

        for (int i = 0; i < totalThreads; i++) {
            final int rowIndex = i;
            final boolean forward = (i % 2 == 0);
            final String dirLabel = forward ? "A → B (10 lần)" : "B → A (10 lần)";
            demoExecutor.submit(() -> {
                String threadName = Thread.currentThread().getName();
                SwingUtilities.invokeLater(() -> adminPanel.updateDemoRow(
                        rowIndex, threadName, "ĐANG CHẠY", (long) (stepAmount * transfersPerThread),
                        "Đang chạy " + dirLabel + " (Lock Ordering)"));

                String status = "THÀNH CÔNG";
                String detail = "";
                try {
                    for (int step = 0; step < transfersPerThread; step++) {
                        if (forward) {
                            accountService.transfer(accA, accB, stepAmount);
                        } else {
                            accountService.transfer(accB, accA, stepAmount);
                        }
                        Thread.sleep(ThreadLocalRandom.current().nextInt(15, 45));
                    }
                    detail = dirLabel + " hoàn tất • A=" + formatMoney(accA.getBalance())
                            + ", B=" + formatMoney(accB.getBalance());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    status = "LỖI";
                    detail = "InterruptedException";
                } catch (InvalidAmountException | InsufficientBalanceException | ConcurrencyLockException ex) {
                    status = "LỖI";
                    detail = ex.getClass().getSimpleName() + ": " + ex.getMessage();
                    SystemLogger.logError("Loi demo chuyen khoan cheo: " + detail);
                }

                final String finalStatus = status;
                final String finalDetail = detail;
                int doneCount = completed.incrementAndGet();
                SwingUtilities.invokeLater(() -> {
                    adminPanel.updateDemoRow(rowIndex, threadName, finalStatus,
                            (long) (stepAmount * transfersPerThread), finalDetail);
                    if (doneCount < totalThreads) {
                        adminPanel.setDemoRunning(true,
                                "Đang chuyển khoản chéo... Hoàn tất " + doneCount + "/" + totalThreads + " luồng");
                    }
                });
            });
        }

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                demoExecutor.shutdown();
                while (!demoExecutor.isTerminated()) {
                    Thread.sleep(60);
                }
                return null;
            }

            @Override
            protected void done() {
                if (demoMonitor != null) {
                    demoMonitor.stop();
                }
                demoExecutor = null;
                double totalAfter = accA.getBalance() + accB.getBalance();
                adminPanel.setActiveThreads(0, Thread.activeCount());
                adminPanel.setDemoRunning(false,
                        "Không có Deadlock! Tổng A+B giữ nguyên: " + formatMoney(totalAfter)
                                + " (A=" + formatMoney(accA.getBalance())
                                + ", B=" + formatMoney(accB.getBalance()) + ")");
                SystemLogger.logInfo("Hoan tat demo chuyen khoan cheo: Khong Deadlock, Tong=" + totalAfter);
            }
        }.execute();
    }

    // ==================== CAP NHAT GIAO DIEN & TIEN ICH ====================

    private void updateCustomerHeader(Account account) {
        menuCustomerLabel.setText(account.getAccountHolder().toUpperCase());
        menuAccountLabel.setText("Số tài khoản: " + account.getAccountNumber() + "  •  "
                + account.getClass().getSimpleName().replace("Account", ""));

        balHolderLabel.setText(account.getAccountHolder());
        balNumberLabel.setText(account.getAccountNumber());
        balTypeLabel.setText(account.getClass().getSimpleName().replace("Account", ""));
        balAmountLabel.setText(formatMoney(account.getBalance()));
        balTimeLabel.setText(LocalDateTime.now().format(TIME_FMT));

        updateBalanceLabels();
    }

    private void updateBalanceLabels() {
        if (currentAccount == null) {
            menuBalanceLabel.setText("—");
            return;
        }
        menuBalanceLabel.setText(balanceVisible
                ? formatMoney(currentAccount.getBalance())
                : "•••,•••,••• VND");
    }

    private void populateResultScreen(WithdrawalResult res) {
        boolean isDeposit = "DEPOSIT".equalsIgnoreCase(res.transaction.getTransactionType());
        resultTitleLabel.setText(isDeposit ? "GIAO DỊCH NẠP TIỀN THÀNH CÔNG" : "GIAO DỊCH RÚT TIỀN THÀNH CÔNG");
        resultAmountTitleLabel.setText(isDeposit ? "Số tiền đã nạp:" : "Số tiền đã rút:");
        resultNotesTitleLabel.setText(isDeposit ? "Cơ cấu tiền nạp:" : "Cơ cấu tiền trả:");
        resultTxnLabel.setText(res.transaction.getTransactionId());
        resultAmountLabel.setText(formatMoney(res.transaction.getAmount()));
        resultBalanceLabel.setText(formatMoney(res.account.getBalance()));

        DispenseResult dispense = res.dispenseResult;
        int[] values = {500_000, 200_000, 100_000, 50_000};
        int[] counts = {
                dispense.getCount500k(), dispense.getCount200k(),
                dispense.getCount100k(), dispense.getCount50k()
        };
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (counts[i] > 0) {
                if (sb.length() > 0) {
                    sb.append("  |  ");
                }
                sb.append(String.format("%,d x %d tờ", values[i], counts[i]));
            }
        }
        resultNotesLabel.setText(sb.length() > 0 ? sb.toString() : dispense.formatBreakdown());

        if (res.receiptContent != null) {
            receiptPreviewArea.setText(res.receiptContent);
            receiptPreviewArea.setCaretPosition(0);
            resultReceiptPathLabel.setText(res.receiptPath != null
                    ? "Đã lưu biên lai: " + res.receiptPath : "Đã in biên lai mô phỏng");
        } else {
            receiptPreviewArea.setText(
                    "Quý khách đã chọn KHÔNG IN BIÊN LAI.\n\n"
                    + (isDeposit ? "Số tiền nạp : " : "Số tiền rút : ") + formatMoney(res.transaction.getAmount()) + "\n"
                    + "Số dư mới  : " + formatMoney(res.account.getBalance()) + "\n"
                    + "Cảm ơn quý khách đã sử dụng\n"
                    + "dịch vụ ATM Vietcombank!");
            resultReceiptPathLabel.setText("Bảo vệ môi trường — Không in hóa đơn giấy");
        }
    }

    private String buildFallbackReceipt(Transaction txn, double remainingBalance) {
        return "====================================\n"
                + "         VIETCOMBANK ATM            \n"
                + "====================================\n"
                + "May ATM : " + ConfigLoader.getAtmId() + "\n"
                + "Ma GD   : " + txn.getTransactionId() + "\n"
                + "Thoi gian: " + txn.getDateTime() + "\n"
                + "So TK   : " + txn.getAccountNumber() + "\n"
                + "So tien : " + formatMoney(txn.getAmount()) + "\n"
                + "So du   : " + formatMoney(remainingBalance) + "\n"
                + "====================================";
    }

    private void logout() {
        currentAccount = null;
        pendingWithdrawAmount = 0;
        accountField.setText(demoMode ? "1001" : "");
        pinField.setText(demoMode ? "1234" : "");
        hideAlert(loginErrorBanner);
        hardwarePanel.setCardInserted(false, "");
        hardwarePanel.resetDispenserStatus();
        showScreen(CARD_LOGIN);
    }

    private Account findDemoAccount(String accountNumber) {
        for (Account account : demoAccounts) {
            if (account.getAccountNumber().equals(accountNumber)) {
                return account;
            }
        }
        return null;
    }

    private <T> void runAsyncTask(String status, CheckedSupplier<T> task,
                                  Consumer<T> onSuccess, Consumer<Throwable> onError) {
        if (busy) {
            return;
        }
        busy = true;
        loginStatusLabel.setText(status);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.get();
            }

            @Override
            protected void done() {
                busy = false;
                loginStatusLabel.setText(databaseReady
                        ? (demoMode ? "Sẵn sàng • Tài khoản thử: 1001 / PIN: 1234" : "Sẵn sàng phục vụ quý khách")
                        : "Đang kết nối CSDL...");
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    onError.accept(exception);
                } catch (ExecutionException exception) {
                    onError.accept(exception);
                }
            }
        }.execute();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Thông báo lỗi Vietcombank ATM", JOptionPane.ERROR_MESSAGE);
    }

    private static String rootMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? "Đã xảy ra lỗi không xác định." : cause.getMessage();
    }

    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }

    private static class WithdrawalResult {
        final Account account;
        final AtmVault vault;
        final Transaction transaction;
        final DispenseResult dispenseResult;
        final String receiptPath;
        final String receiptContent;

        WithdrawalResult(Account account, AtmVault vault, Transaction transaction,
                         DispenseResult dispenseResult, String receiptPath, String receiptContent) {
            this.account = account;
            this.vault = vault;
            this.transaction = transaction;
            this.dispenseResult = dispenseResult;
            this.receiptPath = receiptPath;
            this.receiptContent = receiptContent;
        }
    }

    private static class AdminSnapshot {
        final List<Account> accounts;
        final List<Transaction> transactions;
        final AtmVault vault;

        AdminSnapshot(List<Account> accounts, List<Transaction> transactions, AtmVault vault) {
            this.accounts = accounts;
            this.transactions = transactions;
            this.vault = vault;
        }
    }
}
