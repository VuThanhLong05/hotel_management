-- =============================================================================
-- CƠ SỞ DỮ LIỆU QUẢN LÝ KHÁCH SẠN (hotel_management)
-- Bao gồm: Tạo database, tạo chính xác 8 bảng và chèn dữ liệu mẫu để test ngay.
-- =============================================================================

-- 1. Tạo Database nếu chưa tồn tại (hỗ trợ đầy đủ tiếng Việt utf8mb4)
CREATE DATABASE IF NOT EXISTS hotel_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE hotel_management;

-- -----------------------------------------------------------------------------
-- Xóa bảng cũ nếu cần tạo lại từ đầu (theo đúng thứ tự khóa ngoại)
-- -----------------------------------------------------------------------------
-- DROP TABLE IF EXISTS payments;
-- DROP TABLE IF EXISTS booking_services;
-- DROP TABLE IF EXISTS services;
-- DROP TABLE IF EXISTS booking_rooms;
-- DROP TABLE IF EXISTS bookings;
-- DROP TABLE IF EXISTS rooms;
-- DROP TABLE IF EXISTS room_types;
-- DROP TABLE IF EXISTS users;

-- =============================================================================
-- BẢNG 1: users (Lưu thông tin khách hàng và nhân viên)
-- =============================================================================
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE,
    phone VARCHAR(20) NOT NULL,
    password_hash VARCHAR(255),
    cccd VARCHAR(20),
    role VARCHAR(20) NOT NULL DEFAULT 'customer', -- 'admin', 'staff', 'customer'
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- =============================================================================
-- BẢNG 2: room_types (Lưu các loại phòng và đơn giá mặc định)
-- =============================================================================
CREATE TABLE IF NOT EXISTS room_types (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    base_price DECIMAL(12, 2) NOT NULL,
    capacity INT NOT NULL DEFAULT 2,
    description TEXT,
    image_url VARCHAR(255)
);

-- =============================================================================
-- BẢNG 3: rooms (Lưu danh sách phòng thực tế trong khách sạn)
-- =============================================================================
CREATE TABLE IF NOT EXISTS rooms (
    id INT AUTO_INCREMENT PRIMARY KEY,
    room_type_id INT NOT NULL,
    room_number VARCHAR(20) NOT NULL UNIQUE,
    floor INT NOT NULL,
    status ENUM('available', 'occupied', 'cleaning', 'maintenance') NOT NULL DEFAULT 'available',
    FOREIGN KEY (room_type_id) REFERENCES room_types(id)
);

-- =============================================================================
-- BẢNG 4: bookings (Lưu thông tin đơn đặt phòng)
-- =============================================================================
CREATE TABLE IF NOT EXISTS bookings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    booking_code VARCHAR(30) NOT NULL UNIQUE,
    user_id INT NOT NULL,
    check_in_date DATE NOT NULL,
    check_out_date DATE NOT NULL,
    actual_check_in DATETIME NULL,
    actual_check_out DATETIME NULL,
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0,
    status ENUM('pending', 'confirmed', 'checked_in', 'checked_out', 'cancelled') NOT NULL DEFAULT 'confirmed',
    note TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

-- =============================================================================
-- BẢNG 5: booking_rooms (Chi tiết các phòng thuộc một đơn đặt phòng)
-- =============================================================================
CREATE TABLE IF NOT EXISTS booking_rooms (
    id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id INT NOT NULL,
    room_id INT NOT NULL,
    price_per_night DECIMAL(12, 2) NOT NULL,
    FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    FOREIGN KEY (room_id) REFERENCES rooms(id)
);

-- =============================================================================
-- BẢNG 6: services (Danh mục dịch vụ khách sạn cung cấp)
-- =============================================================================
CREATE TABLE IF NOT EXISTS services (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    unit VARCHAR(30) NOT NULL
);

