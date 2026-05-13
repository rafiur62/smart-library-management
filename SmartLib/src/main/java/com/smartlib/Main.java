package com.smartlib;

import com.smartlib.service.AuthService;
import com.smartlib.ui.MainWindow;
import com.smartlib.ui.pages.LoginRegisterPage;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    private Stage primaryStage;
    private String cssUrl;

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        this.cssUrl = getClass().getResource("/css/dark-theme.css").toExternalForm();

        primaryStage.setTitle("SmartLib — Library Management System");
        showLogin();
        primaryStage.show();
    }

    private void showLogin() {
        LoginRegisterPage loginPage = new LoginRegisterPage(v -> showMain());
        Scene scene = new Scene((javafx.scene.Parent) loginPage.build(), 1280, 750);
        scene.getStylesheets().add(cssUrl);
        primaryStage.setScene(scene);
    }

    private void showMain() {
        MainWindow mainWindow = new MainWindow(this::handleLogout);
        Scene scene = new Scene(mainWindow.getRoot(), 1280, 750);
        scene.getStylesheets().add(cssUrl);
        primaryStage.setScene(scene);
    }

    
    private void handleLogout() {
        AuthService.getInstance().logout();
        showLogin();
    }

    public static void main(String[] args) {
        launch(args);
    }
}