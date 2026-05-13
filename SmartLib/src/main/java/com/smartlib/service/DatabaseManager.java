package com.smartlib.service;

import java.io.File;
import java.sql.*;
import java.util.Random;
import java.util.UUID;

/**
 * Manages a PERSISTENT H2 file-based database.
 *
 * Changes in this version:
 *  - On startup: Members, Borrowings, Prebookings, Books, and all Users
 *    (except the default admin) are cleared — fresh slate every launch.
 *  - MemberCountSequence: increments by 1 each time a new student or admin
 *    registers. DashboardPage "Active Members" reads this counter.
 *  - Book displayId: a unique random 5-digit integer (10000-99999).
 *    Used display IDs are tracked in UsedBookDisplayIds to prevent collisions.
 */
public class DatabaseManager {

    private static final String DB_URL;

    static {
        String home = System.getProperty("user.home");
        File dbDir = new File(home, "smartlib_data");
        if (!dbDir.exists()) dbDir.mkdirs();
        DB_URL = "jdbc:h2:file:" + dbDir.getAbsolutePath().replace("\\", "/")
                + "/smartlib;DB_CLOSE_DELAY=-1;AUTO_SERVER=FALSE";
    }

    private static final String DB_USER     = "sa";
    private static final String DB_PASSWORD = "";

