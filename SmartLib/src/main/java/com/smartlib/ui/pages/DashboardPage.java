package com.smartlib.ui.pages;

import com.smartlib.model.PreBooking;
import com.smartlib.model.Transaction;
import com.smartlib.service.AuthService;
import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.*;

import java.util.function.Consumer;

public class DashboardPage {

    private final LibraryService svc = LibraryService.getInstance();
    private final AuthService auth = AuthService.getInstance();
    private final Consumer<String> pageNavigator;

    public DashboardPage(Consumer<String> pageNavigator) {
        this.pageNavigator = pageNavigator;
    }

    public Node build() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(22, 24, 22, 24));
        page.getStyleClass().add("page");

        if (auth.isAdmin()) buildAdminDashboard(page);
        else                buildStudentDashboard(page);

        return page;
    }

    // ── Admin Dashboard ───────────────────────────────────────────────────────

    private void buildAdminDashboard(VBox page) {
        HBox row1 = new HBox(14);
        VBox s1 = UiFactory.statCard("Total Books",  String.valueOf(svc.totalBooks()),    "Across all categories", "blue");
        VBox s2 = UiFactory.statCard("Available",    String.valueOf(svc.totalAvailable()),"Ready to borrow",       "green");
        VBox s3 = UiFactory.statCard("Borrowed",     String.valueOf(svc.totalBorrowed()), "Currently issued",      "yellow");
        VBox s4 = UiFactory.statCard("Overdue",      String.valueOf(svc.totalOverdue()),  "Needs attention",       "red");

        s1.setOnMouseClicked(e -> pageNavigator.accept("books"));
        s2.setOnMouseClicked(e -> pageNavigator.accept("books"));
        s3.setOnMouseClicked(e -> pageNavigator.accept("history"));
        s4.setOnMouseClicked(e -> pageNavigator.accept("notif"));

        for (VBox v : new VBox[]{s1,s2,s3,s4}) HBox.setHgrow(v, Priority.ALWAYS);
        row1.getChildren().addAll(s1, s2, s3, s4);

        HBox row2 = new HBox(14);
        VBox r1 = UiFactory.statCard("Reserved (Pre-booked)", String.valueOf(svc.totalReserved()), null, "yellow");
        VBox r2 = UiFactory.statCard("Due Today",             String.valueOf(svc.dueToday()),      null, "red");
        VBox r3 = UiFactory.statCard("Active Members",        String.valueOf(svc.activeMembers()), null, "blue");

        r1.setOnMouseClicked(e -> pageNavigator.accept("prebook"));
        r2.setOnMouseClicked(e -> pageNavigator.accept("notif"));
        r3.setOnMouseClicked(e -> pageNavigator.accept("analytics"));

        for (VBox v : new VBox[]{r1,r2,r3}) HBox.setHgrow(v, Priority.ALWAYS);
        row2.getChildren().addAll(r1, r2, r3);

        VBox alertsCard = UiFactory.card("🔔  Recent Alerts");
        VBox alertBody = new VBox(8);
        alertBody.setPadding(new Insets(12, 14, 14, 14));

        svc.getTransactions().forEach(t -> {
            HBox alertRow;
            if (!t.isReturned() && t.daysLeft() < 0) {
                alertRow = UiFactory.alertRow("⚠️",
                        "Overdue: \"" + t.getBookTitle() + "\" — " + t.getStudentName() + " (ID: " + t.getStudentId() + ")",
                        "Overdue by " + Math.abs(t.daysLeft()) + " days · Due: " + t.getDueDate(),
                        "notif-red");
            } else if (!t.isReturned() && t.daysLeft() == 0) {
                alertRow = UiFactory.alertRow("🕐",
                        "Due Today: \"" + t.getBookTitle() + "\" — " + t.getStudentName() + " (ID: " + t.getStudentId() + ")",
                        "Return by end of day to avoid fine",
                        "notif-warn");
            } else if (t.isReturned()) {
                alertRow = UiFactory.alertRow("✅",
                        "Returned: \"" + t.getBookTitle() + "\" — " + t.getStudentName() + " (ID: " + t.getStudentId() + ")",
                        "Returned · " + t.getDueDate(),
                        "notif-green");
            } else {
                alertRow = null;
            }
            if (alertRow != null) {
                alertRow.setOnMouseClicked(e -> pageNavigator.accept("notif"));
                alertBody.getChildren().add(alertRow);
            }
        });

        if (alertBody.getChildren().isEmpty()) {
            HBox r = UiFactory.alertRow("✅", "All books are on time!",
                    "No overdue or due-today items.", "notif-green");
            r.setOnMouseClicked(e -> pageNavigator.accept("notif"));
            alertBody.getChildren().add(r);
        }

        alertsCard.getChildren().add(alertBody);
        VBox.setVgrow(alertsCard, Priority.ALWAYS);
        page.getChildren().addAll(row1, row2, alertsCard);
    }

    // ── Student Dashboard ─────────────────────────────────────────────────────

    private void buildStudentDashboard(VBox page) {
        // My stats
        var myBorrows = svc.getTransactionsForMember(auth.getCurrentName());
        long myActive   = myBorrows.stream().filter(t -> !t.isReturned()).count();
        long myOverdue  = myBorrows.stream().filter(t -> !t.isReturned() && t.daysLeft() < 0).count();
        long myReturned = myBorrows.stream().filter(Transaction::isReturned).count();
        long myPrebook  = svc.getPreBookingsForMember(auth.getCurrentName())
                .stream()
                .filter(p -> !"CANCELLED".equalsIgnoreCase(p.getStatus()))
                .count();

        HBox row1 = new HBox(14);
        VBox s1 = UiFactory.statCard("Books in Library", String.valueOf(svc.totalBooks()),     "Browse the catalog", "blue");
        VBox s2 = UiFactory.statCard("Available Now",    String.valueOf(svc.totalAvailable()), "Ready to borrow",    "green");
        VBox s3 = UiFactory.statCard("My Active Loans",  String.valueOf(myActive),             "Currently with me",  "yellow");
        VBox s4 = UiFactory.statCard("My Overdue",       String.valueOf(myOverdue),            "Return ASAP",        "red");

        s1.setOnMouseClicked(e -> pageNavigator.accept("books"));
        s2.setOnMouseClicked(e -> pageNavigator.accept("books"));
        s3.setOnMouseClicked(e -> pageNavigator.accept("history"));
        s4.setOnMouseClicked(e -> pageNavigator.accept("notif"));

        for (VBox v : new VBox[]{s1, s2, s3, s4}) HBox.setHgrow(v, Priority.ALWAYS);
        row1.getChildren().addAll(s1, s2, s3, s4);

        HBox row2 = new HBox(14);
        VBox r1 = UiFactory.statCard("My Pre-Bookings", String.valueOf(myPrebook),  null, "yellow");
        VBox r2 = UiFactory.statCard("My Returned",     String.valueOf(myReturned), null, "green");
        r1.setOnMouseClicked(e -> pageNavigator.accept("prebook"));
        r2.setOnMouseClicked(e -> pageNavigator.accept("history"));
        for (VBox v : new VBox[]{r1, r2}) HBox.setHgrow(v, Priority.ALWAYS);
        row2.getChildren().addAll(r1, r2);

        // My alerts
        VBox alertsCard = UiFactory.card("🔔  My Alerts");
        VBox alertBody = new VBox(8);
        alertBody.setPadding(new Insets(12, 14, 14, 14));

        for (Transaction t : myBorrows) {
            HBox r;
            if (!t.isReturned() && t.daysLeft() < 0) {
                r = UiFactory.alertRow("⚠️",
                        "Overdue: \"" + t.getBookTitle() + "\"",
                        "Overdue by " + Math.abs(t.daysLeft()) + " days · Due: " + t.getDueDate() +
                                " · Estimated fine: ৳" + (int) t.getFine(),
                        "notif-red");
            } else if (!t.isReturned() && t.daysLeft() == 0) {
                r = UiFactory.alertRow("🕐",
                        "Due Today: \"" + t.getBookTitle() + "\"",
                        "Return by end of day to avoid fine",
                        "notif-warn");
            } else if (!t.isReturned() && t.daysLeft() <= 3) {
                r = UiFactory.alertRow("⏰",
                        "Due Soon: \"" + t.getBookTitle() + "\"",
                        "Due in " + t.daysLeft() + " day(s) — " + t.getDueDate(),
                        "notif-warn");
            } else continue;
            r.setOnMouseClicked(e -> pageNavigator.accept("notif"));
            alertBody.getChildren().add(r);
        }

        for (PreBooking pb : svc.getPreBookingsForMember(auth.getCurrentName())) {
            if ("CANCELLED".equalsIgnoreCase(pb.getStatus())) continue;
            HBox r = UiFactory.alertRow("🔖",
                    "Pre-Booking " + pb.getStatus() + ": \"" + pb.getBookTitle() + "\"",
                    "Pickup: " + pb.getPickupDate(),
                    "notif-green");
            r.setOnMouseClicked(e -> pageNavigator.accept("prebook"));
            alertBody.getChildren().add(r);
        }

        if (alertBody.getChildren().isEmpty()) {
            HBox r = UiFactory.alertRow("✅", "All clear!",
                    "No overdue books or pending alerts. Browse the catalog to discover something new.",
                    "notif-green");
            r.setOnMouseClicked(e -> pageNavigator.accept("books"));
            alertBody.getChildren().add(r);
        }

        alertsCard.getChildren().add(alertBody);
        VBox.setVgrow(alertsCard, Priority.ALWAYS);
        page.getChildren().addAll(row1, row2, alertsCard);
    }
}