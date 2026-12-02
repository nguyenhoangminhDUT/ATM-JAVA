package model;

/**
 * Ket qua chi tiet cua thuat toan chia tien thong minh theo tung menh gia.
 */
public class DispenseResult {
    private final double totalAmount;
    private final int count500k;
    private final int count200k;
    private final int count100k;
    private final int count50k;
    private final boolean denominationTracked;

    public DispenseResult(double totalAmount, int count500k, int count200k,
                          int count100k, int count50k, boolean denominationTracked) {
        this.totalAmount = totalAmount;
        this.count500k = count500k;
        this.count200k = count200k;
        this.count100k = count100k;
        this.count50k = count50k;
        this.denominationTracked = denominationTracked;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public int getCount500k() {
        return count500k;
    }

    public int getCount200k() {
        return count200k;
    }

    public int getCount100k() {
        return count100k;
    }

    public int getCount50k() {
        return count50k;
    }

    public boolean isDenominationTracked() {
        return denominationTracked;
    }

    public int getTotalNotes() {
        return count500k + count200k + count100k + count50k;
    }

    public String formatBreakdown() {
        if (!denominationTracked) {
            return String.format("%,.0f VND (khong theo doi menh gia)", totalAmount);
        }
        StringBuilder sb = new StringBuilder();
        appendPart(sb, "500k", count500k);
        appendPart(sb, "200k", count200k);
        appendPart(sb, "100k", count100k);
        appendPart(sb, "50k", count50k);
        return sb.toString();
    }

    private void appendPart(StringBuilder sb, String label, int count) {
        if (count > 0) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(count).append("x").append(label);
        }
    }

    @Override
    public String toString() {
        return String.format("%,.0f VND [%s]", totalAmount, formatBreakdown());
    }
}
