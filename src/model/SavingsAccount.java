package model;

public class SavingsAccount extends Account {

    public SavingsAccount(String accountNumber, String accountHolder, double balance) {
        super(accountNumber, accountHolder, balance);
    }

    public SavingsAccount(String accountNumber, String accountHolder, double balance, String pin) {
        super(accountNumber, accountHolder, balance, pin);
    }

    @Override
    public void displayInfo() {
        System.out.println("Account Type: Savings Account");
        super.displayInfo();
    }
}
