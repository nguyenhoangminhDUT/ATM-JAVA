package ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.function.Supplier;

import static ui.VietcombankTheme.BEZEL_DARK;
import static ui.VietcombankTheme.BEZEL_MID;
import static ui.VietcombankTheme.VCB_GOLD;
import static ui.VietcombankTheme.VCB_GREEN;
import static ui.VietcombankTheme.VCB_GREEN_HOVER;
import static ui.VietcombankTheme.VCB_LIME;
import static ui.VietcombankTheme.font;
import static ui.VietcombankTheme.label;

/**
 * Phan cung mo phong phia duoi man hinh ATM Vietcombank:
 * Khe doc the, ban phim so (Numpad), khe nhan tien mat va khe in bien lai.
 */
public class AtmHardwarePanel extends JPanel {
    private final JLabel cardLed = new JLabel("●");
    private final JLabel cardStatus = label("CHỜ ĐƯA THẺ VÀO", 11, new Color(210, 228, 218), true);
    private final JLabel cashLed = new JLabel("●");
    private final JLabel cashStatus = label("KHE TRẢ TIỀN SẴN SÀNG", 11, new Color(210, 228, 218), true);
    private final JLabel receiptLed = new JLabel("●");
    private final JLabel receiptStatus = label("KHE BIÊN LAI SẴN SÀNG", 11, new Color(210, 228, 218), true);

    private final Supplier<JTextField> activeFieldSupplier;
    private final Runnable onEnter;
    private final Runnable onCancel;
    private Timer pulseTimer;

