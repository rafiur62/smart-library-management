package com.smartlib.ui.pages;

import com.smartlib.service.AuthService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.function.Consumer;

/**
 * Entry-point screen: login OR register, with a role toggle (Admin / Student).
 *
 * Changes:
 *  - Admin registration now requires an Admin ID field (just like students
 *    require a Student ID). Both IDs must be unique within their role.
 *  - The ID is stored in the Users table and shown in the Members records page.
 */
public class LoginRegisterPage {

    private final AuthService auth = AuthService.getInstance();
    private final Consumer<Void> onAuthSuccess;

    private String mode = "LOGIN";
    private String role = "STUDENT";

    private VBox formArea;
    private Label messageLabel;

    private Button loginModeBtn;
    private Button registerModeBtn;
    private Button adminRoleBtn;
    private Button studentRoleBtn;

    public LoginRegisterPage(Consumer<Void> onAuthSuccess) {
        this.onAuthSuccess = onAuthSuccess;
    }

    public Node build() {
        StackPane wrapper = new StackPane();
        wrapper.getStyleClass().add("login-bg");
        wrapper.setPadding(new Insets(40));

        VBox card = new VBox(18);
        card.setMaxWidth(440);
        card.setPadding(new Insets(32));
        card.getStyleClass().add("login-card");
        card.setAlignment(Pos.TOP_CENTER);

        Label brand = new Label("SmartLib");
        brand.getStyleClass().add("login-brand");

        Label tagline = new Label("Library Management System");
        tagline.getStyleClass().add("login-tagline");

        // Mode toggle
        loginModeBtn    = makeToggleButton("Login");
        registerModeBtn = makeToggleButton("Register");
        loginModeBtn.setOnAction(e    -> { mode = "LOGIN";    refresh(); });
        registerModeBtn.setOnAction(e -> { mode = "REGISTER"; refresh(); });

        HBox modeRow = new HBox(0, loginModeBtn, registerModeBtn);
        modeRow.getStyleClass().add("toggle-row");
        modeRow.setAlignment(Pos.CENTER);
        HBox.setHgrow(loginModeBtn, Priority.ALWAYS);
        HBox.setHgrow(registerModeBtn, Priority.ALWAYS);
        loginModeBtn.setMaxWidth(Double.MAX_VALUE);
        registerModeBtn.setMaxWidth(Double.MAX_VALUE);

        // Role toggle
        adminRoleBtn   = makeToggleButton("👤 Admin");
        studentRoleBtn = makeToggleButton("🎓 Student");
        adminRoleBtn.setOnAction(e   -> { role = "ADMIN";   refresh(); });
        studentRoleBtn.setOnAction(e -> { role = "STUDENT"; refresh(); });

        HBox roleRow = new HBox(0, adminRoleBtn, studentRoleBtn);
        roleRow.getStyleClass().add("toggle-row");
        roleRow.setAlignment(Pos.CENTER);
        HBox.setHgrow(adminRoleBtn, Priority.ALWAYS);
        HBox.setHgrow(studentRoleBtn, Priority.ALWAYS);
        adminRoleBtn.setMaxWidth(Double.MAX_VALUE);
        studentRoleBtn.setMaxWidth(Double.MAX_VALUE);

        formArea = new VBox(12);
        formArea.setAlignment(Pos.TOP_LEFT);

        messageLabel = new Label();
        messageLabel.getStyleClass().add("feedback-label");
        messageLabel.setWrapText(true);

        Label hint = new Label("Default admin: admin / admin123");
        hint.getStyleClass().add("login-hint");

        card.getChildren().addAll(brand, tagline, modeRow, roleRow, formArea, messageLabel, hint);
        wrapper.getChildren().add(card);

        refresh();
        return wrapper;
    }

    private Button makeToggleButton(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("toggle-btn");
        return b;
    }

