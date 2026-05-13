package com.smartlib.ui.pages;

import com.smartlib.model.Transaction;
import com.smartlib.service.AuthService;
import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.time.LocalDate;

/**
 * Read-only borrowing history for the currently-logged-in student.
 * Shows all of their borrows (active + returned) with status and fine.
 */
public class StudentHistoryPage {

    private final LibraryService svc = LibraryService.getInstance();
    private final AuthService auth = AuthService.getInstance();

    public Node build() {
        VBox page = new VBox(16);
        page.getStylesheets().add(getClass().getResource("/css/history-table.css").toExternalForm());
        page.setPadding(new Insets(22, 24, 22, 24));
        page.getStyleClass().add("page");

        VBox card = UiFactory.card("📜  My Borrowing History");

        ObservableList<Transaction> myBorrows = svc.getTransactionsForMember(auth.getCurrentName());

        TableView<Transaction> tv = buildTable(myBorrows);
        VBox.setVgrow(tv, Priority.ALWAYS);
        card.getChildren().add(tv);
        VBox.setVgrow(card, Priority.ALWAYS);

        if (myBorrows.isEmpty()) {
            HBox empty = UiFactory.alertRow("📚",
                    "No borrows yet",
                    "Your borrowing history will appear here once an admin issues a book to you.",
                    "notif-green");
            card.getChildren().add(empty);
        }

        page.getChildren().add(card);
        return page;
    }

    @SuppressWarnings("unchecked")
    private TableView<Transaction> buildTable(ObservableList<Transaction> data) {
        TableView<Transaction> tv = new TableView<>(data);
        tv.getStyleClass().add("history-table");
        tv.setFixedCellSize(-1);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Transaction, String> c1 = tc("Txn ID",  "txnId",     90);
        TableColumn<Transaction, String> c2 = tc("Book",    "bookTitle", 220);
        TableColumn<Transaction, LocalDate> c3 = new TableColumn<>("Issue Date");
        c3.setCellValueFactory(d -> d.getValue().issueDateProperty());
        c3.setMinWidth(110);
        TableColumn<Transaction, LocalDate> c4 = new TableColumn<>("Due Date");
        c4.setCellValueFactory(d -> d.getValue().dueDateProperty());
        c4.setMinWidth(110);

        TableColumn<Transaction, Void> c5 = new TableColumn<>("Status");
        c5.setMinWidth(140);
        c5.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                setGraphic(UiFactory.statusPill(getTableRow().getItem().getDueStatus()));
            }
        });

        TableColumn<Transaction, Void> c6 = new TableColumn<>("Fine (৳)");
        c6.setMinWidth(90);
        c6.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) { setText(null); setGraphic(null); return; }
                double fine = getTableRow().getItem().getFine();
                Label l = new Label(fine > 0 ? "৳ " + (int) fine : "৳ 0");
                l.setStyle(fine > 0 ? "-fx-text-fill:#f87171;-fx-font-weight:bold;" : "-fx-text-fill:#6b7280;");
                setGraphic(l);
            }
        });

        tv.getColumns().addAll(c1, c2, c3, c4, c5, c6);
        return tv;
    }

    private <T> TableColumn<Transaction, T> tc(String h, String prop, double w) {
        TableColumn<Transaction, T> c = new TableColumn<>(h);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setMinWidth(w); return c;
    }
}