    public AtmHardwarePanel(Supplier<JTextField> activeFieldSupplier, Runnable onEnter, Runnable onCancel) {
        this.activeFieldSupplier = activeFieldSupplier;
        this.onEnter = onEnter;
        this.onCancel = onCancel;

        setBackground(BEZEL_DARK);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, new Color(62, 80, 71)),
                BorderFactory.createEmptyBorder(10, 18, 12, 18)));
        setLayout(new BorderLayout(16, 0));

        add(buildCardSlotPanel(), BorderLayout.WEST);
        add(buildKeypadPanel(), BorderLayout.CENTER);
        add(buildDispenserPanel(), BorderLayout.EAST);
    }

    private JPanel buildCardSlotPanel() {
        JPanel box = slotContainer("KHE ĐỌC THẺ ATM", cardLed, cardStatus);
        box.setPreferredSize(new Dimension(250, 128));
        cardLed.setForeground(VCB_GOLD);
        return box;
    }

    private JPanel buildDispenserPanel() {
        JPanel wrapper = new JPanel(new GridLayout(2, 1, 0, 8));
        wrapper.setOpaque(false);
        wrapper.setPreferredSize(new Dimension(255, 128));
        cashLed.setForeground(new Color(120, 145, 132));
        receiptLed.setForeground(new Color(120, 145, 132));
        wrapper.add(slotContainer("KHE NHẬN TIỀN MẶT", cashLed, cashStatus));
        wrapper.add(slotContainer("KHE IN BIÊN LAI", receiptLed, receiptStatus));
        return wrapper;
    }

    private JPanel slotContainer(String title, JLabel led, JLabel status) {
        VietcombankTheme.RoundedPanel box = new VietcombankTheme.RoundedPanel(10, BEZEL_MID, new Color(75, 95, 85));
        box.setLayout(new BorderLayout(8, 6));
        box.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(label(title, 10, new Color(166, 192, 178), true), BorderLayout.WEST);
        led.setFont(font(14, true));
        top.add(led, BorderLayout.EAST);
        box.add(top, BorderLayout.NORTH);

        // Mo phong khe vat ly (hinh khe ngang gon gang)
        JPanel slotCenter = new JPanel(new BorderLayout());
        slotCenter.setOpaque(false);
        slotCenter.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        JPanel slotBar = new JPanel();
        slotBar.setBackground(new Color(14, 20, 17));
        slotBar.setPreferredSize(new Dimension(100, 10));
        slotBar.setBorder(BorderFactory.createLineBorder(new Color(95, 118, 106)));
        slotCenter.add(slotBar, BorderLayout.CENTER);
        box.add(slotCenter, BorderLayout.CENTER);

        status.setHorizontalAlignment(SwingConstants.LEFT);
        box.add(status, BorderLayout.SOUTH);
        return box;
    }

    private JPanel buildKeypadPanel() {
        VietcombankTheme.RoundedPanel holder = new VietcombankTheme.RoundedPanel(10, BEZEL_MID, new Color(75, 95, 85));
        holder.setLayout(new GridLayout(4, 4, 6, 6));
        holder.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        String[] keys = {
                "1", "2", "3", "HỦY",
                "4", "5", "6", "XÓA",
                "7", "8", "9", "ĐỒNG Ý",
                "000", "0", "00", "←"
        };

        for (String key : keys) {
            VietcombankTheme.AtmButton btn = createKeypadButton(key);
            holder.add(btn);
        }
        return holder;
    }

    private VietcombankTheme.AtmButton createKeypadButton(String key) {
        Color bg;
        Color hover;
        Color fg = Color.WHITE;
        if ("HỦY".equals(key)) {
            bg = new Color(186, 45, 45);
            hover = new Color(214, 60, 60);
        } else if ("XÓA".equals(key)) {
            bg = new Color(217, 152, 0);
            hover = new Color(240, 172, 12);
        } else if ("ĐỒNG Ý".equals(key)) {
            bg = VCB_GREEN;
            hover = VCB_GREEN_HOVER;
        } else {
            bg = new Color(236, 242, 239);
            hover = Color.WHITE;
            fg = new Color(20, 42, 32);
        }

        VietcombankTheme.AtmButton btn = new VietcombankTheme.AtmButton(
                key, bg, hover, fg, new Color(80, 98, 89), 6);
        btn.setFont(font(12, true));
        btn.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        btn.addActionListener(e -> handleKeyPress(key));
        return btn;
    }

    private void handleKeyPress(String key) {
        if ("HỦY".equals(key)) {
            if (onCancel != null) {
                onCancel.run();
            }
            return;
        }
        if ("ĐỒNG Ý".equals(key)) {
            if (onEnter != null) {
                onEnter.run();
            }
            return;
        }
        JTextField field = activeFieldSupplier != null ? activeFieldSupplier.get() : null;
        if (field == null || !field.isEnabled() || !field.isEditable()) {
            return;
        }
        String current = (field instanceof JPasswordField)
                ? new String(((JPasswordField) field).getPassword())
                : field.getText();

        if ("XÓA".equals(key)) {
            field.setText("");
        } else if ("←".equals(key)) {
            if (!current.isEmpty()) {
                field.setText(current.substring(0, current.length() - 1));
            }
        } else {
            field.setText(current + key);
        }
        field.requestFocusInWindow();
    }

    public void setCardInserted(boolean inserted, String accountNumber) {
        if (inserted) {
            cardLed.setForeground(VCB_LIME);
            cardStatus.setText("ĐÃ NHẬN THẺ • TK " + accountNumber);
            cardStatus.setForeground(new Color(172, 245, 198));
        } else {
            cardLed.setForeground(VCB_GOLD);
            cardStatus.setText("CHỜ ĐƯA THẺ VÀO");
            cardStatus.setForeground(new Color(210, 228, 218));
        }
    }

    public void pulseDispense(boolean printedReceipt) {
        if (pulseTimer != null && pulseTimer.isRunning()) {
            pulseTimer.stop();
        }
        cashStatus.setText("MỜI NHẬN TIỀN TẠI KHE!");
        cashStatus.setForeground(new Color(172, 245, 198));
        cashLed.setForeground(VCB_LIME);

        if (printedReceipt) {
            receiptStatus.setText("ĐÃ IN BIÊN LAI GIAO DỊCH");
            receiptStatus.setForeground(new Color(172, 245, 198));
            receiptLed.setForeground(VCB_LIME);
        } else {
            receiptStatus.setText("KHÔNG IN BIÊN LAI");
            receiptStatus.setForeground(new Color(210, 228, 218));
            receiptLed.setForeground(new Color(120, 145, 132));
        }

        final int[] ticks = {0};
        pulseTimer = new Timer(350, e -> {
            ticks[0]++;
            boolean on = ticks[0] % 2 == 0;
            cashLed.setForeground(on ? VCB_LIME : VCB_DARK_GREEN_LED);
            if (printedReceipt) {
                receiptLed.setForeground(on ? VCB_LIME : VCB_DARK_GREEN_LED);
            }
            if (ticks[0] >= 12) {
                pulseTimer.stop();
                resetDispenserStatus();
            }
        });
        pulseTimer.start();
    }

    public void resetDispenserStatus() {
        if (pulseTimer != null && pulseTimer.isRunning()) {
            pulseTimer.stop();
        }
        cashLed.setForeground(new Color(120, 145, 132));
        cashStatus.setText("KHE TRẢ TIỀN SẴN SÀNG");
        cashStatus.setForeground(new Color(210, 228, 218));
        receiptLed.setForeground(new Color(120, 145, 132));
        receiptStatus.setText("KHE BIÊN LAI SẴN SÀNG");
        receiptStatus.setForeground(new Color(210, 228, 218));
    }

    private static final Color VCB_DARK_GREEN_LED = new Color(32, 92, 58);
}
