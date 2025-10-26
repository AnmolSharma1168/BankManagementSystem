import java.io.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

class BankException extends Exception {
    public BankException(String message) {
        super(message);
    }
}

// ---------- Customer ----------
class Customer implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String customerId;
    private final String name;
    private final String email;
    private final String phone;

    public Customer(String name, String email, String phone) {
        this.customerId = UUID.randomUUID().toString();
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public String getCustomerId() { return customerId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }

    @Override
    public String toString() {
        return String.format("%s (ID=%s, Email=%s, Phone=%s)", name, customerId, email, phone);
    }
}

// ---------- Transaction ----------
class Transaction implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String txId;
    private final String type;
    private final double amount;
    private final LocalDateTime timestamp;
    private final double postBalance;

    public Transaction(String type, double amount, double postBalance) {
        this.txId = UUID.randomUUID().toString();
        this.type = type;
        this.amount = amount;
        this.timestamp = LocalDateTime.now();
        this.postBalance = postBalance;
    }

    @Override
    public String toString() {
        return String.format("[%s] %s: %.2f (Balance: %.2f)",
            timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
            type, amount, postBalance);
    }
}

// ---------- Account (abstract) ----------
abstract class Account implements Serializable {
    private static final long serialVersionUID = 1L;
    protected final String accountId;
    protected final Customer owner;
    protected double balance;
    protected final List<Transaction> transactions = new ArrayList<>();

    public Account(Customer owner, double initialDeposit) {
        this.accountId = UUID.randomUUID().toString();
        this.owner = owner;
        this.balance = initialDeposit;
    }

    public String getAccountId() { return accountId; }
    public Customer getOwner() { return owner; }
    public double getBalance() { return balance; }
    public List<Transaction> getTransactions() { return transactions; }

    public void deposit(double amt) {
        if (amt <= 0) throw new IllegalArgumentException("Deposit must be positive");
        balance += amt;
        transactions.add(new Transaction("DEPOSIT", amt, balance));
    }

    public void withdraw(double amt) throws BankException {
        if (amt <= 0) throw new IllegalArgumentException("Withdraw must be positive");
        if (!canWithdraw(amt)) throw new BankException("Insufficient funds or limit exceeded");
        balance -= amt;
        transactions.add(new Transaction("WITHDRAW", amt, balance));
    }

    protected abstract boolean canWithdraw(double amt);
    public abstract String getType();

    @Override
    public String toString() {
        return String.format("%s Account [ID=%s, Owner=%s, Balance=%.2f]",
            getType(), accountId, owner.getName(), balance);
    }
}

// ---------- SavingsAccount ----------
class SavingsAccount extends Account {
    private static final long serialVersionUID = 1L;
    private final double interestRate;
    private final double minBalance;

    public SavingsAccount(Customer owner, double initialDeposit, double interestRate, double minBalance) {
        super(owner, initialDeposit);
        this.interestRate = interestRate;
        this.minBalance = minBalance;
    }

    @Override
    protected boolean canWithdraw(double amt) {
        return (balance - amt) >= minBalance;
    }

    public void applyInterest() {
        double interest = balance * (interestRate / 100.0);
        balance += interest;
        transactions.add(new Transaction("INTEREST", interest, balance));
    }

    @Override
    public String getType() { return "SAVINGS"; }
}

// ---------- CurrentAccount ----------
class CurrentAccount extends Account {
    private static final long serialVersionUID = 1L;
    private final double overdraftLimit;

    public CurrentAccount(Customer owner, double initialDeposit, double overdraftLimit) {
        super(owner, initialDeposit);
        this.overdraftLimit = overdraftLimit;
    }

    @Override
    protected boolean canWithdraw(double amt) {
        return (balance - amt) >= -overdraftLimit;
    }

    @Override
    public String getType() { return "CURRENT"; }
}

// ---------- Bank ----------
class Bank implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Map<String, Customer> customers = new HashMap<>();
    private final Map<String, Account> accounts = new HashMap<>();

    public Customer createCustomer(String name, String email, String phone) {
        Customer c = new Customer(name, email, phone);
        customers.put(c.getCustomerId(), c);
        return c;
    }

    public Account createSavingsAccount(Customer c, double init, double rate, double minBal) {
        SavingsAccount a = new SavingsAccount(c, init, rate, minBal);
        accounts.put(a.getAccountId(), a);
        return a;
    }

    public Account createCurrentAccount(Customer c, double init, double overdraft) {
        CurrentAccount a = new CurrentAccount(c, init, overdraft);
        accounts.put(a.getAccountId(), a);
        return a;
    }

    public Account getAccount(String id) { return accounts.get(id); }

    public void deposit(String id, double amt) throws BankException {
        Account a = accounts.get(id);
        if (a == null) throw new BankException("Account not found");
        a.deposit(amt);
    }

    public void withdraw(String id, double amt) throws BankException {
        Account a = accounts.get(id);
        if (a == null) throw new BankException("Account not found");
        a.withdraw(amt);
    }

    public void transfer(String fromId, String toId, double amt) throws BankException {
        Account from = accounts.get(fromId);
        Account to = accounts.get(toId);
        if (from == null || to == null) throw new BankException("Account not found");
        if (amt <= 0) throw new BankException("Amount must be positive");
        if (!from.canWithdraw(amt)) throw new BankException("Insufficient funds");
        from.balance -= amt;
        to.balance += amt;
        from.transactions.add(new Transaction("TRANSFER_OUT", amt, from.balance));
        to.transactions.add(new Transaction("TRANSFER_IN", amt, to.balance));
    }

    public void applyInterestToAllSavings() {
        for (Account a : accounts.values()) {
            if (a instanceof SavingsAccount s) s.applyInterest();
        }
    }

    public Collection<Account> getAllAccounts() { return accounts.values(); }
}

