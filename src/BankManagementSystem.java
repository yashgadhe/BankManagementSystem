import java.sql.*;
import java.util.Scanner;

public class BankManagementSystem {
    // SQLite connection string
    static final String DB_URL = "jdbc:sqlite:bank.db";

    public static void main(String[] args) {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.out.println("SQLite JDBC Driver not found.");
            return;
        }

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            setupDatabase(conn);
        } catch (SQLException e) {
            e.printStackTrace();
            return;
        }

        try (Connection conn = DriverManager.getConnection(DB_URL);
             Scanner scanner = new Scanner(System.in)) {
            
            while (true) {
                System.out.println("\n--- Bank Management System ---");
                System.out.println("1. Create Account");
                System.out.println("2. Deposit");
                System.out.println("3. Withdraw");
                System.out.println("4. Balance Inquiry");
                System.out.println("5. Transaction History");
                System.out.println("6. Exit");
                System.out.print("Choose an option: ");
                
                int choice = 0;
                try {
                    choice = Integer.parseInt(scanner.nextLine());
                } catch (NumberFormatException e) {
                    System.out.println("Invalid input. Please enter a number.");
                    continue;
                }
                
                switch (choice) {
                    case 1: createAccount(conn, scanner); break;
                    case 2: deposit(conn, scanner); break;
                    case 3: withdraw(conn, scanner); break;
                    case 4: balanceInquiry(conn, scanner); break;
                    case 5: transactionHistory(conn, scanner); break;
                    case 6: System.out.println("Exiting..."); return;
                    default: System.out.println("Invalid choice. Please try again.");
                }
            }
        } catch (SQLException e) {
            System.out.println("Database connection failed.");
            e.printStackTrace();
        }
    }

    private static void setupDatabase(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS accounts (" +
                    "account_number INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "customer_name TEXT NOT NULL," +
                    "balance REAL NOT NULL DEFAULT 0.00" +
                    ")");

            stmt.execute("CREATE TABLE IF NOT EXISTS transactions (" +
                    "transaction_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "account_number INTEGER," +
                    "transaction_type TEXT," +
                    "amount REAL," +
                    "transaction_date DATETIME DEFAULT CURRENT_TIMESTAMP," +
                    "FOREIGN KEY (account_number) REFERENCES accounts(account_number)" +
                    ")");
        }
    }

    private static void createAccount(Connection conn, Scanner scanner) throws SQLException {
        System.out.print("Enter Customer Name: ");
        String name = scanner.nextLine();
        System.out.print("Enter Initial Deposit: ");
        double initialDeposit = 0;
        try {
            initialDeposit = Double.parseDouble(scanner.nextLine());
        } catch (NumberFormatException e) {
            System.out.println("Invalid amount.");
            return;
        }
        
        String sql = "INSERT INTO accounts (customer_name, balance) VALUES (?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, name);
            pstmt.setDouble(2, initialDeposit);
            pstmt.executeUpdate();
            
            try (ResultSet rs = pstmt.getGeneratedKeys()) {
                if (rs.next()) {
                    int accountNumber = rs.getInt(1);
                    System.out.println("Account created successfully! Account Number: " + accountNumber);
                    if (initialDeposit > 0) {
                        recordTransaction(conn, accountNumber, "DEPOSIT", initialDeposit);
                    }
                }
            }
        }
    }

    private static void deposit(Connection conn, Scanner scanner) throws SQLException {
        System.out.print("Enter Account Number: ");
        int accNo = Integer.parseInt(scanner.nextLine());
        System.out.print("Enter Amount to Deposit: ");
        double amount = Double.parseDouble(scanner.nextLine());
        
        if (amount <= 0) {
            System.out.println("Amount must be greater than zero.");
            return;
        }

        String sql = "UPDATE accounts SET balance = balance + ? WHERE account_number = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setDouble(1, amount);
            pstmt.setInt(2, accNo);
            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                System.out.println("Deposit successful.");
                recordTransaction(conn, accNo, "DEPOSIT", amount);
            } else {
                System.out.println("Account not found.");
            }
        }
    }

    private static void withdraw(Connection conn, Scanner scanner) throws SQLException {
        System.out.print("Enter Account Number: ");
        int accNo = Integer.parseInt(scanner.nextLine());
        System.out.print("Enter Amount to Withdraw: ");
        double amount = Double.parseDouble(scanner.nextLine());
        
        if (amount <= 0) {
            System.out.println("Amount must be greater than zero.");
            return;
        }

        String checkSql = "SELECT balance FROM accounts WHERE account_number = ?";
        try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
            checkStmt.setInt(1, accNo);
            ResultSet rs = checkStmt.executeQuery();
            if (rs.next()) {
                double balance = rs.getDouble("balance");
                if (balance >= amount) {
                    String updateSql = "UPDATE accounts SET balance = balance - ? WHERE account_number = ?";
                    try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                        updateStmt.setDouble(1, amount);
                        updateStmt.setInt(2, accNo);
                        updateStmt.executeUpdate();
                        System.out.println("Withdrawal successful.");
                        recordTransaction(conn, accNo, "WITHDRAWAL", amount);
                    }
                } else {
                    System.out.println("Insufficient balance.");
                }
            } else {
                System.out.println("Account not found.");
            }
        }
    }

    private static void balanceInquiry(Connection conn, Scanner scanner) throws SQLException {
        System.out.print("Enter Account Number: ");
        int accNo = Integer.parseInt(scanner.nextLine());
        
        String sql = "SELECT customer_name, balance FROM accounts WHERE account_number = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, accNo);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                System.out.println("Customer Name: " + rs.getString("customer_name"));
                System.out.println("Current Balance: $" + rs.getDouble("balance"));
            } else {
                System.out.println("Account not found.");
            }
        }
    }

    private static void transactionHistory(Connection conn, Scanner scanner) throws SQLException {
        System.out.print("Enter Account Number: ");
        int accNo = Integer.parseInt(scanner.nextLine());
        
        String sql = "SELECT transaction_type, amount, transaction_date FROM transactions WHERE account_number = ? ORDER BY transaction_date DESC";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, accNo);
            ResultSet rs = pstmt.executeQuery();
            System.out.println("\n--- Transaction History ---");
            boolean hasHistory = false;
            while (rs.next()) {
                hasHistory = true;
                System.out.println("[" + rs.getString("transaction_date") + "] " + 
                    rs.getString("transaction_type") + ": $" + rs.getDouble("amount"));
            }
            if (!hasHistory) {
                System.out.println("No transactions found for this account.");
            }
        }
    }
    
    private static void recordTransaction(Connection conn, int accNo, String type, double amount) throws SQLException {
        String sql = "INSERT INTO transactions (account_number, transaction_type, amount) VALUES (?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, accNo);
            pstmt.setString(2, type);
            pstmt.setDouble(3, amount);
            pstmt.executeUpdate();
        }
    }
}
