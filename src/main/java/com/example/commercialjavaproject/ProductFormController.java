package com.example.commercialjavaproject;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ProductFormController {

    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private TextArea descField;
    @FXML private TextField priceField;
    @FXML private TextField stockField;
    @FXML private TextField imageUrlField;
    @FXML private ImageView imagePreview;
    @FXML private ComboBox<CategoryItem> categoryCombo;
    @FXML private ComboBox<SubcategoryItem> subcategoryCombo;
    @FXML private VBox managerBox;
    @FXML private ComboBox<ManagerItem> managerCombo;

    private ProductsController parent;
    private ProductsController.ProductModel product;

    private boolean isAdmin() { return "ADMIN".equals(Session.userRole); }

    @FXML
    public void initialize() {
        loadCategories();
        categoryCombo.valueProperty().addListener((o, old, sel) -> {
            if (sel != null) loadSubcategories(sel.id);
        });
        imageUrlField.textProperty().addListener((o, old, val) -> updatePreview(val));

        // Only Admin sees the "Assign to Manager" dropdown
        boolean admin = isAdmin();
        managerBox.setVisible(admin);
        managerBox.setManaged(admin);
        if (admin) loadManagers();
    }

    private void updatePreview(String url) {
        if (url == null || url.trim().isEmpty()) {
            imagePreview.setImage(null);
            return;
        }
        try {
            Image img = new Image(url.trim(), 52, 52, true, true, true);
            imagePreview.setImage(img.isError() ? null : img);
        } catch (Exception e) {
            imagePreview.setImage(null);
        }
    }

    public void setParent(ProductsController p) { this.parent = p; }

    public void setProduct(ProductsController.ProductModel p) {
        this.product = p;
        if (p != null) {
            formTitle.setText("Edit Product");
            nameField.setText(p.getName());
            priceField.setText(String.valueOf(p.getPrice()));
            stockField.setText(String.valueOf(p.getStock()));
            imageUrlField.setText(p.getImageUrl() == null ? "" : p.getImageUrl());
            updatePreview(p.getImageUrl());
            preselect(p.getId(), p.getManagerId());
        } else {
            formTitle.setText("New Product");
        }
    }

    private void preselect(Long productId, Long currentManagerId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT s.subcategory_id, s.category_id, p.description FROM products p " +
                             "LEFT JOIN subcategories s ON p.subcategory_id = s.subcategory_id WHERE p.product_id=?")) {
            ps.setLong(1, productId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                descField.setText(rs.getString("description") == null ? "" : rs.getString("description"));
                long catId = rs.getLong("category_id");
                long subId = rs.getLong("subcategory_id");
                for (CategoryItem c : categoryCombo.getItems()) {
                    if (c.id == catId) { categoryCombo.setValue(c); break; }
                }
                for (SubcategoryItem s : subcategoryCombo.getItems()) {
                    if (s.id == subId) { subcategoryCombo.setValue(s); break; }
                }
            }
        } catch (Exception ignored) {}

        // Preselect current manager for Admin
        if (isAdmin() && currentManagerId != null) {
            for (ManagerItem m : managerCombo.getItems()) {
                if (m.id == currentManagerId.longValue()) {
                    managerCombo.setValue(m);
                    break;
                }
            }
        }
    }

    private void loadCategories() {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT category_id, name FROM categories ORDER BY name");
             ResultSet rs = ps.executeQuery()) {
            var list = FXCollections.<CategoryItem>observableArrayList();
            while (rs.next()) list.add(new CategoryItem(rs.getLong(1), rs.getString(2)));
            categoryCombo.setItems(list);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void loadSubcategories(long categoryId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT subcategory_id, name FROM subcategories WHERE category_id=? ORDER BY name")) {
            ps.setLong(1, categoryId);
            ResultSet rs = ps.executeQuery();
            var list = FXCollections.<SubcategoryItem>observableArrayList();
            while (rs.next()) list.add(new SubcategoryItem(rs.getLong(1), rs.getString(2)));
            subcategoryCombo.setItems(list);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void loadManagers() {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT u.user_id, CONCAT(u.first_name,' ',u.last_name) AS full_name, u.email " +
                             "FROM users u JOIN roles r ON u.role_id = r.role_id " +
                             "WHERE r.role_name = 'MANAGER' AND u.is_active = TRUE " +
                             "ORDER BY u.first_name, u.last_name");
             ResultSet rs = ps.executeQuery()) {
            var list = FXCollections.<ManagerItem>observableArrayList();
            while (rs.next()) {
                list.add(new ManagerItem(
                        rs.getLong("user_id"),
                        rs.getString("full_name"),
                        rs.getString("email")));
            }
            managerCombo.setItems(list);
        } catch (Exception e) { e.printStackTrace(); }
    }

    @FXML
    public void save() {
        String name = nameField.getText().trim();
        String desc = descField.getText() == null ? "" : descField.getText().trim();
        String priceTxt = priceField.getText().trim();
        String stockTxt = stockField.getText().trim();
        String imageUrl = imageUrlField.getText() == null ? "" : imageUrlField.getText().trim();
        SubcategoryItem sub = subcategoryCombo.getValue();

        if (name.isEmpty() || priceTxt.isEmpty() || sub == null) {
            new Alert(Alert.AlertType.ERROR, "Name, price and subcategory are required.").showAndWait();
            return;
        }

        // Determine owner (manager_id)
        Long ownerId;
        if (isAdmin()) {
            ManagerItem selected = managerCombo.getValue();
            if (selected == null) {
                new Alert(Alert.AlertType.ERROR, "Please assign the product to a Manager (owner).").showAndWait();
                return;
            }
            ownerId = selected.id;
        } else {
            // MANAGER creates/edits only their own products
            ownerId = Session.userId;
        }

        double price; int stock;
        try {
            price = Double.parseDouble(priceTxt);
            stock = stockTxt.isEmpty() ? 0 : Integer.parseInt(stockTxt);
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Price and stock must be numbers.").showAndWait();
            return;
        }

        try (Connection conn = DatabaseManager.getConnection()) {
            if (product == null) {
                String sql = "INSERT INTO products (manager_id, subcategory_id, name, description, price, stock_quantity, image_url) VALUES (?, ?, ?, ?, ?, ?, ?)";
                PreparedStatement ps = conn.prepareStatement(sql);
                ps.setLong(1, ownerId);
                ps.setLong(2, sub.id);
                ps.setString(3, name);
                ps.setString(4, desc);
                ps.setDouble(5, price);
                ps.setInt(6, stock);
                ps.setString(7, imageUrl.isEmpty() ? null : imageUrl);
                ps.executeUpdate();
            } else {
                String sql = "UPDATE products SET manager_id=?, subcategory_id=?, name=?, description=?, price=?, stock_quantity=?, image_url=? WHERE product_id=?";
                PreparedStatement ps = conn.prepareStatement(sql);
                ps.setLong(1, ownerId);
                ps.setLong(2, sub.id);
                ps.setString(3, name);
                ps.setString(4, desc);
                ps.setDouble(5, price);
                ps.setInt(6, stock);
                ps.setString(7, imageUrl.isEmpty() ? null : imageUrl);
                ps.setLong(8, product.getId());
                ps.executeUpdate();
            }
            if (parent != null) parent.refresh();
            ((Stage) nameField.getScene().getWindow()).close();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to save: " + e.getMessage()).showAndWait();
        }
    }

    @FXML
    public void cancel() {
        ((Stage) nameField.getScene().getWindow()).close();
    }

    public static class CategoryItem {
        public final long id; public final String name;
        public CategoryItem(long id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    public static class SubcategoryItem {
        public final long id; public final String name;
        public SubcategoryItem(long id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }

    public static class ManagerItem {
        public final long id; public final String fullName; public final String email;
        public ManagerItem(long id, String fullName, String email) {
            this.id = id; this.fullName = fullName; this.email = email;
        }
        @Override public String toString() { return fullName + " (" + email + ")"; }
    }
}