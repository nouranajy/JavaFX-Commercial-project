package com.example.commercialjavaproject;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Locale;

public class DashboardController {

    @FXML private Button menuToggleBtn;
    @FXML private VBox sidebarContainer;
    @FXML private StackPane contentArea;
    @FXML private ImageView sidebarLogo;
    @FXML private Label sidebarBrandLabel;
    @FXML private Label sidebarFooterLabel;

    @FXML private Label headerUserNameLabel;
    @FXML private Label headerUserEmailLabel;
    @FXML private Button logoutButton;

    @FXML private Button dashboardBtn;
    @FXML private Button productsBtn;
    @FXML private Button ordersBtn;
    @FXML private Button usersBtn;
    @FXML private Button categoriesBtn;
    @FXML private Button settingsBtn;

    @FXML private Label welcomeLabel;
    @FXML private Label breadcrumbLabel;

    // Virtual Assistant
    @FXML private VBox assistantPanel;
    @FXML private VBox assistantMessages;
    @FXML private ScrollPane assistantScroll;
    @FXML private TextField assistantInput;
    @FXML private Button assistantToggleBtn;
    @FXML private Button assistantCloseBtn;
    @FXML private Button assistantSendBtn;

    private boolean isSidebarOpen = true;
    private String currentUserRole = "CLIENT";
    private String currentUserName = "User";

    private static final String ACTIVE_EXPANDED_STYLE =
            "-fx-background-color: #1A3C5A; -fx-text-fill: #FFFFFF; -fx-alignment: CENTER_LEFT; " +
                    "-fx-padding: 0 0 0 15; -fx-background-radius: 8; -fx-font-weight: bold; " +
                    "-fx-font-size: 14px; -fx-cursor: hand;";

    private static final String INACTIVE_EXPANDED_STYLE =
            "-fx-background-color: transparent; -fx-text-fill: #94A3B8; -fx-alignment: CENTER_LEFT; " +
                    "-fx-padding: 0 0 0 15; -fx-background-radius: 8; -fx-font-size: 14px; -fx-cursor: hand;";

    private Button activeNavButton;

