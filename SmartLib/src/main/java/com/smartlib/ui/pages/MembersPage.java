package com.smartlib.ui.pages;

import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * Admin-only page showing two separate record sections:
 *  1. Registered Admins
 *  2. Registered Students
 * Both tables use the same white themed style as other pages.
 */
public class MembersPage {

    private final LibraryService svc = LibraryService.getInstance();

    public Node build() {
        VBox page = new VBox(20);
        // Load the same CSS used by ReturnPage / StudentHistoryPage / BorrowPage
        page.getStylesheets().add(getClass().getResource("/css/history-table.css").toExternalForm());
        page.setPadding(new Insets(22, 24, 22, 24));
        page.getStyleClass().add("page");

        page.getChildren().addAll(
                buildSection("ADMIN"),
                buildSection("STUDENT")
        );
        return page;
    }

    // ── One section (admin or student) ────────────────────────────────────────

    private VBox buildSection(String role) {
        boolean isAdmin = "ADMIN".equals(role);

        TextField search = new TextField();
        search.setPromptText("🔍  Search by name or " + (isAdmin ? "Admin ID…" : "Student ID…"));
        search.getStyleClass().add("dark-field");
        search.setPrefWidth(280);

        String title = isAdmin ? "👤  Registered Admins" : "🎓  Registered Students";
        VBox card = UiFactory.cardWithAction(title, search);

        ObservableList<LibraryService.UserRecord> all =
                FXCollections.observableArrayList(svc.getUsersByRole(role));

        FilteredList<LibraryService.UserRecord> filtered = new FilteredList<>(all, u -> true);
        search.textProperty().addListener((obs, o, q) -> {
            String lq = q.toLowerCase();
            filtered.setPredicate(u -> lq.isBlank()
                    || u.name().toLowerCase().contains(lq)
                    || (u.uniqueId() != null && u.uniqueId().toLowerCase().contains(lq))
                    || u.username().toLowerCase().contains(lq));
        });

        TableView<LibraryService.UserRecord> tv = buildTable(filtered, isAdmin);
        VBox.setVgrow(tv, Priority.ALWAYS);
        card.getChildren().add(tv);
        VBox.setVgrow(card, Priority.SOMETIMES);
        return card;
    }

    // ── Table ─────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private TableView<LibraryService.UserRecord> buildTable(
            FilteredList<LibraryService.UserRecord> data, boolean isAdmin) {

        TableView<LibraryService.UserRecord> tv = new TableView<>(data);
        // "history-table" = white background, black borders — same as other pages
        tv.getStyleClass().add("history-table");
        tv.setFixedCellSize(-1);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tv.setPrefHeight(230);

        // Serial #
        TableColumn<LibraryService.UserRecord, String> cSerial = new TableColumn<>("#");
        cSerial.setMinWidth(45);
        cSerial.setMaxWidth(55);
        cSerial.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty ? null : String.valueOf(getIndex() + 1));
            }
        });

        TableColumn<LibraryService.UserRecord, String> cName = new TableColumn<>("Full Name");
        cName.setMinWidth(200);
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name()));

        TableColumn<LibraryService.UserRecord, String> cUser = new TableColumn<>("Username");
        cUser.setMinWidth(150);
        cUser.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().username()));

        String idHeader = isAdmin ? "Admin ID" : "Student ID";
        TableColumn<LibraryService.UserRecord, String> cId = new TableColumn<>(idHeader);
        cId.setMinWidth(180);
        cId.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().uniqueId() != null ? d.getValue().uniqueId() : "—"));

        // Role pill — same style as status pills used in other tables
        TableColumn<LibraryService.UserRecord, Void> cRolePill = new TableColumn<>("Role");
        cRolePill.setMinWidth(110);
        cRolePill.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                String r = getTableRow().getItem().role();
                Label pill = new Label(r);
                pill.getStyleClass().add("status-pill");
                pill.getStyleClass().add("ADMIN".equals(r) ? "pill-reserved" : "pill-available");
                setGraphic(pill);
            }
        });

        tv.getColumns().addAll(cSerial, cName, cUser, cId, cRolePill);
        return tv;
    }
}