package com.smartlib.ui;

import com.smartlib.service.AuthService;
import com.smartlib.ui.pages.*;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.util.Duration;

public class MainWindow {

    private final StackPane root = new StackPane();
    private final BorderPane mainLayout = new BorderPane();
    private final VBox sidebar;
    private final Pane overlay = new Pane();
    private final StackPane contentArea = new StackPane();

    private boolean menuVisible = false;
    private final Runnable onLogout;
    private final AuthService auth = AuthService.getInstance();

    public MainWindow(Runnable onLogout) {
        this.onLogout = onLogout;
        sidebar = buildSidebar();

        overlay.setStyle("-fx-background-color: rgba(0,0,0,0.4);");
        overlay.setOpacity(0);
        overlay.setVisible(false);
        overlay.setOnMouseClicked(e -> { if (menuVisible) toggleMenu(); });

        mainLayout.setTop(buildTopBar());
        mainLayout.setCenter(buildContentArea());

        sidebar.setTranslateX(280);
        sidebar.setMaxWidth(280);
        StackPane.setAlignment(sidebar, Pos.TOP_RIGHT);

        root.getChildren().addAll(mainLayout, overlay, sidebar);

        showPage("dashboard");
    }

    public StackPane getRoot() { return root; }

    // ── Top Bar ───────────────────────────────────────────────────────────────

    private HBox buildTopBar() {
        HBox bar = new HBox(20);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        bar.setPadding(new Insets(10, 25, 10, 25));

        Label appTitle = new Label("SmartLib");
        appTitle.setStyle("-fx-text-fill: white; -fx-font-size: 38px; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label greet = new Label("Hi, " + nullToEmpty(auth.getCurrentName()));
        greet.setStyle("-fx-text-fill: #cbd5e1; -fx-font-size: 14px;");

        Label roleBadge = new Label(auth.isAdmin() ? "ADMIN" : "STUDENT");
        roleBadge.getStyleClass().add("role-badge");
        roleBadge.getStyleClass().add(auth.isAdmin() ? "role-admin" : "role-student");

        Label hamburger = new Label("☰");
        hamburger.getStyleClass().add("hamburger-icon");
        hamburger.setOnMouseClicked(e -> toggleMenu());

        bar.getChildren().addAll(appTitle, spacer, greet, roleBadge, hamburger);
        return bar;
    }

    private StackPane buildContentArea() {
        contentArea.getStyleClass().add("main-area");
        contentArea.setPadding(new Insets(20));
        return contentArea;
    }

    // ── Sidebar ───────────────────────────────────────────────────────────────

    private VBox buildSidebar() {
        VBox sidebarBox = new VBox(10);
        sidebarBox.getStyleClass().add("sidebar-content-box");
        sidebarBox.setPrefWidth(280);
        sidebarBox.setPadding(new Insets(20));

        HBox closeContainer = new HBox();
        closeContainer.setAlignment(Pos.CENTER_RIGHT);
        Label closeBtn = new Label("✕");
        closeBtn.getStyleClass().add("close-menu-btn");
        closeBtn.setOnMouseClicked(e -> toggleMenu());
        closeContainer.getChildren().add(closeBtn);

        VBox header = new VBox(2);
        Label name = new Label(nullToEmpty(auth.getCurrentName()));
        name.setStyle("-fx-text-fill:#f8fafc;-fx-font-size:18px;-fx-font-weight:bold;");

        // Show Admin ID or Student ID under the name in sidebar
        String idLine = auth.isAdmin() ? "Administrator" : "Student";
        String uniqueId = auth.getCurrentUniqueId();
        if (uniqueId != null && !uniqueId.isBlank()) {
            idLine += "  ·  ID: " + uniqueId;
        }
        Label sub = new Label(idLine);
        sub.setStyle("-fx-text-fill:#94a3b8;-fx-font-size:12px;");
        header.getChildren().addAll(name, sub);
        header.setPadding(new Insets(0, 0, 12, 4));

        VBox menuItems = new VBox(8);
        menuItems.getChildren().add(navItem("🏠", "Home",          "dashboard"));
        menuItems.getChildren().add(navItem("🔔", "Notifications", "notif"));
        menuItems.getChildren().add(navItem("📖", "Library",       "books"));
        menuItems.getChildren().add(navItem("🔖", "Pre-Order",     "prebook"));

        if (auth.isAdmin()) {
            menuItems.getChildren().add(navItem("📜", "History",   "history"));
            menuItems.getChildren().add(navItem("👥", "Members",   "members"));   // NEW
            menuItems.getChildren().add(navItem("📊", "Analytics", "analytics"));
        } else {
            menuItems.getChildren().add(navItem("📜", "My History", "history"));
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        spacer.setMinHeight(20);

        HBox logout = navItem("🚪", "Logout", "__logout");
        logout.getStyleClass().add("nav-item-logout");

        sidebarBox.getChildren().addAll(closeContainer, header, menuItems, spacer, logout);

        VBox wrapper = new VBox(sidebarBox);
        wrapper.setPadding(new Insets(10));
        wrapper.getStyleClass().add("sidebar-container");
        return wrapper;
    }

    private void toggleMenu() {
        TranslateTransition sidebarTrans = new TranslateTransition(Duration.millis(300), sidebar);

        if (!menuVisible) {
            sidebarTrans.setToX(0);
            overlay.setVisible(true);
            overlay.setMouseTransparent(false);
            FadeTransition fadeIn = new FadeTransition(Duration.millis(300), overlay);
            fadeIn.setToValue(1.0);
            fadeIn.play();
            menuVisible = true;
        } else {
            sidebarTrans.setToX(280);
            FadeTransition fadeOut = new FadeTransition(Duration.millis(300), overlay);
            fadeOut.setToValue(0.0);
            fadeOut.setOnFinished(e -> {
                overlay.setVisible(false);
                overlay.setMouseTransparent(true);
            });
            fadeOut.play();
            menuVisible = false;
        }
        sidebarTrans.play();
    }

    // ── Pages ─────────────────────────────────────────────────────────────────

    private void showPage(String id) {
        if ("__logout".equals(id)) {
            if (onLogout != null) onLogout.run();
            return;
        }
        contentArea.getChildren().clear();
        Node page;
        switch (id) {
            case "dashboard" -> page = new DashboardPage(this::showPage).build();
            case "notif"     -> page = new NotificationsPage().build();
            case "books"     -> page = new BooksPage().build();
            case "prebook"   -> page = new PreBookingPage().build();
            case "members"   -> page = new MembersPage().build();   // NEW
            case "history"   -> {
                if (auth.isAdmin()) {
                    VBox box = new VBox(20);
                    box.getChildren().addAll(new BorrowPage().build(), new ReturnPage().build());
                    page = box;
                } else {
                    page = new StudentHistoryPage().build();
                }
            }
            case "analytics" -> page = new AnalyticsPage().build();
            default -> page = new DashboardPage(this::showPage).build();
        }
        contentArea.getChildren().add(page);
    }

    private HBox navItem(String icon, String label, String pageId) {
        HBox item = new HBox(12);
        item.getStyleClass().add("nav-item");
        item.setAlignment(Pos.CENTER_LEFT);
        item.setPadding(new Insets(10, 15, 10, 15));

        Label ico = new Label(icon);
        ico.getStyleClass().add("nav-icon");

        Label lbl = new Label(label);
        lbl.getStyleClass().add("nav-label");

        item.getChildren().addAll(ico, lbl);
        item.setOnMouseClicked(e -> {
            showPage(pageId);
            if (!"__logout".equals(pageId) && menuVisible) toggleMenu();
        });
        return item;
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }
}