    public void setUserData(String name, String email, String role) {
        this.currentUserName = name;
        this.currentUserRole = role;

        // Populate Session
        Session.userName = name;
        Session.userEmail = email;
        Session.userRole = role;

        // Resolve user_id via email
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT user_id FROM users WHERE email = ?")) {
            ps.setString(1, email);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) Session.userId = rs.getLong("user_id");
        } catch (Exception e) {
            e.printStackTrace();
        }

        headerUserNameLabel.setText(name);
        headerUserEmailLabel.setText(email);
        welcomeLabel.setText("Welcome back, " + name + "!");

        applyRolePermissions(role);
        showDashboard();

        if (assistantInput != null) {
            assistantInput.setOnAction(e -> sendAssistantMessage());
        }
    }

    private void applyRolePermissions(String role) {
        productsBtn.setVisible(false); productsBtn.setManaged(false);
        ordersBtn.setVisible(false); ordersBtn.setManaged(false);
        usersBtn.setVisible(false); usersBtn.setManaged(false);
        categoriesBtn.setVisible(false); categoriesBtn.setManaged(false);
        settingsBtn.setVisible(false); settingsBtn.setManaged(false);

        if ("ADMIN".equals(role)) {
            productsBtn.setVisible(true); productsBtn.setManaged(true);
            ordersBtn.setVisible(true); ordersBtn.setManaged(true);
            usersBtn.setVisible(true); usersBtn.setManaged(true);
            categoriesBtn.setVisible(true); categoriesBtn.setManaged(true);
            settingsBtn.setVisible(true); settingsBtn.setManaged(true);
        } else if ("MANAGER".equals(role)) {
            productsBtn.setVisible(true); productsBtn.setManaged(true);
            ordersBtn.setVisible(true); ordersBtn.setManaged(true);
            settingsBtn.setVisible(true); settingsBtn.setManaged(true);
        }
    }

    // ================= ACTIVE SIDEBAR HIGHLIGHT =================

    private void setActiveButton(Button active) {
        this.activeNavButton = active;
        Button[] all = { dashboardBtn, productsBtn, ordersBtn, usersBtn, categoriesBtn, settingsBtn };
        for (Button b : all) {
            if (b == null) continue;
            boolean isActive = (b == active);
            b.setStyle(isActive ? ACTIVE_EXPANDED_STYLE : INACTIVE_EXPANDED_STYLE);
        }
    }

    // ================= VIEW LOADING =================

    private void loadView(String fxmlFile, String breadcrumbText) {
        URL url = getClass().getResource("views/" + fxmlFile);
        if (url == null) {
            new Alert(Alert.AlertType.ERROR, "Page not found: views/" + fxmlFile).showAndWait();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(url);
            Node view = loader.load();

            if (!contentArea.getChildren().isEmpty()) {
                Node oldContent = contentArea.getChildren().get(0);
                FadeTransition fadeOut = new FadeTransition(Duration.millis(150), oldContent);
                fadeOut.setFromValue(1.0);
                fadeOut.setToValue(0.0);
                fadeOut.setOnFinished(e -> {
                    contentArea.getChildren().clear();
                    contentArea.getChildren().add(view);
                    fadeInView(view);
                });
                fadeOut.play();
            } else {
                contentArea.getChildren().clear();
                contentArea.getChildren().add(view);
                fadeInView(view);
            }

            breadcrumbLabel.setText(breadcrumbText);

        } catch (IOException e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to load " + fxmlFile + ": " + e.getMessage()).showAndWait();
        }
    }

    private void fadeInView(Node view) {
        view.setOpacity(0.0);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(200), view);
        fadeIn.setFromValue(0.0);
        fadeIn.setToValue(1.0);
        fadeIn.play();
    }

    @FXML
    public void showDashboard() {
        setActiveButton(dashboardBtn);
        loadView("dashboard-home-view.fxml", "Home / Dashboard Overview");
    }

    @FXML
    public void showProducts() {
        setActiveButton(productsBtn);
        loadView("products-view.fxml", "Home / Products Management");
    }

    @FXML
    public void showOrders() {
        setActiveButton(ordersBtn);
        loadView("orders-view.fxml", "Home / Orders Management");
    }

    @FXML
    public void showUsers() {
        setActiveButton(usersBtn);
        loadView("users-view.fxml", "Home / User Management");
    }

    @FXML
    public void showCategories() {
        if (!"ADMIN".equals(currentUserRole)) return;
        setActiveButton(categoriesBtn);
        loadView("categories-view.fxml", "Home / Categories Management");
    }

    @FXML
    public void showSettings() {
        setActiveButton(settingsBtn);
        loadView("settings-view.fxml", "Home / Settings");
    }

    // ================= SIDEBAR TOGGLE (collapse completely to 0px) =================

    @FXML
    public void toggleSidebar() {
        Timeline timeline = new Timeline();
        KeyValue kv;

        if (isSidebarOpen) {
            // Collapse completely
            sidebarContainer.setMinWidth(0);
            sidebarContainer.setMaxWidth(0);
            kv = new KeyValue(sidebarContainer.prefWidthProperty(), 0);

            sidebarBrandLabel.setVisible(false); sidebarBrandLabel.setManaged(false);
            sidebarFooterLabel.setVisible(false); sidebarFooterLabel.setManaged(false);
            sidebarLogo.setVisible(false); sidebarLogo.setManaged(false);
            logoutButton.setVisible(false); logoutButton.setManaged(false);
        } else {
            // Expand back to 250px
            sidebarContainer.setMinWidth(250);
            sidebarContainer.setMaxWidth(250);
            kv = new KeyValue(sidebarContainer.prefWidthProperty(), 250);

            sidebarBrandLabel.setVisible(true); sidebarBrandLabel.setManaged(true);
            sidebarFooterLabel.setVisible(true); sidebarFooterLabel.setManaged(true);
            sidebarLogo.setVisible(true); sidebarLogo.setManaged(true);
            logoutButton.setVisible(true); logoutButton.setManaged(true);
        }

        timeline.getKeyFrames().add(new KeyFrame(Duration.millis(250), kv));
        timeline.play();
        isSidebarOpen = !isSidebarOpen;

        setActiveButton(activeNavButton != null ? activeNavButton : dashboardBtn);
    }

    // ================= VIRTUAL ASSISTANT =================

    @FXML
    public void toggleAssistant() {
        boolean show = !assistantPanel.isVisible();
        assistantPanel.setVisible(show);
        assistantPanel.setManaged(show);
        assistantToggleBtn.setVisible(!show);
        assistantToggleBtn.setManaged(!show);
        if (show) Platform.runLater(() -> assistantInput.requestFocus());
    }

    @FXML
    public void sendAssistantMessage() {
        String text = assistantInput.getText() == null ? "" : assistantInput.getText().trim();
        if (text.isEmpty()) return;
        addUserMessage(text);
        assistantInput.clear();
        addBotMessage(buildAssistantReply(text));
    }

    private void addUserMessage(String text) {
        Label msg = new Label(text);
        msg.setWrapText(true); msg.setMaxWidth(260.0);
        msg.setStyle("-fx-background-color: #4F46E5; -fx-text-fill: #FFFFFF; -fx-padding: 10 12 10 12; -fx-background-radius: 12; -fx-font-size: 12px;");
        StackPane wrapper = new StackPane(msg);
        wrapper.setStyle("-fx-alignment: CENTER_RIGHT;");
        assistantMessages.getChildren().add(wrapper);
        scrollAssistantToBottom();
    }

    private void addBotMessage(String text) {
        Label msg = new Label(text);
        msg.setWrapText(true); msg.setMaxWidth(280.0);
        msg.setStyle("-fx-background-color: #E0E7FF; -fx-text-fill: #1E293B; -fx-padding: 10 12 10 12; -fx-background-radius: 12; -fx-font-size: 12px;");
        StackPane wrapper = new StackPane(msg);
        wrapper.setStyle("-fx-alignment: CENTER_LEFT;");
        assistantMessages.getChildren().add(wrapper);
        scrollAssistantToBottom();
    }

    private void scrollAssistantToBottom() {
        Platform.runLater(() -> assistantScroll.setVvalue(1.0));
    }

    private String buildAssistantReply(String raw) {
        String q = raw.toLowerCase(Locale.ROOT);
        if (q.contains("hello") || q.contains("hi") || q.contains("bonjour"))
            return "Hello " + currentUserName + "! How can I help you today?";
        if (q.contains("categor"))
            return "Categories and subcategories are managed by Admins in the 'Categories' section. Managers select a subcategory when creating their products.";
        if (q.contains("user") || q.contains("account") || q.contains("role"))
            return "Admins manage all users in 'Manage Users'. Admins can edit/delete any account (except deleting themselves). Managers can only manage products.";
        if (q.contains("product"))
            return "Admins can manage all products. Managers can only add/edit/delete their own products by selecting an Admin-defined subcategory.";
        if (q.contains("order"))
            return "Orders are in 'Orders' in the sidebar. You can review pending orders there.";
        if (q.contains("setting"))
            return "Settings lets you configure your account preferences.";
        if (q.contains("help") || q.contains("what can you do"))
            return "I can help with: users, categories, products, orders, settings, and permissions.";
        return "I'm not sure I understood that. Try asking about users, categories, products, orders, or settings.";
    }

    // ================= LOGOUT =================

    @FXML
    public void handleLogout() {
        FadeTransition fadeOut = new FadeTransition(Duration.millis(300), contentArea);
        fadeOut.setFromValue(1.0); fadeOut.setToValue(0.0);
        fadeOut.setOnFinished(e -> {
            try {
                Stage stage = (Stage) logoutButton.getScene().getWindow();
                FXMLLoader loader = new FXMLLoader(getClass().getResource("hello-view.fxml"));
                Parent root = loader.load();
                double currentWidth = stage.getWidth();
                double currentHeight = stage.getHeight();
                Scene scene = new Scene(root, currentWidth, currentHeight);
                root.setOpacity(0.0);
                stage.setScene(scene);
                stage.setTitle("NAJYGRID Enterprise - Login");
                stage.getIcons().add(new Image(getClass().getResourceAsStream("/com/example/commercialjavaproject/logo.png")));
                FadeTransition fadeIn = new FadeTransition(Duration.millis(300), root);
                fadeIn.setFromValue(0.0); fadeIn.setToValue(1.0);
                fadeIn.play();
                Session.clear();
            } catch (IOException ex) { ex.printStackTrace(); }
        });
        fadeOut.play();
    }
}