// ---------- Main (User Interface) ----------
public class BankManagementSystem {
    private static final Scanner sc = new Scanner(System.in);
    private static final Bank bank = new Bank();

    public static void main(String[] args) {
        System.out.println("=== BANK MANAGEMENT SYSTEM ===");
        while (true) {
            menu();
            String ch = sc.nextLine().trim();
            try {
                switch (ch) {
                    case "1" -> createCustomerAndAccount();
                    case "2" -> deposit();
                    case "3" -> withdraw();
                    case "4" -> transfer();
                    case "5" -> viewAccount();
                    case "6" -> listAccounts();
                    case "7" -> applyInterest();
                    case "0" -> { System.out.println("Thank you! Exiting..."); return; }
                    default -> System.out.println("Invalid choice!");
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private static void menu() {
        System.out.println("\n1. Create Customer & Account");
        System.out.println("2. Deposit");
        System.out.println("3. Withdraw");
        System.out.println("4. Transfer");
        System.out.println("5. View Account");
        System.out.println("6. List All Accounts");
        System.out.println("7. Apply Interest (Savings)");
        System.out.println("0. Exit");
        System.out.print("Enter choice: ");
    }

    private static void createCustomerAndAccount() {
        System.out.print("Customer Name: ");
        String name = sc.nextLine();
        System.out.print("Email: ");
        String email = sc.nextLine();
        System.out.print("Phone: ");
        String phone = sc.nextLine();
        Customer c = bank.createCustomer(name, email, phone);

        System.out.print("Account Type (S for Savings / C for Current): ");
        String type = sc.nextLine().trim().toUpperCase();
        System.out.print("Initial Deposit: ");
        double init = Double.parseDouble(sc.nextLine());

        Account a;
        if (type.equals("S")) {
            System.out.print("Interest Rate (%): ");
            double rate = Double.parseDouble(sc.nextLine());
            System.out.print("Minimum Balance: ");
            double minBal = Double.parseDouble(sc.nextLine());
            a = bank.createSavingsAccount(c, init, rate, minBal);
        } else {
            System.out.print("Overdraft Limit: ");
            double od = Double.parseDouble(sc.nextLine());
            a = bank.createCurrentAccount(c, init, od);
        }
        System.out.println("Account created successfully: " + a);
    }

    private static void deposit() throws BankException {
        System.out.print("Account ID: ");
        String id = sc.nextLine();
        System.out.print("Amount: ");
        double amt = Double.parseDouble(sc.nextLine());
        bank.deposit(id, amt);
        System.out.println("Deposited successfully. Balance: " + bank.getAccount(id).getBalance());
    }

    private static void withdraw() throws BankException {
        System.out.print("Account ID: ");
        String id = sc.nextLine();
        System.out.print("Amount: ");
        double amt = Double.parseDouble(sc.nextLine());
        bank.withdraw(id, amt);
        System.out.println("Withdrawn successfully. Balance: " + bank.getAccount(id).getBalance());
    }

    private static void transfer() throws BankException {
        System.out.print("From Account ID: ");
        String from = sc.nextLine();
        System.out.print("To Account ID: ");
        String to = sc.nextLine();
        System.out.print("Amount: ");
        double amt = Double.parseDouble(sc.nextLine());
        bank.transfer(from, to, amt);
        System.out.println("Transfer successful!");
    }

    private static void viewAccount() {
        System.out.print("Account ID: ");
        String id = sc.nextLine();
        Account a = bank.getAccount(id);
        if (a == null) {
            System.out.println("Account not found!");
            return;
        }
        System.out.println(a);
        System.out.println("Transactions:");
        for (Transaction t : a.getTransactions()) System.out.println("  " + t);
    }

    private static void listAccounts() {
        Collection<Account> all = bank.getAllAccounts();
        if (all.isEmpty()) System.out.println("No accounts found!");
        else for (Account a : all) System.out.println(a);
    }

    private static void applyInterest() {
        bank.applyInterestToAllSavings();
        System.out.println("Interest applied to all savings accounts!");
    }
}
