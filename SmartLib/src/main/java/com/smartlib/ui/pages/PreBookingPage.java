package com.smartlib.ui.pages;

import com.smartlib.model.Book;
import com.smartlib.model.PreBooking;
import com.smartlib.service.AuthService;
import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.time.LocalDate;

public class PreBookingPage {

    private final LibraryService svc = LibraryService.getInstance();
    private final AuthService auth = AuthService.getInstance();

    /** Backing list, refreshed after add/cancel. */
    private final ObservableList<PreBooking> preBookings = FXCollections.observableArrayList();

    public Node build() {
        ScrollPane scroll = new ScrollPane();
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("edge-to-edge");

        VBox page = new VBox(16);
        page.getStylesheets().add(getClass().getResource("/css/prebooking-table.css").toExternalForm());
        page.setPadding(new Insets(22, 24, 22, 24));
        page.getStyleClass().add("page");

        refreshPreBookings();
        page.getChildren().addAll(buildForm(), buildTable());
        scroll.setContent(page);
        return scroll;
    }

    private void refreshPreBookings() {
        if (auth.isAdmin()) {
            preBookings.setAll(svc.getPreBookings());
        } else {
            preBookings.setAll(svc.getPreBookingsForMember(auth.getCurrentName()));
        }
    }

    // ── Form ──────────────────────────────────────────────────────────────────

    private VBox buildForm() {
        VBox card = UiFactory.card("🔖  Advanced Pre-Booking");
        card.setMaxWidth(680);

        HBox info = UiFactory.alertRow("ℹ️",
                "How Pre-Booking Works",
                "Reserved copies are immediately deducted from available quantity. Prevents double allocation.",
                "notif-green");

        GridPane grid = new GridPane();
        grid.setHgap(14); grid.setVgap(12);
        grid.setPadding(new Insets(18, 18, 10, 18));

        boolean isStudent = auth.isStudent();

        TextField fName  = field("e.g. Sheak Islam");
        TextField fId    = field("e.g. 0812410205101014");
        TextField fBatch = field("e.g. Batch 14");

        if (isStudent) {
            // Student: pre-fill from session, lock fields
            fName.setText(auth.getCurrentName() != null ? auth.getCurrentName() : "");
            fId.setText(auth.getCurrentStudentId() != null ? auth.getCurrentStudentId() : "");
            fName.setEditable(false);
            fId.setEditable(false);
            fName.setStyle("-fx-opacity:0.85;");
            fId.setStyle("-fx-opacity:0.85;");
        }

        ComboBox<Book> cbBook = new ComboBox<>();
        cbBook.setMaxWidth(Double.MAX_VALUE);
        cbBook.getStyleClass().add("combo-dark");
        // Only show books with available copies for booking
        svc.getBooks().filtered(b -> b.getAvailable() > 0).forEach(cbBook.getItems()::add);
        cbBook.setButtonCell(bookCell());
        cbBook.setCellFactory(lv -> bookCell());

        DatePicker dpPickup = new DatePicker(LocalDate.now().plusDays(4));
        dpPickup.getStyleClass().add("dark-datepicker");
        dpPickup.setMaxWidth(Double.MAX_VALUE);

        grid.addRow(0, lbl("Student Name"), fName,   lbl("Student ID"), fId);
        grid.addRow(1, lbl("Batch"),        fBatch,  lbl("Pickup Date"), dpPickup);
        grid.add(lbl("Book"), 0, 2);
        grid.add(cbBook, 1, 2, 3, 1);

        for (int i = 0; i < 4; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setHgrow(i % 2 == 1 ? Priority.ALWAYS : Priority.NEVER);
            if (i % 2 == 0) cc.setMinWidth(100);
            grid.getColumnConstraints().add(cc);
        }

        Label feedback = new Label();
        feedback.getStyleClass().add("feedback-label");
        feedback.setPadding(new Insets(0, 18, 0, 18));

        Button confirm = new Button("🔖  Confirm Pre-Booking");
        confirm.getStyleClass().addAll("btn", "btn-primary");
        Button cancel = new Button("Clear");
        cancel.getStyleClass().addAll("btn", "btn-outline");

        confirm.setOnAction(e -> {
            String name = fName.getText().trim();
            String sid  = fId.getText().trim();
            Book book = cbBook.getValue();
            if (name.isBlank() || sid.isBlank() || book == null) {
                feedback.setText("⚠ Please fill all required fields.");
                feedback.setStyle("-fx-text-fill:#f87171;");
                return;
            }
            String err = svc.addPreBooking(name, sid, book, dpPickup.getValue());
            if (err != null) {
                feedback.setText("⚠ " + err);
                feedback.setStyle("-fx-text-fill:#f87171;");
                return;
            }
            feedback.setText("✅ Pre-booking confirmed!");
            feedback.setStyle("-fx-text-fill:#6ee7b7;");
            // Refresh
            cbBook.getItems().clear();
            svc.getBooks().filtered(b -> b.getAvailable() > 0).forEach(cbBook.getItems()::add);
            cbBook.setValue(null);
            if (!isStudent) {
                fName.clear(); fId.clear(); fBatch.clear();
            }
            refreshPreBookings();
        });

        cancel.setOnAction(e -> {
            cbBook.setValue(null);
            if (!isStudent) { fName.clear(); fId.clear(); fBatch.clear(); }
            feedback.setText("");
        });

        HBox btns = new HBox(10, confirm, cancel);
        btns.setPadding(new Insets(6, 18, 18, 18));

        VBox infoWrap = new VBox(info);
        infoWrap.setPadding(new Insets(0, 18, 10, 18));

        card.getChildren().addAll(grid, infoWrap, feedback, btns);
        return card;
    }