    public DatabaseManager() {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("H2 driver not found. Check your pom.xml dependency.", e);
        }
        initializeDatabase();
    }

    private void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD)) {
            createTables(conn);    // DDL first so tables exist before DELETE
            clearAllData(conn);    // wipe books, members, users, sequences
            ensureDefaultAdmin(conn);
            ensureSequences(conn);
        } catch (SQLException e) {
            e.printStackTrace();
            System.err.println("Failed to initialize database: " + e.getMessage());
        }
    }

    // ── Clear everything on startup ───────────────────────────────────────────

    private void clearAllData(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            try { stmt.execute("DELETE FROM Prebookings");         } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM Borrowings");          } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM Books");               } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM Members");             } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM Users");               } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM MemberCountSequence"); } catch (Exception ignored) {}
            try { stmt.execute("DELETE FROM UsedBookDisplayIds");  } catch (Exception ignored) {}
        }
        System.out.println("Startup: cleared all data.");
    }

    // ── DDL ───────────────────────────────────────────────────────────────────

    private void createTables(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS Users (" +
                            "  id        VARCHAR(36)  PRIMARY KEY," +
                            "  username  VARCHAR(100) UNIQUE NOT NULL," +
                            "  password  VARCHAR(255) NOT NULL," +
                            "  role      VARCHAR(20)  NOT NULL," +
                            "  name      VARCHAR(255) NOT NULL," +
                            "  studentId VARCHAR(100)" +
                            ")"
            );

            // displayId = unique 5-digit integer (10000-99999)
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS Books (" +
                            "  id              VARCHAR(36)  PRIMARY KEY," +
                            "  displayId       INT          NOT NULL DEFAULT 0," +
                            "  title           VARCHAR(255) NOT NULL," +
                            "  author          VARCHAR(255) NOT NULL," +
                            "  isbn            VARCHAR(20)  UNIQUE NOT NULL," +
                            "  totalCopies     INT          NOT NULL," +
                            "  availableCopies INT          NOT NULL" +
                            ")"
            );
            try { stmt.execute("ALTER TABLE Books ADD COLUMN IF NOT EXISTS displayId INT NOT NULL DEFAULT 0"); } catch (Exception ignored) {}

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS Members (" +
                            "  id          VARCHAR(36)  PRIMARY KEY," +
                            "  name        VARCHAR(255) NOT NULL," +
                            "  contactInfo VARCHAR(255)" +
                            ")"
            );

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS Borrowings (" +
                            "  id         VARCHAR(36) PRIMARY KEY," +
                            "  bookId     VARCHAR(36) NOT NULL," +
                            "  memberId   VARCHAR(36) NOT NULL," +
                            "  batch      VARCHAR(100)," +
                            "  department VARCHAR(100)," +
                            "  borrowDate DATE        NOT NULL," +
                            "  dueDate    DATE        NOT NULL," +
                            "  returnDate DATE," +
                            "  FOREIGN KEY (bookId)   REFERENCES Books(id)," +
                            "  FOREIGN KEY (memberId) REFERENCES Members(id)" +
                            ")"
            );

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS Prebookings (" +
                            "  id          VARCHAR(36)  PRIMARY KEY," +
                            "  bookId      VARCHAR(36)  NOT NULL," +
                            "  memberId    VARCHAR(36)  NOT NULL," +
                            "  prebookDate DATE         NOT NULL," +
                            "  pickupDate  DATE," +
                            "  status      VARCHAR(50)  NOT NULL," +
                            "  FOREIGN KEY (bookId)   REFERENCES Books(id)," +
                            "  FOREIGN KEY (memberId) REFERENCES Members(id)" +
                            ")"
            );
            try { stmt.execute("ALTER TABLE Prebookings ADD COLUMN IF NOT EXISTS pickupDate DATE"); } catch (Exception ignored) {}

            // Single-row counter: increments on every new user registration
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS MemberCountSequence (" +
                            "  id    INT PRIMARY KEY DEFAULT 1," +
                            "  count INT NOT NULL DEFAULT 0" +
                            ")"
            );

            // Registry of already-used 5-digit book display IDs
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS UsedBookDisplayIds (" +
                            "  displayId INT PRIMARY KEY" +
                            ")"
            );
        }
    }

    // ── Sequence bootstrap ────────────────────────────────────────────────────

    private void ensureSequences(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM MemberCountSequence");
            if (rs.next() && rs.getInt(1) == 0) {
                stmt.execute("INSERT INTO MemberCountSequence (id, count) VALUES (1, 0)");
            }
        }
    }

    // ── Public API: member count ──────────────────────────────────────────────

    /**
     * Atomically increments the member counter and returns the new total.
     * Self-healing: creates and seeds the sequence row if missing.
     * Call once per successful registration (student OR admin).
     */
    public int incrementAndGetMemberCount() throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            // Ensure table + row exist
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(
                        "CREATE TABLE IF NOT EXISTS MemberCountSequence (" +
                                "  id    INT PRIMARY KEY DEFAULT 1," +
                                "  count INT NOT NULL DEFAULT 0" +
                                ")"
                );
                stmt.execute(
                        "MERGE INTO MemberCountSequence (id, count) KEY(id) VALUES (1, 0)"
                );
            }
            int newCount;
            try (Statement stmt = conn.createStatement()) {
                ResultSet rs = stmt.executeQuery(
                        "SELECT count FROM MemberCountSequence WHERE id = 1 FOR UPDATE");
                if (!rs.next()) throw new SQLException("MemberCountSequence missing.");
                newCount = rs.getInt(1) + 1;
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE MemberCountSequence SET count = ? WHERE id = 1")) {
                ps.setInt(1, newCount);
                ps.executeUpdate();
            }
            conn.commit();
            return newCount;
        }
    }

    /**
     * Returns the current registered-user count without incrementing.
     * Self-healing: returns 0 safely if the table or row doesn't exist.
     */
    public int getMemberCount() throws SQLException {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS MemberCountSequence (" +
                            "  id    INT PRIMARY KEY DEFAULT 1," +
                            "  count INT NOT NULL DEFAULT 0" +
                            ")"
            );
            try (ResultSet rs = stmt.executeQuery(
                    "SELECT count FROM MemberCountSequence WHERE id = 1")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    // ── Public API: 5-digit book display ID ──────────────────────────────────

    /**
     * Generates and reserves a unique random 5-digit display ID (10000-99999).
     * Self-healing: creates the UsedBookDisplayIds table if it doesn't exist yet
     * (handles cases where the DB file predates this schema change).
     * Retries on collision (PK violation). 90,000 possible values — never exhausts.
     */
    public int claimUniqueBookDisplayId() throws SQLException {
        try (Connection conn = getConnection()) {
            // Always ensure the table exists — safe on every call
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(
                        "CREATE TABLE IF NOT EXISTS UsedBookDisplayIds (" +
                                "  displayId INT PRIMARY KEY" +
                                ")"
                );
            }

            Random rng = new Random();
            for (int attempt = 0; attempt < 1000; attempt++) {
                int candidate = 10000 + rng.nextInt(90000);
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO UsedBookDisplayIds (displayId) VALUES (?)")) {
                    ps.setInt(1, candidate);
                    ps.executeUpdate();
                    conn.commit();
                    return candidate;
                } catch (SQLException collision) {
                    conn.rollback(); // PK violation = already used, try again
                }
            }
            throw new SQLException("Could not find a unique 5-digit book ID after 1000 attempts.");
        }
    }

    // ── Admin bootstrap ───────────────────────────────────────────────────────

    private void ensureDefaultAdmin(Connection conn) throws SQLException {
        String check = "SELECT COUNT(*) FROM Users WHERE role = 'ADMIN'";
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery(check)) {
            if (rs.next() && rs.getInt(1) > 0) return;
        }
        String sql = "INSERT INTO Users (id, username, password, role, name, studentId) VALUES (?, ?, ?, ?, ?, NULL)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, UUID.randomUUID().toString());
            ps.setString(2, "admin");
            ps.setString(3, "admin123");
            ps.setString(4, "ADMIN");
            ps.setString(5, "Library Admin");
            ps.executeUpdate();
            System.out.println("Default admin created: username=admin, password=admin123");
        }
    }

    // ── Utility ───────────────────────────────────────────────────────────────

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }
}