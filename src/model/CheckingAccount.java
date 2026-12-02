package model;

public class CheckingAccount extends Account {

    public CheckingAccount(String accountNumber, String accountHolder, double balance) {
        super(accountNumber, accountHolder, balance);
    }

    public CheckingAccount(String accountNumber, String accountHolder, double balance, String pin) {
        super(accountNumber, accountHolder, balance, pin);
    }

    public CheckingAccount(String accountNumber, String accountHolder, double balance,
                           String pin, boolean locked, int failedAttempts) {
        super(accountNumber, accountHolder, balance, pin, locked, failedAttempts);
    }

    @Override
    public void displayInfo() {
        System.out.println("Account Type: Checking Account");
        super.displayInfo();
    }
}
