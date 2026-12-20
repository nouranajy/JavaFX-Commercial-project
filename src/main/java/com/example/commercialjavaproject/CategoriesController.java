package com.example.commercialjavaproject;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class CategoriesController {

    // ================= LEFT: CATEGORIES =================
    @FXML private TextField catSearchField;
    @FXML private ListView<CategoryModel> categoriesList;
    @FXML private Label catCountLabel;

    @FXML private Label catFormTitle;
    @FXML private TextField catNameField;
    @FXML private TextField catDescField;
    @FXML private Button saveCategoryBtn;
    @FXML private Button cancelCategoryEditBtn;

    // ================= RIGHT: SUBCATEGORIES =================
    @FXML private Label selectedCategoryLabel;
    @FXML private Label subCountLabel;
    @FXML private TableView<SubcategoryModel> subcategoriesTable;
    @FXML private TableColumn<SubcategoryModel, Long> colSubId;
    @FXML private TableColumn<SubcategoryModel, String> colSubName;
    @FXML private TableColumn<SubcategoryModel, String> colSubDesc;
    @FXML private TableColumn<SubcategoryModel, Void> colSubActions;

    @FXML private Label subFormTitle;
    @FXML private TextField subNameField;
    @FXML private TextField subDescField;
    @FXML private Button saveSubcategoryBtn;
    @FXML private Button cancelSubcategoryEditBtn;

    // ================= STATE =================
    private final ObservableList<CategoryModel> categoriesMaster = FXCollections.observableArrayList();
    private FilteredList<CategoryModel> categoriesFiltered;

    private final ObservableList<SubcategoryModel> subcategories = FXCollections.observableArrayList();

    private CategoryModel selectedCategory;
    private CategoryModel editingCategory;
    private SubcategoryModel editingSubcategory;

    // ================= INIT =================
    @FXML
    public void initialize() {
        if (!isAdmin()) return;

        colSubId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colSubName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colSubDesc.setCellValueFactory(new PropertyValueFactory<>("description"));

        categoriesFiltered = new FilteredList<>(categoriesMaster, p -> true);
        categoriesList.setItems(categoriesFiltered);
        categoriesList.setCellFactory(lv -> new CategoryListCell());

        catSearchField.textProperty().addListener((obs, old, val) -> {
            String q = val == null ? "" : val.toLowerCase().trim();
            categoriesFiltered.setPredicate(c ->
                    q.isEmpty()
                            || c.getName().toLowerCase().contains(q)
                            || (c.getDescription() != null && c.getDescription().toLowerCase().contains(q))
            );
        });

        categoriesList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            selectedCategory = sel;
            resetSubcategoryForm();
            if (sel != null) {
                selectedCategoryLabel.setText(sel.getName());
                subCountLabel.setText("");
                loadSubcategories(sel.getId());
                setSubcategoryFormEnabled(true);
            } else {
                selectedCategoryLabel.setText("Select a category");
                subcategories.clear();
                setSubcategoryFormEnabled(false);
            }
        });

        subcategoriesTable.setItems(subcategories);
        setupSubcategoryActions();

        setSubcategoryFormEnabled(false);
        resetCategoryForm();
        loadCategories();
    }

    private boolean isAdmin() { return "ADMIN".equals(Session.userRole); }

    // ================= CATEGORIES LOAD =================
    private void loadCategories() {
        categoriesMaster.clear();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT c.category_id, c.name, c.description, " +
                             "(SELECT COUNT(*) FROM subcategories s WHERE s.category_id = c.category_id) AS sub_count " +
                             "FROM categories c ORDER BY c.name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                categoriesMaster.add(new CategoryModel(
                        rs.getLong("category_id"),
                        rs.getString("name"),
                        rs.getString("description"),
                        rs.getInt("sub_count")));
            }
            catCountLabel.setText(categoriesMaster.size() + " categories");
            // Re-select previous if still exists
            if (selectedCategory != null) {
                for (CategoryModel c : categoriesMaster) {
                    if (c.getId().equals(selectedCategory.getId())) {
                        categoriesList.getSelectionModel().select(c);
                        break;
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ================= CATEGORIES FORM =================
    @FXML
    public void saveCategory() {
        if (!isAdmin()) return;
        String name = catNameField.getText().trim();
        String desc = catDescField.getText().trim();
        if (name.isEmpty()) { alert(Alert.AlertType.WARNING, "Category name is required."); return; }

        try (Connection conn = DatabaseManager.getConnection()) {
            if (editingCategory == null) {
                PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO categories (name, description) VALUES (?, ?)");
                ps.setString(1, name);
                ps.setString(2, desc);
                ps.executeUpdate();
            } else {
                PreparedStatement ps = conn.prepareStatement(
                        "UPDATE categories SET name=?, description=? WHERE category_id=?");
                ps.setString(1, name);
                ps.setString(2, desc);
                ps.setLong(3, editingCategory.getId());
                ps.executeUpdate();
            }
            resetCategoryForm();
            loadCategories();
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            alert(Alert.AlertType.ERROR, "A category with that name already exists.");
        } catch (Exception e) {
            e.printStackTrace();
            alert(Alert.AlertType.ERROR, "Failed to save category: " + e.getMessage());
        }
    }

    @FXML
    public void cancelCategoryEdit() {
        resetCategoryForm();
    }

    private void startEditCategory(CategoryModel c) {
        editingCategory = c;
        catFormTitle.setText("Edit Category");
        catNameField.setText(c.getName());
        catDescField.setText(c.getDescription() == null ? "" : c.getDescription());
        saveCategoryBtn.setText("Update Category");
        cancelCategoryEditBtn.setVisible(true);
        cancelCategoryEditBtn.setManaged(true);
        catNameField.requestFocus();
    }

    private void resetCategoryForm() {
        editingCategory = null;
        catFormTitle.setText("New Category");
        catNameField.clear();
        catDescField.clear();
        saveCategoryBtn.setText("+ Add Category");
        cancelCategoryEditBtn.setVisible(false);
        cancelCategoryEditBtn.setManaged(false);
    }

    private void deleteCategory(CategoryModel c) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete category \"" + c.getName() + "\" and ALL its subcategories?\n" +
                        "Products linked to these subcategories will have their subcategory cleared.",
                ButtonType.YES, ButtonType.NO);
        confirm.setTitle("Confirm delete");
        confirm.setHeaderText(null);
        confirm.showAndWait().ifPresent(r -> {
            if (r == ButtonType.YES) {
                try (Connection conn = DatabaseManager.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "DELETE FROM categories WHERE category_id=?")) {
                    ps.setLong(1, c.getId());
                    ps.executeUpdate();
                    if (selectedCategory != null && selectedCategory.getId().equals(c.getId())) {
                        selectedCategory = null;
                    }
                    loadCategories();
                } catch (Exception e) {
                    e.printStackTrace();
                    alert(Alert.AlertType.ERROR, "Failed to delete: " + e.getMessage());
                }
            }
        });
    }

    // ================= SUBCATEGORIES LOAD =================
    private void loadSubcategories(long categoryId) {
        subcategories.clear();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT subcategory_id, name, description FROM subcategories " +
                             "WHERE category_id=? ORDER BY name")) {
            ps.setLong(1, categoryId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                subcategories.add(new SubcategoryModel(
                        rs.getLong("subcategory_id"),
                        rs.getString("name"),
                        rs.getString("description")));
            }
            subCountLabel.setText(subcategories.size() + " subcategories");
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ================= SUBCATEGORY FORM =================
    @FXML
    public void saveSubcategory() {
        if (!isAdmin() || selectedCategory == null) return;
        String name = subNameField.getText().trim();
        String desc = subDescField.getText().trim();
        if (name.isEmpty()) { alert(Alert.AlertType.WARNING, "Subcategory name is required."); return; }

        try (Connection conn = DatabaseManager.getConnection()) {
            if (editingSubcategory == null) {
                PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO subcategories (category_id, name, description) VALUES (?, ?, ?)");
                ps.setLong(1, selectedCategory.getId());
                ps.setString(2, name);
                ps.setString(3, desc);
                ps.executeUpdate();
            } else {
                PreparedStatement ps = conn.prepareStatement(
                        "UPDATE subcategories SET name=?, description=? WHERE subcategory_id=?");
                ps.setString(1, name);
                ps.setString(2, desc);
                ps.setLong(3, editingSubcategory.getId());
                ps.executeUpdate();
            }
            resetSubcategoryForm();
            loadSubcategories(selectedCategory.getId());
            loadCategories(); // refresh count badge
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            alert(Alert.AlertType.ERROR, "This subcategory already exists in the selected category.");
        } catch (Exception e) {
            e.printStackTrace();
            alert(Alert.AlertType.ERROR, "Failed to save subcategory: " + e.getMessage());
        }
    }

    @FXML
    public void cancelSubcategoryEdit() {
        resetSubcategoryForm();
    }

    private void startEditSubcategory(SubcategoryModel s) {
        editingSubcategory = s;
        subFormTitle.setText("Edit Subcategory");
        subNameField.setText(s.getName());
        subDescField.setText(s.getDescription() == null ? "" : s.getDescription());
        saveSubcategoryBtn.setText("Update");
        cancelSubcategoryEditBtn.setVisible(true);
        cancelSubcategoryEditBtn.setManaged(true);
        subNameField.requestFocus();
    }

    private void resetSubcategoryForm() {
        editingSubcategory = null;
        subFormTitle.setText("New Subcategory");
        subNameField.clear();
        subDescField.clear();
        saveSubcategoryBtn.setText("+ Add");
        cancelSubcategoryEditBtn.setVisible(false);
        cancelSubcategoryEditBtn.setManaged(false);
    }

    private void setSubcategoryFormEnabled(boolean enabled) {
        subNameField.setDisable(!enabled);
        subDescField.setDisable(!enabled);
        saveSubcategoryBtn.setDisable(!enabled);
    }

    private void setupSubcategoryActions() {
        colSubActions.setCellFactory(param -> new TableCell<>() {
            private final Button editBtn = new Button("Edit");
            private final Button delBtn = new Button("Delete");
            private final HBox box = new HBox(8, editBtn, delBtn);
            {
                editBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #4F46E5; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 12px;");
                delBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #EF4444; -fx-font-weight: bold; -fx-cursor: hand; -fx-font-size: 12px;");
                box.setAlignment(Pos.CENTER);
                editBtn.setOnAction(e -> {
                    SubcategoryModel s = getTableView().getItems().get(getIndex());
                    startEditSubcategory(s);
                });
                delBtn.setOnAction(e -> {
                    SubcategoryModel s = getTableView().getItems().get(getIndex());
                    deleteSubcategory(s);
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void deleteSubcategory(SubcategoryModel s) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete subcategory \"" + s.getName() + "\"?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText(null);
        confirm.showAndWait().ifPresent(r -> {
            if (r == ButtonType.YES) {
                try (Connection conn = DatabaseManager.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "DELETE FROM subcategories WHERE subcategory_id=?")) {
                    ps.setLong(1, s.getId());
                    ps.executeUpdate();
                    if (selectedCategory != null) {
                        loadSubcategories(selectedCategory.getId());
                        loadCategories();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    alert(Alert.AlertType.ERROR, "Failed to delete: " + e.getMessage());
                }
            }
        });
    }

    private void alert(Alert.AlertType type, String msg) {
        Alert a = new Alert(type, msg);
        a.setHeaderText(null);
        a.showAndWait();
    }

    // ================= CUSTOM LIST CELL =================
    private static class CategoryListCell extends ListCell<CategoryModel> {
        @Override
        protected void updateItem(CategoryModel c, boolean empty) {
            super.updateItem(c, empty);
            if (empty || c == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label avatar = new Label(c.getName().substring(0, 1).toUpperCase());
            avatar.setStyle("-fx-background-color: #E0E7FF; -fx-text-fill: #4F46E5; " +
                    "-fx-font-weight: bold; -fx-min-width: 30; -fx-min-height: 30; " +
                    "-fx-alignment: CENTER; -fx-background-radius: 15;");

            Label name = new Label(c.getName());
            name.setStyle("-fx-text-fill: #0F172A; -fx-font-weight: bold; -fx-font-size: 13px;");

            Label count = new Label(c.getSubCount() + " sub");
            count.setStyle("-fx-background-color: #DBEAFE; -fx-text-fill: #1D4ED8; " +
                    "-fx-font-size: 10px; -fx-font-weight: bold; " +
                    "-fx-padding: 2 8 2 8; -fx-background-radius: 10;");

            Button edit = new Button("✎");
            edit.setStyle("-fx-background-color: transparent; -fx-text-fill: #64748B; -fx-cursor: hand; -fx-font-size: 14px;");
            edit.setOnAction(e -> {
                CategoriesController controller = findController(this);
                if (controller != null) controller.startEditCategory(c);
            });

            Button del = new Button("🗑");
            del.setStyle("-fx-background-color: transparent; -fx-text-fill: #EF4444; -fx-cursor: hand; -fx-font-size: 14px;");
            del.setOnAction(e -> {
                CategoriesController controller = findController(this);
                if (controller != null) controller.deleteCategory(c);
            });

            HBox box = new HBox(10, avatar, name, count, new javafx.scene.layout.Region(), edit, del);
            box.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(box.getChildren().get(3), javafx.scene.layout.Priority.ALWAYS);
            box.setStyle("-fx-padding: 6 4 6 4;");
            setGraphic(box);
        }

        private CategoriesController findController(ListCell<?> cell) {
            // Walk up the scene graph to find controller? Simpler: use static map via lookup.
            // Since JavaFX doesn't expose controller directly, use a static reference stored by initialize.
            return CategoriesController.ACTIVE_INSTANCE;
        }
    }

    // Simple static holder so the cell can reach the controller
    private static CategoriesController ACTIVE_INSTANCE;
    {
        ACTIVE_INSTANCE = this;
    }

    // ================= MODELS =================
    public static class CategoryModel {
        private final Long id; private final String name; private final String description;
        private final int subCount;
        public CategoryModel(Long id, String name, String description, int subCount) {
            this.id = id; this.name = name; this.description = description; this.subCount = subCount;
        }
        public Long getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public int getSubCount() { return subCount; }
        @Override public String toString() { return name; }
    }

    public static class SubcategoryModel {
        private final Long id; private final String name; private final String description;
        public SubcategoryModel(Long id, String name, String description) {
            this.id = id; this.name = name; this.description = description;
        }
        public Long getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
    }
}