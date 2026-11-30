package ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Bang mau, font chu va cac component giao dien theo phong cach ATM Vietcombank.
 */
public final class VietcombankTheme {
    public static final Color VCB_GREEN = new Color(0, 107, 63);
    public static final Color VCB_GREEN_HOVER = new Color(0, 130, 77);
    public static final Color VCB_DARK_GREEN = new Color(0, 72, 42);
    public static final Color VCB_LIME = new Color(118, 184, 42);
    public static final Color VCB_GOLD = new Color(244, 180, 0);
    public static final Color VCB_GOLD_DARK = new Color(196, 138, 0);

    public static final Color SCREEN_BG = new Color(235, 245, 239);
    public static final Color SCREEN_ALT = new Color(245, 250, 247);
    public static final Color CARD_BG = Color.WHITE;
    public static final Color BORDER_LIGHT = new Color(194, 219, 204);

    public static final Color BEZEL_DARK = new Color(33, 44, 39);
    public static final Color BEZEL_MID = new Color(48, 63, 56);
    public static final Color BEZEL_KEY = new Color(214, 224, 219);
    public static final Color BEZEL_KEY_HOVER = new Color(233, 242, 237);

    public static final Color TEXT_DARK = new Color(18, 43, 31);
    public static final Color TEXT_MUTED = new Color(86, 110, 97);

    public static final Color ERROR_TEXT = new Color(183, 28, 28);
    public static final Color ERROR_BG = new Color(255, 235, 238);
    public static final Color SUCCESS_TEXT = new Color(0, 118, 62);
    public static final Color SUCCESS_BG = new Color(225, 245, 232);

    public static final String FONT_FAMILY = "Segoe UI";

    private VietcombankTheme() {
    }

    public static Font font(int size, boolean bold) {
        return new Font(FONT_FAMILY, bold ? Font.BOLD : Font.PLAIN, size);
    }

    public static JLabel label(String text, int size, Color color, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(font(size, bold));
        label.setForeground(color);
        return label;
    }

    public static String formatMoney(double amount) {
        return String.format("%,.0f VND", amount);
    }

    public static String formatMoney(long amount) {
        return String.format("%,d VND", amount);
    }

