package com.example.commercialjavaproject;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UsersController {

    @FXML private TableView<UserModel> usersTable;
    @FXML private TableColumn<UserModel, Long> colId;
    @FXML private TableColumn<UserModel, String> colFirstName;
    @FXML private TableColumn<UserModel, String> colLastName;
    @FXML private TableColumn<UserModel, String> colEmail;
    @FXML private TableColumn<UserModel, String> colRole;
    @FXML private TableColumn<UserModel, Void> colStatus;
    @FXML private TableColumn<UserModel, Void> colActions;

    @FXML private TextField searchField;
    @FXML private ComboBox<String> roleFilterCombo;

    @FXML private Label pageInfoLabel;
    @FXML private Button prevBtn;
    @FXML private Button nextBtn;

    private ObservableList<UserModel> masterData = FXCollections.observableArrayList();
    private FilteredList<UserModel> filteredData;

    private int currentPage = 1;
    private final int rowsPerPage = 10;

    // ===== SESSION PLACEHOLDER =====
    // TODO: replace with real logged-in user from your login/session
    private final String currentUserRole = "ADMIN";
    private final Long currentUserId = 1L;

    private String getCurrentUserRole() { return currentUserRole; }
    private Long getCurrentUserId() { return currentUserId; }

    // ===================== INIT =====================
    @FXML
    public void initialize() {
        colId.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.05));
        colFirstName.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.20));
        colLastName.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.15));
        colEmail.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.22));
        colRole.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.12));
        colStatus.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.12));
        colActions.prefWidthProperty().bind(usersTable.widthProperty().multiply(0.14));

        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));

        setupNameColumnWithAvatar();
        setupRoleBadgeColumn();
        setupStatusDropdownColumn();
        setupActionColumn();

        roleFilterCombo.setItems(FXCollections.observableArrayList("ALL", "ADMIN", "MANAGER", "CLIENT"));
        roleFilterCombo.setValue("ALL");

        filteredData = new FilteredList<>(masterData, p -> true);
        usersTable.setItems(filteredData);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilters());
        roleFilterCombo.valueProperty().addListener((obs, oldVal, newVal) -> applyFilters());

        loadUsers();
    }

    // ===================== ROLE BADGE COLUMN =====================
    private void setupRoleBadgeColumn() {
        colRole.setCellValueFactory(new PropertyValueFactory<>("roleName"));
        colRole.setCellFactory(param -> new TableCell<>() {
            @Override
            protected void updateItem(String role, boolean empty) {
                super.updateItem(role, empty);
                if (empty || role == null) {
                    setGraphic(null);
                    return;
                }
                Label badge = new Label(role);
                badge.setStyle(roleBadgeStyle(role));
                setGraphic(badge);
                setAlignment(Pos.CENTER_LEFT);
            }
        });
    }

    private String roleBadgeStyle(String role) {
        switch (role) {
            case "ADMIN":
                return "-fx-background-color: #EDE9FE; -fx-text-fill: #6D28D9; " +
                        "-fx-font-weight: bold; -fx-font-size: 11px; " +
                        "-fx-padding: 4 10 4 10; -fx-background-radius: 12;";
            case "MANAGER":
                return "-fx-background-color: #DBEAFE; -fx-text-fill: #1D4ED8; " +
                        "-fx-font-weight: bold; -fx-font-size: 11px; " +
                        "-fx-padding: 4 10 4 10; -fx-background-radius: 12;";
            case "CLIENT":
                return "-fx-background-color: #D1FAE5; -fx-text-fill: #047857; " +
                        "-fx-font-weight: bold; -fx-font-size: 11px; " +
                        "-fx-padding: 4 10 4 10; -fx-background-radius: 12;";
            default:
                return "-fx-background-color: #F1F5F9; -fx-text-fill: #475569; " +
                        "-fx-padding: 4 10 4 10; -fx-background-radius: 12;";
        }
    }

    // ===================== STATUS DROPDOWN COLUMN =====================
    private void setupStatusDropdownColumn() {
        colStatus.setCellFactory(param -> new TableCell<>() {
            private final ComboBox<String> statusCombo =
                    new ComboBox<>(FXCollections.observableArrayList("Active", "Inactive"));
            {
                statusCombo.setPrefWidth(90);
                statusCombo.setOnAction(e -> {
                    if (getIndex() >= getTableView().getItems().size()) return;
                    UserModel user = getTableView().getItems().get(getIndex());
                    String newStatus = statusCombo.getValue();
                    if (newStatus == null || newStatus.equals(user.getStatus())) return;

                    if (!isAdmin()) {
                        statusCombo.setValue(user.getStatus());
                        return;
                    }
                    updateUserStatus(user, newStatus);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                    return;
                }
                UserModel user = getTableView().getItems().get(getIndex());
                statusCombo.setValue(user.getStatus());
                boolean active = "Active".equals(user.getStatus());
                statusCombo.setStyle(active
                        ? "-fx-font-size: 11px; -fx-background-color: #D1FAE5; -fx-text-fill: #047857; -fx-background-radius: 8;"
                        : "-fx-font-size: 11px; -fx-background-color: #FEE2E2; -fx-text-fill: #B91C1C; -fx-background-radius: 8;");
                statusCombo.setDisable(!isAdmin());
                setGraphic(statusCombo);
            }
        });
    }

    private void updateUserStatus(UserModel user, String newStatus) {
        boolean isActive = "Active".equals(newStatus);
        try (Connection conn = DatabaseManager.getConnection()) {
            String sql = "UPDATE users SET is_active = ? WHERE user_id = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setBoolean(1, isActive);
            pstmt.setLong(2, user.getId());
            pstmt.executeUpdate();
            user.setStatus(newStatus);
            usersTable.refresh();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Error", "Failed to update status: " + e.getMessage());
        }
    }

    // ===================== PRIVILEGE HELPERS =====================
    private int roleLevel(String role) {
        if (role == null) return 0;
        switch (role) {
            case "ADMIN":   return 3;
            case "MANAGER": return 2;
            case "CLIENT":  return 1;
            default:        return 0;
        }
    }

    private boolean isAdmin() { return "ADMIN".equals(getCurrentUserRole()); }

    /**
     * ADMIN can manage every account (including other ADMINs and themselves).
     * MANAGER / CLIENT follow strict hierarchy (me > them).
     * Self-deletion is blocked separately in deleteUser().
     */
    private boolean canManage(UserModel target) {
        if (target == null) return false;

        int me = roleLevel(getCurrentUserRole());
        int them = roleLevel(target.getRoleName());

        if (me == 3) {
            return true; // ADMIN can manage everyone
        }
        return me > them;
    }

    // ===================== NAME + AVATAR COLUMN =====================
    private void setupNameColumnWithAvatar() {
        colFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colFirstName.setCellFactory(param -> new TableCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                if (empty || name == null) {
                    setGraphic(null);
                } else {
                    UserModel user = getTableView().getItems().get(getIndex());
                    String initial = name.substring(0, 1).toUpperCase();

                    StackPane avatar = new StackPane();
                    avatar.setStyle("-fx-background-color: #E0E7FF; -fx-background-radius: 50; -fx-min-width: 32; -fx-min-height: 32;");
                    Label initialLabel = new Label(initial);
                    initialLabel.setStyle("-fx-text-fill: #4F46E5; -fx-font-weight: bold; -fx-font-size: 14px;");
                    avatar.getChildren().add(initialLabel);

                    Label nameLabel = new Label(name);
                    nameLabel.setStyle("-fx-text-fill: #0F172A; -fx-font-weight: bold; -fx-font-size: 13px;");

                    HBox container = new HBox(10, avatar, nameLabel);
                    container.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(container);
                }
            }
        });
    }

    // ===================== FILTERS =====================
    private void applyFilters() {
        String searchText = searchField.getText() == null ? "" : searchField.getText().toLowerCase().trim();
        String selectedRole = roleFilterCombo.getValue();

        filteredData.setPredicate(user -> {
            boolean matchesSearch = searchText.isEmpty() ||
                    user.getFirstName().toLowerCase().contains(searchText) ||
                    user.getLastName().toLowerCase().contains(searchText) ||
                    user.getEmail().toLowerCase().contains(searchText);

            boolean matchesRole = selectedRole == null || selectedRole.equals("ALL") ||
                    user.getRoleName().equals(selectedRole);

            return matchesSearch && matchesRole;
        });

        currentPage = 1;
        updatePagination();
    }

    // ===================== LOAD =====================
    public void loadUsers() {
        masterData.clear();
        try (Connection conn = DatabaseManager.getConnection()) {
            String sql = "SELECT u.user_id, u.first_name, u.last_name, u.email, u.is_active, r.role_name " +
                    "FROM users u JOIN roles r ON u.role_id = r.role_id " +
                    "ORDER BY FIELD(r.role_name,'ADMIN','MANAGER','CLIENT'), u.last_name";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                masterData.add(new UserModel(
                        rs.getLong("user_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("email"),
                        rs.getString("role_name"),
                        rs.getBoolean("is_active") ? "Active" : "Inactive"
                ));
            }
            applyFilters();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void refreshTable() { loadUsers(); }

    // ===================== PAGINATION =====================
    private void updatePagination() {
        int totalItems = filteredData.size();
        int maxPage = (int) Math.ceil((double) totalItems / rowsPerPage);

        if (currentPage < 1) currentPage = 1;
        if (maxPage == 0) maxPage = 1;
        if (currentPage > maxPage) currentPage = maxPage;

        int fromIndex = (currentPage - 1) * rowsPerPage;
        int toIndex = Math.min(fromIndex + rowsPerPage, totalItems);

        if (totalItems == 0) {
            pageInfoLabel.setText("No entries found");
            prevBtn.setDisable(true);
            nextBtn.setDisable(true);
            return;
        }

        pageInfoLabel.setText("Showing " + (fromIndex + 1) + " to " + toIndex + " of " + totalItems + " entries");
        prevBtn.setDisable(currentPage == 1);
        nextBtn.setDisable(currentPage == maxPage);
    }

    @FXML public void prevPage() {
        if (currentPage > 1) { currentPage--; updatePagination(); }
    }

    @FXML public void nextPage() {
        int totalItems = filteredData.size();
        int maxPage = (int) Math.ceil((double) totalItems / rowsPerPage);
        if (currentPage < maxPage) { currentPage++; updatePagination(); }
    }

    // ===================== ACTIONS COLUMN =====================
    private void setupActionColumn() {
        colActions.setCellFactory(param -> new TableCell<>() {
            private final Button editBtn = new Button("Edit");
            private final Button deleteBtn = new Button("Delete");
            private final HBox container = new HBox(8, editBtn, deleteBtn);
            {
                editBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #4F46E5; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 12px;");
                deleteBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #EF4444; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 12px;");
                container.setAlignment(Pos.CENTER);

                editBtn.setOnAction(e -> {
                    UserModel u = getTableView().getItems().get(getIndex());
                    if (canManage(u)) showEditForm(u);
                });
                deleteBtn.setOnAction(e -> {
                    UserModel u = getTableView().getItems().get(getIndex());
                    if (canManage(u)) deleteUser(u);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                UserModel u = getTableView().getItems().get(getIndex());

                boolean canEdit = canManage(u);
                boolean isSelf = u.getId() != null && u.getId().equals(getCurrentUserId());
                boolean canDelete = isAdmin() && canManage(u) && !isSelf;

                editBtn.setDisable(!canEdit);
                deleteBtn.setDisable(!canDelete);

                // Delete button only visible for ADMIN
                deleteBtn.setVisible(isAdmin());
                deleteBtn.setManaged(isAdmin());

                setGraphic(container);
            }
        });
    }

    @FXML public void showAddForm() {
        if (!isAdmin()) {
            showAlert("Not allowed", "Only an administrator can create users.");
            return;
        }
        openUserForm(null);
    }

    private void showEditForm(UserModel user) { openUserForm(user); }

    private void openUserForm(UserModel user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("views/user-form.fxml"));
            Parent root = loader.load();
            UserFormController controller = loader.getController();
            controller.setParentController(this);
            controller.setUserToEdit(user);

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle(user == null ? "Create User" : "Edit User");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void deleteUser(UserModel user) {
        // Never allow deleting your own account
        if (user.getId() != null && user.getId().equals(getCurrentUserId())) {
            showAlert("Not allowed", "You cannot delete your own account.");
            return;
        }
        if (!canManage(user)) {
            showAlert("Not allowed", "You do not have permission to delete this user.");
            return;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Are you sure you want to delete this user?", ButtonType.YES, ButtonType.NO);
        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.YES) {
                try (Connection conn = DatabaseManager.getConnection()) {
                    String sql = "DELETE FROM users WHERE user_id = ?";
                    PreparedStatement pstmt = conn.prepareStatement(sql);
                    pstmt.setLong(1, user.getId());
                    pstmt.executeUpdate();
                    loadUsers();
                } catch (Exception e) {
                    e.printStackTrace();
                    showAlert("Error", "Failed to delete user: " + e.getMessage());
                }
            }
        });
    }

    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    // ===================== MODEL =====================
    public static class UserModel {
        private final Long id;
        private final String firstName;
        private final String lastName;
        private final String email;
        private final String roleName;
        private String status;

        public UserModel(Long id, String firstName, String lastName,
                         String email, String roleName, String status) {
            this.id = id;
            this.firstName = firstName;
            this.lastName = lastName;
            this.email = email;
            this.roleName = roleName;
            this.status = status;
        }
        public Long getId() { return id; }
        public String getFirstName() { return firstName; }
        public String getLastName() { return lastName; }
        public String getEmail() { return email; }
        public String getRoleName() { return roleName; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }
}