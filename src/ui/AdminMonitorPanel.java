package ui;

import model.Account;
import model.AtmVault;
import model.Transaction;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

import static ui.VietcombankTheme.BORDER_LIGHT;
import static ui.VietcombankTheme.CARD_BG;
import static ui.VietcombankTheme.ERROR_BG;
import static ui.VietcombankTheme.ERROR_TEXT;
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
import static ui.VietcombankTheme.styleTable;

/**
 * Bang dieu khien Admin / Monitor:
 * - Quan ly the & ma PIN (mo the moi, khoa/mo khoa the, cap lai PIN, xoa the)
 * - Theo doi so luong to tien tung menh gia & nap them tien vao ket ATM
 * - Kich hoat kiem thu 10 luong rut tien & chuyen khoan cheo chong Deadlock
 */
public class AdminMonitorPanel extends JPanel {
    public interface Listener {
        void onRefresh();
        void onDepositNotes(int n500, int n200, int n100, int n50);
        void onRunConcurrentDemo();
        void onRunTransferDemo();
        void onCreateCard(String accountNumber, String holder, String type, String pin, double initialBalance);
        void onToggleLockCard(String accountNumber, boolean currentlyLocked);
        void onResetPin(String accountNumber, String newPin);
        void onDeleteCard(String accountNumber);
        void onBackToAtm();
    }

    private final JLabel totalCashValue = label("0 VND", 20, VCB_GREEN, true);
    private final JLabel activeThreadValue = label("0", 20, VCB_DARK_GREEN, true);
    private final JLabel threadSnapshotLabel = label("JVM Threads: 0", 11, TEXT_MUTED, false);
    private final JLabel demoStatusLabel = label("Chưa chạy kiểm thử đồng thời", 12, TEXT_MUTED, true);

    private final JLabel count500Label = label("0 tờ", 14, TEXT_DARK, true);
    private final JLabel count200Label = label("0 tờ", 14, TEXT_DARK, true);
    private final JLabel count100Label = label("0 tờ", 14, TEXT_DARK, true);
    private final JLabel count50Label = label("0 tờ", 14, TEXT_DARK, true);

    private final JLabel sub500Label = label("0 VND", 11, TEXT_MUTED, false);
    private final JLabel sub200Label = label("0 VND", 11, TEXT_MUTED, false);
    private final JLabel sub100Label = label("0 VND", 11, TEXT_MUTED, false);
    private final JLabel sub50Label = label("0 VND", 11, TEXT_MUTED, false);

    private final JProgressBar bar500 = cassetteBar();
    private final JProgressBar bar200 = cassetteBar();
    private final JProgressBar bar100 = cassetteBar();
    private final JProgressBar bar50 = cassetteBar();

    private final JSpinner note500 = noteSpinner();
    private final JSpinner note200 = noteSpinner();
    private final JSpinner note100 = noteSpinner();
    private final JSpinner note50 = noteSpinner();
    private final JLabel depositPreviewLabel = label("Tổng nạp: 0 VND", 12, VCB_GREEN, true);

    private final DefaultTableModel accountModel = readOnlyModel(
            "Số TK", "Chủ tài khoản", "Loại", "Trạng thái", "Số dư");
    private final DefaultTableModel transactionModel = readOnlyModel(
            "Mã GD", "Số TK", "Loại", "Số tiền", "Thời gian");
    private final DefaultTableModel threadModel = readOnlyModel(
            "STT", "Tên Thread", "Trạng thái", "Số tiền rút", "Kết quả / Exception");

    private final JTable accountTable = new JTable(accountModel);
    private final JTable transactionTable = new JTable(transactionModel);
    private final JTable threadTable = new JTable(threadModel);

