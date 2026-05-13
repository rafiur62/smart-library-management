package com.smartlib.ui.pages;

import com.smartlib.model.Book;
import com.smartlib.service.AuthService;
import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class BooksPage {

    private final LibraryService svc = LibraryService.getInstance();
    private final AuthService auth = AuthService.getInstance();

    private final ObservableList<Book> books = FXCollections.observableArrayList();

    public Node build() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(22, 24, 22, 24));
        String css = getClass().getResource("/css/books-table.css").toExternalForm();
        page.getStylesheets().add(css);
        page.getStyleClass().add("page");

        TextField search = new TextField();
        search.setPromptText("🔍  Search by title, author, or ID…");
        search.getStyleClass().add("dark-field");
        search.setPrefWidth(320);

        VBox card;
        if (auth.isAdmin()) {
            Button addBtn = new Button("+ Add Book");
            addBtn.getStyleClass().addAll("btn", "btn-primary");
            addBtn.setOnAction(e -> showAddBookDialog());
            card = UiFactory.cardWithAction("📖  Book Inventory", search, addBtn);
        } else {
            card = UiFactory.cardWithAction("📖  Book Catalog", search);
        }
        VBox.setVgrow(card, Priority.ALWAYS);

        books.setAll(svc.getBooks());
        TableView<Book> table = buildTable(search);
        card.getChildren().add(table);
        VBox.setVgrow(table, Priority.ALWAYS);

        page.getChildren().add(card);
        return page;
    }

    private TableView<Book> buildTable(TextField search) {
        FilteredList<Book> filtered = new FilteredList<>(books, b -> true);
        search.textProperty().addListener((obs, oldVal, newVal) -> {
            String q = newVal.toLowerCase();
            filtered.setPredicate(book -> q.isBlank()
                    || book.getTitle().toLowerCase().contains(q)
                    || book.getAuthor().toLowerCase().contains(q)
                    || book.getIsbn().toLowerCase().contains(q)
                    || String.valueOf(book.getDisplayId()).contains(q));
        });

        TableView<Book> tv = new TableView<>(filtered);
        tv.getStyleClass().add("dark-table");
        tv.setFixedCellSize(-1);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Book, Integer> idCol = new TableColumn<>("Book ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("displayId"));
        idCol.setMinWidth(80);

        tv.getColumns().add(idCol);
        tv.getColumns().addAll(
                col("Title",    "title",    250),
                col("Author",   "author",   180),
                col("ISBN",     "isbn",     140),
                colInt("Total", "totalQty",  70),
                colInt("Avail", "available", 70),
                colInt("Resv",  "reserved",  70),
                statusColumn()
        );
        if (auth.isAdmin()) {
            tv.getColumns().add(actionColumn(tv));
        }
        return tv;
    }

    private TableColumn<Book, String> col(String label, String prop, double width) {
        TableColumn<Book, String> c = new TableColumn<>(label);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setMinWidth(width);
        return c;
    }

    private TableColumn<Book, Integer> colInt(String label, String prop, double width) {
        TableColumn<Book, Integer> c = new TableColumn<>(label);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setMinWidth(width);
        return c;
    }

    private TableColumn<Book, Void> statusColumn() {
        TableColumn<Book, Void> col = new TableColumn<>("Status");
        col.setMinWidth(130);
        col.setCellFactory(param -> new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(UiFactory.statusPill(getTableRow().getItem().getStatus()));
                }
            }
        });
        return col;
    }

    // ── Action column: Update + Delete buttons ────────────────────────────────

    private TableColumn<Book, Void> actionColumn(TableView<Book> tv) {
        TableColumn<Book, Void> col = new TableColumn<>("Action");
        col.setMinWidth(180);
        col.setCellFactory(param -> new TableCell<>() {

            private final Button updateBtn = new Button("✎ Update");
            private final Button deleteBtn = new Button("🗑 Delete");
            private final HBox box = new HBox(6, updateBtn, deleteBtn);

            {
                updateBtn.getStyleClass().addAll("btn", "btn-primary", "btn-sm");
                deleteBtn.getStyleClass().addAll("btn", "btn-danger", "btn-sm");
                box.setAlignment(Pos.CENTER_LEFT);

                updateBtn.setOnAction(e -> {
                    Book b = getTableView().getItems().get(getIndex());
                    showUpdateDialog(b);
                });

                deleteBtn.setOnAction(e -> {
                    Book b = getTableView().getItems().get(getIndex());
                    confirmAndDelete(b);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(box);
                }
            }
        });
        return col;
    }

    // ── Update Dialog ─────────────────────────────────────────────────────────

    private void showUpdateDialog(Book book) {
        Stage dlg = new Stage();
        dlg.initModality(Modality.APPLICATION_MODAL);
        dlg.setTitle("Update Book Quantity");

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(20));
        grid.setHgap(12);
        grid.setVgap(12);
        grid.getStyleClass().add("main-area");

        // Read-only info labels
        Label lTitle  = infoValueLabel(book.getTitle());
        Label lAuthor = infoValueLabel(book.getAuthor());
        Label lIsbn   = infoValueLabel(book.getIsbn());
        Label lStock  = infoValueLabel(book.getTotalQty() + " total  /  " + book.getAvailable() + " available");

        // Spinner for additional copies
        Spinner<Integer> spinner = new Spinner<>(1, 9999, 1);
        spinner.setEditable(true);
        spinner.getStyleClass().add("dark-field");
        spinner.setPrefWidth(140);

        Label feedback = new Label();
        feedback.setStyle("-fx-text-fill:#f87171;");

        grid.add(formLabel("Title:"),          0, 0); grid.add(lTitle,   1, 0);
        grid.add(formLabel("Author:"),         0, 1); grid.add(lAuthor,  1, 1);
        grid.add(formLabel("ISBN:"),           0, 2); grid.add(lIsbn,    1, 2);
        grid.add(formLabel("Current Stock:"),  0, 3); grid.add(lStock,   1, 3);
        grid.add(new Separator(),              0, 4, 2, 1);
        grid.add(formLabel("Add Copies:"),     0, 5); grid.add(spinner,  1, 5);
        grid.add(feedback,                     0, 6, 2, 1);

        Button confirmBtn = new Button("✅ Update");
        confirmBtn.getStyleClass().addAll("btn", "btn-primary");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().addAll("btn", "btn-outline");
        cancelBtn.setOnAction(e -> dlg.close());

        confirmBtn.setOnAction(e -> {
            feedback.setText("");
            int qty;
            try {
                spinner.getValueFactory().setValue(
                        Integer.parseInt(spinner.getEditor().getText().trim()));
                qty = spinner.getValue();
            } catch (NumberFormatException ex) {
                feedback.setText("⚠ Please enter a valid number.");
                return;
            }
            String err = svc.updateBookQuantity(book.getId(), qty);
            if (err != null) {
                feedback.setText("⚠ " + err);
            } else {
                refreshBooks();
                dlg.close();
            }
        });

        HBox footer = new HBox(10, cancelBtn, confirmBtn);
        footer.setAlignment(Pos.CENTER_RIGHT);
        grid.add(footer, 1, 7);

        Scene scene = new Scene(grid);
        scene.getStylesheets().add(getClass().getResource("/css/dark-theme.css").toExternalForm());
        dlg.setScene(scene);
        dlg.showAndWait();
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    private void confirmAndDelete(Book b) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setTitle("Delete Book");
        a.setHeaderText("Delete \"" + b.getTitle() + "\" (ID " + b.getDisplayId() + ")?");
        a.setContentText("This cannot be undone. Books with active borrows cannot be deleted.");
        a.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                String err = svc.deleteBook(b.getId());
                if (err != null) {
                    new Alert(Alert.AlertType.ERROR, err).showAndWait();
                } else {
                    refreshBooks();
                }
            }
        });
    }

    private void refreshBooks() {
        books.setAll(svc.getBooks());
    }

    // ── Add Book Dialog (unchanged) ───────────────────────────────────────────

    private void showAddBookDialog() {
        Stage dlg = new Stage();
        dlg.initModality(Modality.APPLICATION_MODAL);
        dlg.setTitle("Add New Book");

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(20));
        grid.setHgap(12);
        grid.setVgap(12);
        grid.getStyleClass().add("main-area");

        TextField fTitle  = field("Book Title");
        TextField fAuthor = field("Author Name");
        TextField fIsbn   = field("ISBN Number");
        TextField fQty    = field("Quantity");

        Label info = new Label("Book ID will be assigned automatically.");
        info.setStyle("-fx-text-fill:#94a3b8;-fx-font-size:11px;");

        Label feedback = new Label();
        feedback.setStyle("-fx-text-fill:#f87171;");

        grid.add(info,                  0, 0, 2, 1);
        grid.add(new Label("Title:"),   0, 1); grid.add(fTitle,  1, 1);
        grid.add(new Label("Author:"),  0, 2); grid.add(fAuthor, 1, 2);
        grid.add(new Label("ISBN:"),    0, 3); grid.add(fIsbn,   1, 3);
        grid.add(new Label("Qty:"),     0, 4); grid.add(fQty,    1, 4);
        grid.add(feedback,              0, 5, 2, 1);

        for (Node n : grid.getChildren()) {
            if (n instanceof Label lbl && lbl != info && lbl != feedback) {
                lbl.getStyleClass().add("form-label");
            }
        }

        Button save = new Button("✅ Add Book");
        save.getStyleClass().addAll("btn", "btn-primary");
        save.setOnAction(e -> {
            String title  = fTitle.getText().trim();
            String author = fAuthor.getText().trim();
            String isbn   = fIsbn.getText().trim();
            String qtyStr = fQty.getText().trim();
            if (title.isBlank() || author.isBlank() || isbn.isBlank() || qtyStr.isBlank()) {
                feedback.setText("⚠ All fields are required.");
                return;
            }
            int qty;
            try { qty = Integer.parseInt(qtyStr); }
            catch (NumberFormatException ex) {
                feedback.setText("⚠ Quantity must be a number.");
                return;
            }
            if (qty < 1) { feedback.setText("⚠ Quantity must be at least 1."); return; }

            Book newBook = new Book("", title, author, isbn, qty, qty, 0);
            String err = svc.addBook(newBook);
            if (err != null) {
                feedback.setText("⚠ " + err);
            } else {
                refreshBooks();
                dlg.close();
            }
        });

        Button cancel = new Button("Cancel");
        cancel.getStyleClass().addAll("btn", "btn-outline");
        cancel.setOnAction(e -> dlg.close());

        HBox footer = new HBox(10, cancel, save);
        footer.setAlignment(Pos.CENTER_RIGHT);
        grid.add(footer, 1, 6);

        Scene scene = new Scene(grid);
        scene.getStylesheets().add(getClass().getResource("/css/dark-theme.css").toExternalForm());
        dlg.setScene(scene);
        dlg.showAndWait();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private TextField field(String prompt) {
        TextField t = new TextField();
        t.setPromptText(prompt);
        t.getStyleClass().add("dark-field");
        return t;
    }

    private Label formLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("form-label");
        return l;
    }

    private Label infoValueLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill:#cbd5e1;-fx-font-size:13px;");
        return l;
    }
}