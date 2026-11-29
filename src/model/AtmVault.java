package model;

public class AtmVault {

    // Attributes
    private double totalCash;
    private int count500k;
    private int count200k;
    private int count100k;
    private int count50k;

    // Constructor 1 tham so (giu tuong thich voi code cu)
    public AtmVault(double totalCash) {
        this.totalCash = totalCash;
    }

    // Constructor day du menh gia tien trong ket ATM (500k, 200k, 100k, 50k)
    public AtmVault(int count500k, int count200k, int count100k, int count50k) {
        this.count500k = count500k;
        this.count200k = count200k;
        this.count100k = count100k;
        this.count50k = count50k;
        recalculateTotal();
    }

    public void recalculateTotal() {
        this.totalCash = count500k * 500000.0
                       + count200k * 200000.0
                       + count100k * 100000.0
                       + count50k * 50000.0;
    }

    // Getters & Setters
    public double getTotalCash() {
        return totalCash;
    }

    public void setTotalCash(double totalCash) {
        this.totalCash = totalCash;
    }

    public int getCount500k() {
        return count500k;
    }

    public void setCount500k(int count500k) {
        this.count500k = count500k;
    }

    public int getCount200k() {
        return count200k;
    }

    public void setCount200k(int count200k) {
        this.count200k = count200k;
    }

    public int getCount100k() {
        return count100k;
    }

    public void setCount100k(int count100k) {
        this.count100k = count100k;
    }

    public int getCount50k() {
        return count50k;
    }

    public void setCount50k(int count50k) {
        this.count50k = count50k;
    }

    // Add cash to ATM
    public boolean addCash(double amount) {
        if (amount <= 0) {
            return false;
        }

        totalCash += amount;
        return true;
    }

    // Nap them to tien theo tung menh gia
    public void addNotes(int n500k, int n200k, int n100k, int n50k) {
        if (n500k > 0) count500k += n500k;
        if (n200k > 0) count200k += n200k;
        if (n100k > 0) count100k += n100k;
        if (n50k > 0) count50k += n50k;
        recalculateTotal();
    }

    // Remove cash from ATM
    public boolean removeCash(double amount) {
        if (amount <= 0 || amount > totalCash) {
            return false;
        }

        totalCash -= amount;
        return true;
    }

    // Display ATM cash
    public void displayCash() {
        System.out.println("Total cash in ATM: " + String.format("%,.0f VND", totalCash));
        System.out.println("  500k: " + count500k + " to | 200k: " + count200k
                + " to | 100k: " + count100k + " to | 50k: " + count50k + " to");
    }
}