    public static void styleInput(JComponent field) {
        field.setBackground(Color.WHITE);
        field.setForeground(TEXT_DARK);
        field.setFont(font(15, true));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 2, true),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
    }

    public static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static void styleTable(JTable table) {
        table.setBackground(Color.WHITE);
        table.setForeground(TEXT_DARK);
        table.setFont(font(12, false));
        table.setGridColor(new Color(224, 236, 229));
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(214, 238, 224));
        table.setSelectionForeground(TEXT_DARK);
        table.getTableHeader().setBackground(VCB_GREEN);
        table.getTableHeader().setForeground(Color.WHITE);
        table.getTableHeader().setFont(font(12, true));
        table.getTableHeader().setReorderingAllowed(false);

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component comp = super.getTableCellRendererComponent(
                        tbl, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    comp.setBackground(row % 2 == 0 ? Color.WHITE : new Color(245, 250, 247));
                }
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                return comp;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);
    }

    /**
     * Panel co bo goc va vien tuy chon.
     */
    public static class RoundedPanel extends JPanel {
        private final int radius;
        private Color borderColor;

        public RoundedPanel(int radius, Color background, Color borderColor) {
            this.radius = radius;
            this.borderColor = borderColor;
            setBackground(background);
            setOpaque(false);
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(getBackground());
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, radius, radius));
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1.3f));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, radius, radius));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Nut bam phong cach man hinh ATM Vietcombank (co mau chu dao, hieu ung hover va bo goc).
     */
    public static class AtmButton extends JButton {
        private Color normalBg;
        private Color hoverBg;
        private Color borderCol;
        private boolean hovered;
        private final int radius;

        public AtmButton(String text, Color background, Color hoverBackground, Color foreground) {
            this(text, background, hoverBackground, foreground, null, 10);
        }

        public AtmButton(String text, Color background, Color hoverBackground,
                Color foreground, Color borderColor, int radius) {
            super(text);
            this.normalBg = background;
            this.hoverBg = hoverBackground;
            this.borderCol = borderColor;
            this.radius = radius;
            setForeground(foreground);
            setFont(font(13, true));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        public void setColors(Color background, Color hoverBackground, Color foreground, Color borderColor) {
            this.normalBg = background;
            this.hoverBg = hoverBackground;
            this.borderCol = borderColor;
            setForeground(foreground);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            Color fill = !isEnabled()
                    ? new Color(195, 208, 200)
                    : (getModel().isPressed() ? hoverBg.darker() : (hovered ? hoverBg : normalBg));
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, radius, radius));
            if (borderCol != null) {
                g2.setColor(borderCol);
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, radius, radius));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Phim chuc nang vat ly gan 2 ben man hinh ATM.
     */
    public static class BezelKeyButton extends JButton {
        private boolean hovered;

        public BezelKeyButton(boolean leftSide) {
            super(leftSide ? "►" : "◄");
            setFont(font(15, true));
            setForeground(VCB_DARK_GREEN);
            setPreferredSize(new Dimension(48, 46));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setHorizontalAlignment(SwingConstants.CENTER);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            Color top = !isEnabled() ? new Color(110, 122, 116)
                    : (getModel().isPressed() ? new Color(175, 190, 182)
                    : (hovered ? BEZEL_KEY_HOVER : BEZEL_KEY));
            Color bottom = !isEnabled() ? new Color(88, 98, 93) : new Color(165, 180, 172);
            g2.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
            g2.fill(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 8, 8));
            g2.setColor(new Color(95, 112, 103));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 8, 8));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Ve logo Vietcombank (bieu tuong chiec la chu V + chu Vietcombank).
     */
    public static class VietcombankLogo extends JPanel {
        private final boolean showTagline;

        public VietcombankLogo(boolean showTagline) {
            this.showTagline = showTagline;
            setOpaque(false);
            setPreferredSize(new Dimension(showTagline ? 270 : 210, showTagline ? 46 : 36));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Hinh tron nen trang nhe cho bieu tuong la V
            int size = 34;
            int yOff = (getHeight() - size) / 2;
            g2.setColor(Color.WHITE);
            g2.fillOval(2, yOff, size, size);

            // Canh trai chu V (mau xanh la sang Vietcombank)
            Path2D leftLeaf = new Path2D.Double();
            leftLeaf.moveTo(10, yOff + 10);
            leftLeaf.curveTo(12, yOff + 17, 15, yOff + 23, 19, yOff + 27);
            leftLeaf.curveTo(17, yOff + 20, 15, yOff + 14, 14, yOff + 9);
            leftLeaf.closePath();
            g2.setPaint(new GradientPaint(10, yOff + 9, VCB_LIME, 19, yOff + 27, VCB_GREEN));
            g2.fill(leftLeaf);

            // Canh phai chu V (hinh la vut len dac trung)
            Path2D rightLeaf = new Path2D.Double();
            rightLeaf.moveTo(19, yOff + 27);
            rightLeaf.curveTo(23, yOff + 21, 27, yOff + 14, 29, yOff + 7);
            rightLeaf.curveTo(24, yOff + 10, 21, yOff + 16, 18, yOff + 22);
            rightLeaf.closePath();
            g2.setPaint(new GradientPaint(18, yOff + 27, VCB_GREEN, 29, yOff + 7, VCB_LIME));
            g2.fill(rightLeaf);

            // Chu Vietcombank
            g2.setColor(Color.WHITE);
            g2.setFont(new Font(FONT_FAMILY, Font.BOLD, 21));
            g2.drawString("Vietcombank", 44, showTagline ? yOff + 20 : yOff + 24);

            if (showTagline) {
                g2.setColor(new Color(208, 240, 220));
                g2.setFont(new Font(FONT_FAMILY, Font.PLAIN, 10));
                g2.drawString("Chung niềm tin vững tương lai", 45, yOff + 34);
            }
            g2.dispose();
        }
    }
}
