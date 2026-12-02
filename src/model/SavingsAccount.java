package model;

public class SavingsAccount extends Account {

    public SavingsAccount(String accountNumber, String accountHolder, double balance) {
        super(accountNumber, accountHolder, balance);
    }

    public SavingsAccount(String accountNumber, String accountHolder, double balance, String pin) {
        super(accountNumber, accountHolder, balance, pin);
    }

    public SavingsAccount(String accountNumber, String accountHolder, double balance,
                          String pin, boolean locked, int failedAttempts) {
        super(accountNumber, accountHolder, balance, pin, locked, failedAttempts);
    }

    @Override
    public void displayInfo() {
        System.out.println("Account Type: Savings Account");
        super.displayInfo();
    }
}
