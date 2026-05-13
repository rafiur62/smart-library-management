package com.smartlib.ui.pages;

import com.smartlib.model.PreBooking;
import com.smartlib.model.Transaction;
import com.smartlib.service.AuthService;
import com.smartlib.service.LibraryService;
import com.smartlib.ui.UiFactory;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.*;

public class NotificationsPage {

    private final LibraryService svc = LibraryService.getInstance();
    private final AuthService auth = AuthService.getInstance();

    public Node build() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(22, 24, 22, 24));
        page.getStyleClass().add("page");

        VBox card = UiFactory.card(auth.isAdmin()
                ? "🔔  Smart Notification Center"
                : "🔔  My Notifications");
        VBox body = new VBox(8);
        body.setPadding(new Insets(14, 14, 14, 14));

        ObservableList<Transaction> txns = auth.isAdmin()
                ? svc.getTransactions()
                : svc.getTransactionsForMember(auth.getCurrentName());
        ObservableList<PreBooking> pbs = auth.isAdmin()
                ? svc.getPreBookings()
                : svc.getPreBookingsForMember(auth.getCurrentName());

        boolean any = false;

        // Active borrows: overdue, due today, due soon
        for (Transaction t : txns) {
            if (t.isReturned()) continue;
            long d = t.daysLeft();
            String studentLabel = auth.isAdmin() ? " — " + t.getStudentName() : "";
            if (d < 0) {
                body.getChildren().add(UiFactory.alertRow("🚨",
                        "OVERDUE: \"" + t.getBookTitle() + "\"" + studentLabel,
                        "Was due " + t.getDueDate() + " · Overdue by " + Math.abs(d) + " days · Estimated fine: ৳" + (int) t.getFine(),
                        "notif-red"));
                any = true;
            } else if (d == 0) {
                body.getChildren().add(UiFactory.alertRow("⏰",
                        "DUE TODAY: \"" + t.getBookTitle() + "\"" + studentLabel,
                        "Return by end of today (" + t.getDueDate() + ") to avoid fine",
                        "notif-warn"));
                any = true;
            } else if (d <= 3) {
                body.getChildren().add(UiFactory.alertRow("⏰",
                        "DUE SOON: \"" + t.getBookTitle() + "\"" + studentLabel,
                        "Due in " + d + " day(s) — " + t.getDueDate(),
                        "notif-warn"));
                any = true;
            }
        }

        // Returned items
        for (Transaction t : txns) {
            if (!t.isReturned()) continue;
            String studentLabel = auth.isAdmin() ? " — " + t.getStudentName() : "";
            body.getChildren().add(UiFactory.alertRow("✅",
                    "RETURNED: \"" + t.getBookTitle() + "\"" + studentLabel,
                    "Returned · " + t.getDueDate() + " · No fine",
                    "notif-green"));
        }

        // Pre-booking confirmations
        for (PreBooking pb : pbs) {
            if ("CANCELLED".equalsIgnoreCase(pb.getStatus())) continue;
            String studentLabel = auth.isAdmin() ? " — " + pb.getStudentName() : "";
            body.getChildren().add(UiFactory.alertRow("🔖",
                    "PRE-BOOKING " + pb.getStatus() + ": \"" + pb.getBookTitle() + "\"" + studentLabel,
                    "Pickup scheduled: " + pb.getPickupDate(),
                    "notif-green"));
        }

        if (body.getChildren().isEmpty()) {
            body.getChildren().add(UiFactory.alertRow("✅", "All clear!",
                    "No pending notifications.", "notif-green"));
        }

        card.getChildren().add(body);
        VBox.setVgrow(card, Priority.ALWAYS);
        page.getChildren().add(card);
        return page;
    }
}