    private final VietcombankTheme.AtmButton runDemoButton = new VietcombankTheme.AtmButton(
            "Test 10 luồng rút tiền", VCB_GREEN, VCB_GREEN_HOVER, Color.WHITE, VCB_DARK_GREEN, 8);
    private final VietcombankTheme.AtmButton runTransferDemoButton = new VietcombankTheme.AtmButton(
            "Test chuyển khoản chống Deadlock", VCB_DARK_GREEN, VCB_GREEN, Color.WHITE, VCB_DARK_GREEN, 8);
    private final VietcombankTheme.AtmButton depositButton = new VietcombankTheme.AtmButton(
            "Nạp tiền vào két", VCB_GREEN, VCB_GREEN_HOVER, Color.WHITE);
    private final VietcombankTheme.AtmButton quickRefillButton = new VietcombankTheme.AtmButton(
            "+10 tờ/loại", new Color(230, 244, 236), new Color(208, 235, 219), VCB_DARK_GREEN, BORDER_LIGHT, 8);

    private final Listener listener;

    public AdminMonitorPanel(Listener listener) {
        this.listener = listener;
        setBackground(SCREEN_BG);
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 18, 14, 18));

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout(12, 8));
        top.setOpaque(false);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        titleBox.add(label("BẢNG ĐIỀU KHIỂN ADMIN & QUẢN LÝ THẺ / KÉT TIỀN ATM", 18, VCB_DARK_GREEN, true));
        titleBox.add(label("Quản lý thẻ & mã PIN, nạp tiền két ATM và giám sát giao dịch đa luồng",
                12, TEXT_MUTED, false));
        top.add(titleBox, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        VietcombankTheme.AtmButton refreshBtn = new VietcombankTheme.AtmButton(
                "Làm mới dữ liệu", Color.WHITE, new Color(235, 245, 239), VCB_DARK_GREEN, BORDER_LIGHT, 8);
        refreshBtn.addActionListener(e -> listener.onRefresh());
        VietcombankTheme.AtmButton backBtn = new VietcombankTheme.AtmButton(
                "← Quay lại màn hình ATM", VCB_DARK_GREEN, VCB_GREEN, Color.WHITE);
        backBtn.addActionListener(e -> listener.onBackToAtm());
        actions.add(refreshBtn);
        actions.add(backBtn);
        top.add(actions, BorderLayout.EAST);

        JPanel metricsRow = new JPanel(new GridLayout(1, 6, 10, 0));
        metricsRow.setOpaque(false);
        metricsRow.add(summaryMetricCard("TỔNG TIỀN TRONG KÉT", totalCashValue,
                label("Khả dụng chi trả", 11, TEXT_MUTED, false)));
        metricsRow.add(cassetteCard("MỆNH GIÁ 500,000", count500Label, sub500Label, bar500));
        metricsRow.add(cassetteCard("MỆNH GIÁ 200,000", count200Label, sub200Label, bar200));
        metricsRow.add(cassetteCard("MỆNH GIÁ 100,000", count100Label, sub100Label, bar100));
        metricsRow.add(cassetteCard("MỆNH GIÁ 50,000", count50Label, sub50Label, bar50));
        metricsRow.add(summaryMetricCard("THREAD ĐANG CHẠY", activeThreadValue, threadSnapshotLabel));

        top.add(metricsRow, BorderLayout.SOUTH);
        return top;
    }

    private JPanel buildBody() {
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);

        JPanel tablesRow = new JPanel(new GridLayout(1, 2, 12, 0));
        tablesRow.setOpaque(false);
        tablesRow.setPreferredSize(new Dimension(100, 215));
        tablesRow.add(buildAccountManagementCard());
        tablesRow.add(buildTableCard("GIAO DỊCH GẦN ĐÂY", transactionTable));
        body.add(tablesRow, BorderLayout.NORTH);

        JPanel lower = new JPanel(new BorderLayout(12, 0));
        lower.setOpaque(false);
        lower.add(buildDepositCard(), BorderLayout.WEST);
        lower.add(buildThreadMonitorCard(), BorderLayout.CENTER);
        body.add(lower, BorderLayout.CENTER);

        return body;
    }

    private JPanel buildAccountManagementCard() {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        card.add(label("QUẢN LÝ THẺ & TÀI KHOẢN KHÁCH HÀNG", 11, VCB_DARK_GREEN, true), BorderLayout.NORTH);

        styleTable(accountTable);
        accountTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        accountTable.getColumnModel().getColumn(0).setPreferredWidth(58);
        accountTable.getColumnModel().getColumn(1).setPreferredWidth(120);
        accountTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        accountTable.getColumnModel().getColumn(3).setPreferredWidth(92);
        accountTable.getColumnModel().getColumn(4).setPreferredWidth(105);
        accountTable.getColumnModel().getColumn(3).setCellRenderer(new CardStatusRenderer());

        JScrollPane scroll = new JScrollPane(accountTable);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        card.add(scroll, BorderLayout.CENTER);

        JPanel cardActions = new JPanel(new GridLayout(1, 4, 6, 0));
        cardActions.setOpaque(false);

        VietcombankTheme.AtmButton createBtn = compactCardBtn("+ Mở thẻ", VCB_GREEN, VCB_GREEN_HOVER, Color.WHITE);
        VietcombankTheme.AtmButton lockBtn = compactCardBtn("Khóa/Mở thẻ", new Color(255, 244, 214),
                new Color(255, 232, 175), new Color(145, 95, 0));
        VietcombankTheme.AtmButton resetPinBtn = compactCardBtn("Cấp lại PIN", new Color(230, 244, 236),
                new Color(208, 235, 219), VCB_DARK_GREEN);
        VietcombankTheme.AtmButton deleteBtn = compactCardBtn("Xóa thẻ", ERROR_BG,
                new Color(255, 214, 218), ERROR_TEXT);

        createBtn.addActionListener(e -> showCreateCardDialog());
        lockBtn.addActionListener(e -> handleToggleLockSelected());
        resetPinBtn.addActionListener(e -> showResetPinDialog());
        deleteBtn.addActionListener(e -> handleDeleteSelected());

        cardActions.add(createBtn);
        cardActions.add(lockBtn);
        cardActions.add(resetPinBtn);
        cardActions.add(deleteBtn);
        card.add(cardActions, BorderLayout.SOUTH);

        return card;
    }

    private VietcombankTheme.AtmButton compactCardBtn(String text, Color bg, Color hover, Color fg) {
        VietcombankTheme.AtmButton btn = new VietcombankTheme.AtmButton(text, bg, hover, fg, BORDER_LIGHT, 6);
        btn.setFont(font(11, true));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
        return btn;
    }

    private void showCreateCardDialog() {
        JTextField accField = new JTextField();
        JTextField holderField = new JTextField();
        JComboBox<String> typeBox = new JComboBox<>(new String[]{"CHECKING", "SAVINGS"});
        JPasswordField pinField = new JPasswordField();
        JTextField balanceField = new JTextField("5000000");

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("Số tài khoản / Số thẻ:"));
        form.add(accField);
        form.add(new JLabel("Họ tên chủ thẻ:"));
        form.add(holderField);
        form.add(new JLabel("Loại tài khoản:"));
        form.add(typeBox);
        form.add(new JLabel("Mã PIN (4-6 chữ số):"));
        form.add(pinField);
        form.add(new JLabel("Số dư ban đầu (VND):"));
        form.add(balanceField);

        int res = JOptionPane.showConfirmDialog(this, form, "Mở thẻ ATM mới",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) {
            return;
        }

        double initialBalance;
        try {
            initialBalance = Double.parseDouble(balanceField.getText().trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Số dư ban đầu không hợp lệ!", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }

        listener.onCreateCard(
                accField.getText().trim(),
                holderField.getText().trim(),
                (String) typeBox.getSelectedItem(),
                new String(pinField.getPassword()).trim(),
                initialBalance);
    }

    private void handleToggleLockSelected() {
        int row = accountTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thẻ trong bảng để Khóa hoặc Mở khóa.",
                    "Chưa chọn thẻ", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String accNum = accountModel.getValueAt(row, 0).toString();
        String statusText = accountModel.getValueAt(row, 3).toString();
        boolean currentlyLocked = statusText.startsWith("Bị khóa");
        listener.onToggleLockCard(accNum, currentlyLocked);
    }

    private void showResetPinDialog() {
        int row = accountTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thẻ trong bảng để cấp lại mã PIN.",
                    "Chưa chọn thẻ", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String accNum = accountModel.getValueAt(row, 0).toString();
        JPasswordField newPinField = new JPasswordField();
        JPanel panel = new JPanel(new GridLayout(2, 1, 4, 4));
        panel.add(new JLabel("Nhập mã PIN mới (4-6 chữ số) cho thẻ " + accNum + ":"));
        panel.add(newPinField);

        int res = JOptionPane.showConfirmDialog(this, panel, "Cấp lại mã PIN",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res == JOptionPane.OK_OPTION) {
            listener.onResetPin(accNum, new String(newPinField.getPassword()).trim());
        }
    }

    private void handleDeleteSelected() {
        int row = accountTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một thẻ trong bảng để xóa.",
                    "Chưa chọn thẻ", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String accNum = accountModel.getValueAt(row, 0).toString();
        String holder = accountModel.getValueAt(row, 1).toString();
        int confirm = JOptionPane.showConfirmDialog(this,
                "Bạn có chắc chắn muốn xóa thẻ " + accNum + " (" + holder + ") không?",
                "Xác nhận xóa thẻ", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            listener.onDeleteCard(accNum);
        }
    }

    private JPanel summaryMetricCard(String title, JLabel mainVal, JLabel subVal) {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setLayout(new GridLayout(3, 1, 0, 2));
        card.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        card.add(label(title, 10, TEXT_MUTED, true));
        card.add(mainVal);
        card.add(subVal);
        return card;
    }

    private JPanel cassetteCard(String title, JLabel countLabel, JLabel subLabel, JProgressBar bar) {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setLayout(new BorderLayout(0, 3));
        card.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 1));
        top.setOpaque(false);
        top.add(label(title, 10, TEXT_MUTED, true));
        top.add(countLabel);

        card.add(top, BorderLayout.NORTH);
        card.add(subLabel, BorderLayout.CENTER);
        card.add(bar, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildTableCard(String title, JTable table) {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        card.add(label(title, 11, VCB_DARK_GREEN, true), BorderLayout.NORTH);
        styleTable(table);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildDepositCard() {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setPreferredSize(new Dimension(340, 220));
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(label("NẠP THÊM TIỀN VÀO KÉT ATM", 11, VCB_DARK_GREEN, true), BorderLayout.WEST);
        header.add(depositPreviewLabel, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(4, 2, 8, 6));
        grid.setOpaque(false);
        addSpinnerRow(grid, "Tờ 500,000 VND:", note500);
        addSpinnerRow(grid, "Tờ 200,000 VND:", note200);
        addSpinnerRow(grid, "Tờ 100,000 VND:", note100);
        addSpinnerRow(grid, "Tờ 50,000 VND:", note50);
        card.add(grid, BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new GridLayout(1, 2, 8, 0));
        btnRow.setOpaque(false);
        quickRefillButton.addActionListener(e -> {
            note500.setValue(10);
            note200.setValue(10);
            note100.setValue(10);
            note50.setValue(10);
            updateDepositPreview();
        });
        depositButton.addActionListener(e -> listener.onDepositNotes(
                (Integer) note500.getValue(),
                (Integer) note200.getValue(),
                (Integer) note100.getValue(),
                (Integer) note50.getValue()));
        btnRow.add(quickRefillButton);
        btnRow.add(depositButton);
        card.add(btnRow, BorderLayout.SOUTH);

        return card;
    }

    private void addSpinnerRow(JPanel grid, String title, JSpinner spinner) {
        grid.add(label(title, 12, TEXT_DARK, true));
        spinner.addChangeListener(e -> updateDepositPreview());
        grid.add(spinner);
    }

    private void updateDepositPreview() {
        long total = (Integer) note500.getValue() * 500_000L
                + (Integer) note200.getValue() * 200_000L
                + (Integer) note100.getValue() * 100_000L
                + (Integer) note50.getValue() * 50_000L;
        depositPreviewLabel.setText("Tổng nạp: " + formatMoney(total));
    }

    private JPanel buildThreadMonitorCard() {
        VietcombankTheme.RoundedPanel card = new VietcombankTheme.RoundedPanel(10, CARD_BG, BORDER_LIGHT);
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);

        JPanel leftInfo = new JPanel(new GridLayout(2, 1, 0, 2));
        leftInfo.setOpaque(false);
        leftInfo.add(label("GIÁM SÁT THREAD ĐANG CHẠY & KIỂM THỬ ĐỒNG THỜI", 11, VCB_DARK_GREEN, true));
        leftInfo.add(demoStatusLabel);
        top.add(leftInfo, BorderLayout.CENTER);

        JPanel demoButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        demoButtons.setOpaque(false);
        runDemoButton.setFont(font(12, true));
        runTransferDemoButton.setFont(font(12, true));
        runDemoButton.addActionListener(e -> listener.onRunConcurrentDemo());
        runTransferDemoButton.addActionListener(e -> listener.onRunTransferDemo());
        demoButtons.add(runDemoButton);
        demoButtons.add(runTransferDemoButton);
        top.add(demoButtons, BorderLayout.EAST);

        card.add(top, BorderLayout.NORTH);

        styleTable(threadTable);
        threadTable.setRowHeight(21);
        threadTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        threadTable.getColumnModel().getColumn(1).setPreferredWidth(155);
        threadTable.getColumnModel().getColumn(2).setPreferredWidth(105);
        threadTable.getColumnModel().getColumn(3).setPreferredWidth(105);
        threadTable.getColumnModel().getColumn(4).setPreferredWidth(230);
        threadTable.getColumnModel().getColumn(2).setCellRenderer(new ThreadStatusRenderer());

        JScrollPane scroll = new JScrollPane(threadTable);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    public void updateVault(AtmVault vault) {
        if (vault == null) {
            return;
        }
        totalCashValue.setText(formatMoney(vault.getTotalCash()));

        int c500 = vault.getCount500k();
        int c200 = vault.getCount200k();
        int c100 = vault.getCount100k();
        int c50 = vault.getCount50k();

        count500Label.setText(c500 + " tờ");
        count200Label.setText(c200 + " tờ");
        count100Label.setText(c100 + " tờ");
        count50Label.setText(c50 + " tờ");

        sub500Label.setText(formatMoney(c500 * 500_000L));
        sub200Label.setText(formatMoney(c200 * 200_000L));
        sub100Label.setText(formatMoney(c100 * 100_000L));
        sub50Label.setText(formatMoney(c50 * 50_000L));

        updateBar(bar500, c500);
        updateBar(bar200, c200);
        updateBar(bar100, c100);
        updateBar(bar50, c50);
    }

    private void updateBar(JProgressBar bar, int count) {
        bar.setValue(Math.min(100, count));
        bar.setForeground(count <= 3 ? ERROR_TEXT : (count <= 8 ? VCB_GOLD : VCB_LIME));
    }

    public void updateAccounts(List<Account> accounts) {
        accountModel.setRowCount(0);
        for (Account acc : accounts) {
            String statusText = acc.isLocked()
                    ? "Bị khóa"
                    : (acc.getFailedAttempts() > 0 ? "Hoạt động (" + acc.getFailedAttempts() + "/3)" : "Hoạt động");
            accountModel.addRow(new Object[]{
                    acc.getAccountNumber(),
                    acc.getAccountHolder(),
                    acc.getClass().getSimpleName().replace("Account", ""),
                    statusText,
                    formatMoney(acc.getBalance())
            });
        }
    }

    public void updateTransactions(List<Transaction> transactions) {
        transactionModel.setRowCount(0);
        int limit = Math.min(transactions.size(), 25);
        for (int i = 0; i < limit; i++) {
            Transaction txn = transactions.get(i);
            transactionModel.addRow(new Object[]{
                    txn.getTransactionId(),
                    txn.getAccountNumber(),
                    txn.getTransactionType(),
                    formatMoney(txn.getAmount()),
                    txn.getDateTime()
            });
        }
    }

    public void resetSpinners() {
        note500.setValue(0);
        note200.setValue(0);
        note100.setValue(0);
        note50.setValue(0);
        updateDepositPreview();
    }

    public void setActiveThreads(int poolActiveCount, int jvmThreadCount) {
        activeThreadValue.setText(String.valueOf(poolActiveCount));
        activeThreadValue.setForeground(poolActiveCount > 0 ? VCB_LIME : VCB_DARK_GREEN);
        threadSnapshotLabel.setText("JVM Threads: " + jvmThreadCount);
    }

    public void initDemoRows(int totalThreads) {
        threadModel.setRowCount(0);
        for (int i = 1; i <= totalThreads; i++) {
            threadModel.addRow(new Object[]{
                    "#" + i,
                    "Đang khởi tạo...",
                    "ĐANG CHỜ",
                    "—",
                    "Đang xếp hàng vào pool"
            });
        }
    }

    public void updateDemoRow(int rowIndex, String threadName, String status, long amount, String detail) {
        if (rowIndex < 0 || rowIndex >= threadModel.getRowCount()) {
            return;
        }
        threadModel.setValueAt(threadName, rowIndex, 1);
        threadModel.setValueAt(status, rowIndex, 2);
        threadModel.setValueAt(amount > 0 ? formatMoney(amount) : "—", rowIndex, 3);
        threadModel.setValueAt(detail, rowIndex, 4);
    }

    public void setDemoRunning(boolean running, String statusText) {
        runDemoButton.setEnabled(!running);
        runTransferDemoButton.setEnabled(!running);
        demoStatusLabel.setText(statusText);
        demoStatusLabel.setForeground(running ? VCB_GREEN : TEXT_MUTED);
    }

    private static JSpinner noteSpinner() {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(0, 0, 100_000, 1));
        spinner.setFont(font(12, true));
        spinner.setPreferredSize(new Dimension(90, 26));
        return spinner;
    }

    private static JProgressBar cassetteBar() {
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setPreferredSize(new Dimension(80, 7));
        bar.setBorderPainted(false);
        bar.setBackground(new Color(224, 236, 229));
        bar.setForeground(VCB_LIME);
        return bar;
    }

    private static class CardStatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            String text = value == null ? "" : value.toString();
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(font(11, true));
            if (!isSelected) {
                if (text.startsWith("Bị khóa")) {
                    comp.setBackground(ERROR_BG);
                    comp.setForeground(ERROR_TEXT);
                } else {
                    comp.setBackground(SUCCESS_BG);
                    comp.setForeground(SUCCESS_TEXT);
                }
            }
            return comp;
        }
    }

    private static class ThreadStatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            String text = value == null ? "" : value.toString();
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(font(11, true));
            if (!isSelected) {
                if ("THÀNH CÔNG".equals(text)) {
                    comp.setBackground(SUCCESS_BG);
                    comp.setForeground(SUCCESS_TEXT);
                } else if ("LỖI".equals(text)) {
                    comp.setBackground(ERROR_BG);
                    comp.setForeground(ERROR_TEXT);
                } else if ("ĐANG CHẠY".equals(text)) {
                    comp.setBackground(new Color(255, 248, 220));
                    comp.setForeground(new Color(168, 110, 0));
                } else {
                    comp.setBackground(Color.WHITE);
                    comp.setForeground(TEXT_MUTED);
                }
            }
            return comp;
        }
    }
}
