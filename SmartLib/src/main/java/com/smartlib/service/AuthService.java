package com.smartlib.service;

import java.sql.*;
import java.util.UUID;

/**
 * Handles user authentication and registration.
 *
 * Changes in this version:
 *  - Admin registration now requires a unique adminId (same pattern as studentId).
 *  - Both adminId and studentId are stored in the Users table under the
 *    existing `studentId` column — the column is reused as a generic "uniqueId".
 *    (No schema change needed: adminId is simply stored there for admins.)
 *  - getCurrentUniqueId() returns whichever ID applies to the current user.
 *  - After every successful registration, DatabaseManager.incrementAndGetMemberCount()
 *    is called so the dashboard "Active Members" counter reflects real registrations.
 */
public class AuthService {

    private static AuthService instance;
    private final DatabaseManager dbManager;

    // Currently logged-in user info
    private String currentUserId;
    private String currentUsername;
    private String currentName;
    private String currentRole;        // "ADMIN" or "STUDENT"
    private String currentStudentId;   // studentId for students, adminId for admins

    private AuthService() {
        dbManager = new DatabaseManager();
    }

    public static AuthService getInstance() {
        if (instance == null) instance = new AuthService();
        return instance;
    }

    // ── Login ─────────────────────────────────────────────────────────────────

    /** Attempts login. Returns null on success, or an error message string. */
    public String login(String username, String password) {
        String sql = "SELECT id, username, name, role, studentId FROM Users WHERE username = ? AND password = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    currentUserId    = rs.getString("id");
                    currentUsername  = rs.getString("username");
                    currentName      = rs.getString("name");
                    currentRole      = rs.getString("role");
                    currentStudentId = rs.getString("studentId"); // holds adminId for admins
                    return null; // success
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }
        return "Invalid username or password.";
    }

    // ── Registration ──────────────────────────────────────────────────────────

    /**
     * Registers a new user. Returns null on success, or an error message.
     *
     * @param uniqueId  For STUDENT role: student ID. For ADMIN role: admin ID.
     *                  Both are required and must be unique within their role.
     */
    public String register(String username, String password, String name,
                           String role, String uniqueId) {
        if (username.isBlank() || password.isBlank() || name.isBlank()) {
            return "Username, password and name are required.";
        }
        if (password.length() < 4) {
            return "Password must be at least 4 characters.";
        }
        // Require uniqueId for BOTH roles
        if (uniqueId == null || uniqueId.isBlank()) {
            String label = "ADMIN".equalsIgnoreCase(role) ? "Admin ID" : "Student ID";
            return label + " is required.";
        }

        // Check username uniqueness
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM Users WHERE username = ?")) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return "Username already taken. Please choose another.";
                }
            }
        } catch (SQLException e) {
            return "Database error: " + e.getMessage();
        }

        // Check uniqueId uniqueness within the same role
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM Users WHERE studentId = ? AND role = ?")) {
            ps.setString(1, uniqueId.trim());
            ps.setString(2, role.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    String label = "ADMIN".equalsIgnoreCase(role) ? "Admin ID" : "Student ID";
                    return label + " already in use. Please choose a different one.";
                }
            }
        } catch (SQLException e) {
            return "Database error: " + e.getMessage();
        }

        // Insert user — uniqueId goes into the studentId column for both roles
        String sql = "INSERT INTO Users (id, username, password, role, name, studentId) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, UUID.randomUUID().toString());
            ps.setString(2, username.trim());
            ps.setString(3, password);
            ps.setString(4, role.toUpperCase());
            ps.setString(5, name.trim());
            ps.setString(6, uniqueId.trim());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
            return "Registration failed: " + e.getMessage();
        }

        // Increment the member count after successful insert
        try {
            dbManager.incrementAndGetMemberCount();
        } catch (SQLException e) {
            System.err.println("Warning: failed to increment member count: " + e.getMessage());
        }

        return null; // success
    }

    // ── Session ───────────────────────────────────────────────────────────────

    public void logout() {
        currentUserId    = null;
        currentUsername  = null;
        currentName      = null;
        currentRole      = null;
        currentStudentId = null;
    }

    public boolean isLoggedIn() { return currentUserId != null; }
    public boolean isAdmin()    { return "ADMIN".equals(currentRole); }
    public boolean isStudent()  { return "STUDENT".equals(currentRole); }

    public String getCurrentUserId()    { return currentUserId; }
    public String getCurrentUsername()  { return currentUsername; }
    public String getCurrentName()      { return currentName; }
    public String getCurrentRole()      { return currentRole; }

    /**
     * Returns the Student ID (for students) or Admin ID (for admins)
     * of the currently logged-in user.
     */
    public String getCurrentStudentId() { return currentStudentId; }

    /** Alias — semantically clearer when used in admin context. */
    public String getCurrentUniqueId()  { return currentStudentId; }
}