-- =============================================================================
-- BẢNG 7: booking_services (Chi tiết dịch vụ khách đã gọi theo đơn đặt phòng)
-- =============================================================================
CREATE TABLE IF NOT EXISTS booking_services (
    id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id INT NOT NULL,
    service_id INT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    unit_price DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    FOREIGN KEY (service_id) REFERENCES services(id)
);

-- =============================================================================
-- BẢNG 8: payments (Lưu lịch sử thanh toán của đơn đặt phòng)
-- =============================================================================
CREATE TABLE IF NOT EXISTS payments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    booking_id INT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL DEFAULT 'cash',     -- 'cash', 'bank_transfer', 'card', 'momo'
    payment_type VARCHAR(30) NOT NULL DEFAULT 'full',       -- 'deposit', 'full', 'refund'
    status VARCHAR(30) NOT NULL DEFAULT 'completed',        -- 'pending', 'completed', 'failed'
    paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

-- =============================================================================
-- DỮ LIỆU MẪU (INSERT) ĐỂ TEST NGAY
-- =============================================================================

-- 1. Dữ liệu mẫu bảng room_types (4 loại phòng)
INSERT INTO room_types (name, base_price, capacity, description, image_url) VALUES
('Standard Đơn', 450000, 2, 'Phòng tiêu chuẩn 1 giường đôi, đầy đủ điều hòa, TV, Wi-Fi tốc độ cao.', 'https://placehold.co/600x400?text=Standard'),
('Deluxe Đôi', 750000, 2, 'Phòng cao cấp view phố, có ban công thoáng mát và bồn tắm.', 'https://placehold.co/600x400?text=Deluxe'),
('Family Suite', 1200000, 4, 'Phòng gia đình rộng rãi gồm 2 giường lớn và khu vực tiếp khách.', 'https://placehold.co/600x400?text=Family+Suite'),
('VIP Executive', 1850000, 2, 'Phòng hạng sang tầng cao, bao gồm ăn sáng và view toàn cảnh.', 'https://placehold.co/600x400?text=VIP+Executive');

-- 2. Dữ liệu mẫu bảng rooms (10 phòng trên 3 tầng)
INSERT INTO rooms (room_type_id, room_number, floor, status) VALUES
(1, '101', 1, 'available'),
(1, '102', 1, 'available'),
(1, '103', 1, 'cleaning'),
(2, '201', 2, 'available'),
(2, '202', 2, 'available'),
(2, '203', 2, 'maintenance'),
(3, '301', 3, 'available'),
(3, '302', 3, 'available'),
(4, '303', 3, 'available'),
(4, '304', 3, 'available');

-- 3. Dữ liệu mẫu bảng services (6 dịch vụ phổ biến)
INSERT INTO services (name, price, unit) VALUES
('Nước suối Lavie', 15000, 'Chai'),
('Coca-Cola / Pepsi', 25000, 'Lon'),
('Mì tôm trứng xúc xích', 45000, 'Phần'),
('Buffet sáng tại nhà hàng', 150000, 'Suất'),
('Giặt ủi quần áo', 60000, 'Kg'),
('Thuê xe máy theo ngày', 180000, 'Ngày');

-- 4. Dữ liệu mẫu bảng users (1 admin, 1 nhân viên lễ tân + 4 khách hàng mẫu)
INSERT INTO users (full_name, email, phone, password_hash, cccd, role) VALUES
('Quản Lý Lễ Tân', 'admin@hotel.vn', '0901000001', '123456', '001090000001', 'admin'),
('Nhân Viên Lễ Tân', 'staff@hotel.vn', '0902000002', '123456', '001094000002', 'staff'),
('Nguyễn Văn An', 'an.nguyen@gmail.com', '0912345678', '123456', '001095123456', 'customer'),
('Trần Thị Bình', 'binh.tran@gmail.com', '0987654321', '123456', '079196654321', 'customer'),
('Lê Hoàng Cường', 'cuong.le@gmail.com', '0933445566', '123456', '048092334455', 'customer'),
('Phạm Minh Dung', 'dung.pham@gmail.com', '0977889900', '123456', '036198778899', 'customer');