    // ── Table ─────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private VBox buildTable() {
        VBox card = UiFactory.card(auth.isAdmin() ? "📋  All Pre-Bookings" : "📋  My Pre-Bookings");

        TableView<PreBooking> tv = new TableView<>(preBookings);
        tv.getStyleClass().add("prebooking-table");
        tv.setFixedCellSize(-1);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tv.setPrefHeight(220);

        TableColumn<PreBooking, String> c1 = tc("Booking ID",  "bookingId",   110);
        TableColumn<PreBooking, String> c2 = tc("Student",     "studentName", 160);
        TableColumn<PreBooking, String> c3 = tc("Book",        "bookTitle",   220);
        TableColumn<PreBooking, LocalDate> c4 = new TableColumn<>("Pickup Date");
        c4.setCellValueFactory(d -> d.getValue().pickupDateProperty());
        c4.setMinWidth(120);

        TableColumn<PreBooking, Void> cStatus = new TableColumn<>("Status");
        cStatus.setMinWidth(120);
        cStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) { setGraphic(null); return; }
                setGraphic(UiFactory.statusPill(getTableRow().getItem().getStatus()));
            }
        });

        // Action column — Cancel for student (own only), Cancel/Approve for admin
        TableColumn<PreBooking, Void> cAction = new TableColumn<>("Action");
        cAction.setMinWidth(170);
        cAction.setCellFactory(col -> new TableCell<>() {
            private final Button cancelBtn = new Button("Cancel");
            private final Button approveBtn = new Button("Approve");
            private final HBox box = new HBox(6, cancelBtn);
            {
                cancelBtn.getStyleClass().addAll("btn", "btn-danger", "btn-sm");
                approveBtn.getStyleClass().addAll("btn", "btn-primary", "btn-sm");
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                PreBooking pb = getTableRow().getItem();
                String st = pb.getStatus();
                boolean isCancellable = !"CANCELLED".equalsIgnoreCase(st);
                box.getChildren().clear();
                if (isCancellable) {
                    cancelBtn.setOnAction(e -> {
                        svc.cancelPreBooking(pb.getBookingId());
                        refreshPreBookings();
                    });
                    box.getChildren().add(cancelBtn);
                    if (auth.isAdmin() && "PENDING".equalsIgnoreCase(st)) {
                        approveBtn.setOnAction(e -> {
                            svc.approvePreBooking(pb.getBookingId());
                            refreshPreBookings();
                        });
                        box.getChildren().add(approveBtn);
                    }
                }
                setGraphic(box);
            }
        });

        if (auth.isAdmin()) {
            tv.getColumns().addAll(c1, c2, c3, c4, cStatus, cAction);
        } else {
            // Student: hide the "Student" column since it's always them
            tv.getColumns().addAll(c1, c3, c4, cStatus, cAction);
        }
        card.getChildren().add(tv);
        return card;
    }

    private ListCell<Book> bookCell() {
        return new ListCell<>() {
            @Override protected void updateItem(Book b, boolean empty) {
                super.updateItem(b, empty);
                setText(b == null ? "" : "#" + b.getDisplayId() + " · " + b.getTitle());
            }
        };
    }

    private <T> TableColumn<PreBooking, T> tc(String h, String prop, double w) {
        TableColumn<PreBooking, T> c = new TableColumn<>(h);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setMinWidth(w); return c;
    }
    private TextField field(String p) {
        TextField t = new TextField(); t.setPromptText(p); t.getStyleClass().add("dark-field"); return t;
    }
    private Label lbl(String text) {
        Label l = new Label(text); l.getStyleClass().add("form-label"); return l;
    }
}