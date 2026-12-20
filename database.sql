CREATE DATABASE IF NOT EXISTS CommercialAppDB
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE CommercialAppDB;

-- 1. Roles
CREATE TABLE roles (
                       role_id INT AUTO_INCREMENT PRIMARY KEY,
                       role_name VARCHAR(50) NOT NULL UNIQUE,
                       description VARCHAR(255),
                       created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Users
CREATE TABLE users (
                       user_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                       role_id INT NOT NULL,
                       first_name VARCHAR(50) NOT NULL,
                       last_name VARCHAR(50) NOT NULL,
                       email VARCHAR(100) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       is_active BOOLEAN DEFAULT TRUE,
                       last_login TIMESTAMP NULL,
                       created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                       updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                       FOREIGN KEY (role_id) REFERENCES roles(role_id) ON DELETE RESTRICT
);

-- 3. Categories (ADMIN only)
CREATE TABLE IF NOT EXISTS categories (
                                          category_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                          name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    );

-- 4. Subcategories (ADMIN only)
CREATE TABLE IF NOT EXISTS subcategories (
                                             subcategory_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                             category_id BIGINT NOT NULL,
                                             name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_subcat (category_id, name),
    FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE CASCADE
    );

-- 5. Products (with image_url)
CREATE TABLE products (
                          product_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                          manager_id BIGINT NOT NULL,
                          subcategory_id BIGINT NULL,
                          name VARCHAR(150) NOT NULL,
                          description TEXT,
                          price DECIMAL(10, 2) NOT NULL,
                          stock_quantity INT DEFAULT 0,
                          image_url VARCHAR(500) NULL,
                          is_active BOOLEAN DEFAULT TRUE,
                          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                          FOREIGN KEY (manager_id) REFERENCES users(user_id) ON DELETE CASCADE,
                          FOREIGN KEY (subcategory_id) REFERENCES subcategories(subcategory_id) ON DELETE SET NULL
);

CREATE INDEX idx_products_manager ON products(manager_id);
CREATE INDEX idx_products_subcategory ON products(subcategory_id);

-- Default roles
INSERT INTO roles (role_name, description) VALUES
                                               ('ADMIN', 'Owner of the system, full access'),
                                               ('MANAGER', 'Vendor, can manage their own products'),
                                               ('CLIENT', 'Customer, can browse and buy products');

-- Sample categories
INSERT IGNORE INTO categories (name, description) VALUES
('Electronics', 'Electronic devices and accessories'),
('Clothing', 'Apparel and fashion'),
('Home & Garden', 'Home improvement and garden supplies');

INSERT IGNORE INTO subcategories (category_id, name, description) VALUES
(1, 'Phones', 'Smartphones and accessories'),
(1, 'Laptops', 'Portable computers'),
(2, 'Men', 'Men clothing'),
(2, 'Women', 'Women clothing'),
(3, 'Tools', 'Hand and power tools');