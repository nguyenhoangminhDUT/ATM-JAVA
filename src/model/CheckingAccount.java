package model;

public class CheckingAccount extends Account {

    public CheckingAccount(String accountNumber, String accountHolder, double balance) {
        super(accountNumber, accountHolder, balance);
    }

    public CheckingAccount(String accountNumber, String accountHolder, double balance, String pin) {
        super(accountNumber, accountHolder, balance, pin);
    }

    @Override
    public void displayInfo() {
        System.out.println("Account Type: Checking Account");
        super.displayInfo();
    }
}
