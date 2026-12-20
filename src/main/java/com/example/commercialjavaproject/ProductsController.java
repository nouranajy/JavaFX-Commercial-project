package com.example.commercialjavaproject;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ProductsController {

    @FXML private TableView<ProductModel> productsTable;
    @FXML private TableColumn<ProductModel, Long> colId;
    @FXML private TableColumn<ProductModel, String> colImage;
    @FXML private TableColumn<ProductModel, String> colName;
    @FXML private TableColumn<ProductModel, String> colSubcategory;
    @FXML private TableColumn<ProductModel, String> colManager;
    @FXML private TableColumn<ProductModel, Double> colPrice;
    @FXML private TableColumn<ProductModel, Integer> colStock;
    @FXML private TableColumn<ProductModel, Void> colActions;
    @FXML private Button addProductBtn;

    private final ObservableList<ProductModel> data = FXCollections.observableArrayList();

    private boolean isAdmin() { return "ADMIN".equals(Session.userRole); }
    private boolean isManager() { return "MANAGER".equals(Session.userRole); }

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colSubcategory.setCellValueFactory(new PropertyValueFactory<>("subcategoryName"));
        colManager.setCellValueFactory(new PropertyValueFactory<>("managerName"));
        colPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        colStock.setCellValueFactory(new PropertyValueFactory<>("stock"));

        setupImageColumn();
        setupActions();

        productsTable.setItems(data);

        boolean canAdd = isAdmin() || isManager();
        if (addProductBtn != null) {
            addProductBtn.setVisible(canAdd);
            addProductBtn.setManaged(canAdd);
        }

        loadProducts();
    }

    // ================= IMAGE THUMBNAIL COLUMN =================
    private void setupImageColumn() {
        colImage.setCellValueFactory(new PropertyValueFactory<>("imageUrl"));
        colImage.setCellFactory(param -> new TableCell<>() {
            private final ImageView imageView = new ImageView();
            private final Label fallback = new Label("🖼");
            private final StackPane container = new StackPane();

            {
                imageView.setFitWidth(52);
                imageView.setFitHeight(52);
                imageView.setPreserveRatio(true);
                imageView.setSmooth(true);

                fallback.setStyle("-fx-font-size: 22px; -fx-text-fill: #94A3B8;");
                container.setStyle("-fx-background-color: #F1F5F9; -fx-background-radius: 8; " +
                        "-fx-min-width: 56; -fx-min-height: 56; -fx-max-width: 56; -fx-max-height: 56;");
                container.getChildren().add(fallback);
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(String url, boolean empty) {
                super.updateItem(url, empty);
                if (empty) {
                    setGraphic(null);
                    return;
                }
                if (url == null || url.trim().isEmpty()) {
                    container.getChildren().setAll(fallback);
                    setGraphic(container);
                    return;
                }
                try {
                    Image img = new Image(url.trim(), 52, 52, true, true, true);
                    if (img.isError()) {
                        container.getChildren().setAll(fallback);
                    } else {
                        imageView.setImage(img);
                        container.getChildren().setAll(imageView);
                    }
                } catch (Exception ex) {
                    container.getChildren().setAll(fallback);
                }
                setGraphic(container);
            }
        });
    }

    // ================= LOAD =================
    private void loadProducts() {
        data.clear();
        String sql;
        if (isAdmin()) {
            sql = "SELECT p.product_id, p.name, p.price, p.stock_quantity, p.image_url, p.manager_id, " +
                    "CONCAT(u.first_name,' ',u.last_name) AS manager_name, s.name AS subcategory_name " +
                    "FROM products p " +
                    "LEFT JOIN users u ON p.manager_id = u.user_id " +
                    "LEFT JOIN subcategories s ON p.subcategory_id = s.subcategory_id " +
                    "ORDER BY p.name";
        } else if (isManager()) {
            sql = "SELECT p.product_id, p.name, p.price, p.stock_quantity, p.image_url, p.manager_id, " +
                    "CONCAT(u.first_name,' ',u.last_name) AS manager_name, s.name AS subcategory_name " +
                    "FROM products p " +
                    "LEFT JOIN users u ON p.manager_id = u.user_id " +
                    "LEFT JOIN subcategories s ON p.subcategory_id = s.subcategory_id " +
                    "WHERE p.manager_id = ? ORDER BY p.name";
        } else {
            sql = "SELECT p.product_id, p.name, p.price, p.stock_quantity, p.image_url, p.manager_id, " +
                    "CONCAT(u.first_name,' ',u.last_name) AS manager_name, s.name AS subcategory_name " +
                    "FROM products p " +
                    "LEFT JOIN users u ON p.manager_id = u.user_id " +
                    "LEFT JOIN subcategories s ON p.subcategory_id = s.subcategory_id " +
                    "WHERE p.is_active = TRUE ORDER BY p.name";
        }

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (isManager()) ps.setLong(1, Session.userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                data.add(new ProductModel(
                        rs.getLong("product_id"),
                        rs.getString("name"),
                        rs.getString("subcategory_name"),
                        rs.getString("manager_name"),
                        rs.getLong("manager_id"),
                        rs.getDouble("price"),
                        rs.getInt("stock_quantity"),
                        rs.getString("image_url")));
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    private boolean canManage(ProductModel p) {
        if (isAdmin()) return true;
        if (isManager()) return p.getManagerId() != null && p.getManagerId().equals(Session.userId);
        return false;
    }

    private void setupActions() {
        colActions.setCellFactory(param -> new TableCell<>() {
            private final Button edit = new Button("Edit");
            private final Button del = new Button("Delete");
            private final HBox box = new HBox(8, edit, del);
            {
                edit.setStyle("-fx-background-color: transparent; -fx-text-fill: #4F46E5; -fx-font-weight: bold; -fx-cursor: hand;");
                del.setStyle("-fx-background-color: transparent; -fx-text-fill: #EF4444; -fx-font-weight: bold; -fx-cursor: hand;");
                box.setAlignment(Pos.CENTER);
                edit.setOnAction(e -> {
                    ProductModel p = getTableView().getItems().get(getIndex());
                    if (canManage(p)) openForm(p);
                });
                del.setOnAction(e -> {
                    ProductModel p = getTableView().getItems().get(getIndex());
                    if (canManage(p)) deleteProduct(p);
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                ProductModel p = getTableView().getItems().get(getIndex());
                boolean allowed = canManage(p);
                edit.setDisable(!allowed);
                del.setDisable(!allowed);
                box.setVisible(isAdmin() || isManager());
                box.setManaged(isAdmin() || isManager());
                setGraphic(box);
            }
        });
    }

    @FXML
    public void addProduct() {
        if (!isAdmin() && !isManager()) return;
        openForm(null);
    }

    private void openForm(ProductModel product) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("views/product-form.fxml"));
            Parent root = loader.load();
            ProductFormController c = loader.getController();
            c.setParent(this);
            c.setProduct(product);
            Stage s = new Stage();
            s.initModality(Modality.APPLICATION_MODAL);
            s.setTitle(product == null ? "New Product" : "Edit Product");
            s.setScene(new Scene(root));
            s.show();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void deleteProduct(ProductModel p) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete product '" + p.getName() + "'?", ButtonType.YES, ButtonType.NO);
        a.showAndWait().ifPresent(r -> {
            if (r == ButtonType.YES) {
                try (Connection conn = DatabaseManager.getConnection();
                     PreparedStatement ps = conn.prepareStatement("DELETE FROM products WHERE product_id=?")) {
                    ps.setLong(1, p.getId());
                    ps.executeUpdate();
                    loadProducts();
                } catch (Exception e) { e.printStackTrace(); }
            }
        });
    }

    public void refresh() { loadProducts(); }

    public static class ProductModel {
        private final Long id; private final String name; private final String subcategoryName;
        private final String managerName; private final Long managerId;
        private final Double price; private final Integer stock;
        private final String imageUrl;

        public ProductModel(Long id, String name, String subcategoryName, String managerName,
                            Long managerId, Double price, Integer stock, String imageUrl) {
            this.id = id; this.name = name; this.subcategoryName = subcategoryName;
            this.managerName = managerName; this.managerId = managerId;
            this.price = price; this.stock = stock; this.imageUrl = imageUrl;
        }
        public Long getId() { return id; }
        public String getName() { return name; }
        public String getSubcategoryName() { return subcategoryName; }
        public String getManagerName() { return managerName; }
        public Long getManagerId() { return managerId; }
        public Double getPrice() { return price; }
        public Integer getStock() { return stock; }
        public String getImageUrl() { return imageUrl; }
    }
}