    private void refresh() {
        setActive(loginModeBtn,    "LOGIN".equals(mode));
        setActive(registerModeBtn, "REGISTER".equals(mode));
        setActive(adminRoleBtn,   "ADMIN".equals(role));
        setActive(studentRoleBtn, "STUDENT".equals(role));

        messageLabel.setText("");
        formArea.getChildren().clear();

        if ("LOGIN".equals(mode)) buildLoginForm();
        else                       buildRegisterForm();
    }

    private void setActive(Button b, boolean active) {
        b.getStyleClass().remove("toggle-active");
        if (active) b.getStyleClass().add("toggle-active");
    }

    // ── Login form ────────────────────────────────────────────────────────────

    private void buildLoginForm() {
        TextField fUser = field("Username");
        PasswordField fPass = passwordField("Password");

        Button submit = new Button("ADMIN".equals(role) ? "🔐  Login as Admin" : "🎓  Login as Student");
        submit.getStyleClass().addAll("btn", "btn-primary");
        submit.setMaxWidth(Double.MAX_VALUE);

        submit.setOnAction(e -> {
            String u = fUser.getText().trim();
            String p = fPass.getText();
            if (u.isBlank() || p.isBlank()) {
                showError("Please enter username and password.");
                return;
            }
            String err = auth.login(u, p);
            if (err != null) { showError(err); return; }

            String actualRole = auth.getCurrentRole();
            if (!role.equals(actualRole)) {
                auth.logout();
                showError("This account is registered as " + actualRole
                        + ", not " + role + ". Please pick the correct role.");
                return;
            }
            onAuthSuccess.accept(null);
        });

        formArea.getChildren().addAll(lbl("Username"), fUser, lbl("Password"), fPass, submit);
    }

    // ── Registration form ─────────────────────────────────────────────────────

    private void buildRegisterForm() {
        TextField fName = field("Full name");
        TextField fUser = field("Choose a username");
        PasswordField fPass = passwordField("Choose a password (min 4 chars)");

        // ID field — label and prompt change by role
        boolean isAdmin = "ADMIN".equals(role);
        String idLabel  = isAdmin ? "Admin ID"   : "Student ID";
        String idPrompt = isAdmin ? "e.g. ADM-001" : "e.g. 0812410205101062";
        TextField fUniqueId = field(idPrompt);

        Button submit = new Button(isAdmin ? "📝  Register as Admin" : "📝  Register as Student");
        submit.getStyleClass().addAll("btn", "btn-primary");
        submit.setMaxWidth(Double.MAX_VALUE);

        submit.setOnAction(e -> {
            String name     = fName.getText().trim();
            String u        = fUser.getText().trim();
            String p        = fPass.getText();
            String uniqueId = fUniqueId.getText().trim();

            if (name.isBlank() || u.isBlank() || p.isBlank()) {
                showError("Full name, username and password are required.");
                return;
            }
            if (uniqueId.isBlank()) {
                showError(idLabel + " is required.");
                return;
            }

            // uniqueId is passed for both admin and student
            String err = auth.register(u, p, name, role, uniqueId);
            if (err != null) { showError(err); return; }

            String loginErr = auth.login(u, p);
            if (loginErr != null) { showError(loginErr); return; }

            onAuthSuccess.accept(null);
        });

        formArea.getChildren().addAll(
                lbl("Full Name"),  fName,
                lbl("Username"),   fUser,
                lbl("Password"),   fPass,
                lbl(idLabel),      fUniqueId,
                submit
        );
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void showError(String s) {
        messageLabel.setText("⚠ " + s);
        messageLabel.setStyle("-fx-text-fill:#f87171;");
    }

    private TextField field(String prompt) {
        TextField t = new TextField();
        t.setPromptText(prompt);
        t.getStyleClass().add("dark-field");
        return t;
    }

    private PasswordField passwordField(String prompt) {
        PasswordField p = new PasswordField();
        p.setPromptText(prompt);
        p.getStyleClass().add("dark-field");
        return p;
    }

    private Label lbl(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("form-label");
        return l;
    }
}