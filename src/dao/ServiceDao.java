package dao;

import config.DatabaseConnection;
import model.ServiceItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng DAO (Data Access Object): Toàn bộ câu lệnh SQL quản lý Danh mục dịch vụ (bảng services).
 */
public class ServiceDao {

    public List<ServiceItem> getAllServices() throws SQLException {
        String sql = "SELECT id, name, price, unit FROM services ORDER BY id ASC";
        List<ServiceItem> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ServiceItem item = new ServiceItem();
                item.setId(rs.getInt("id"));
                item.setName(rs.getString("name"));
                item.setPrice(rs.getBigDecimal("price"));
                item.setUnit(rs.getString("unit"));
                list.add(item);
            }
        }
        return list;
    }

    public ServiceItem createService(ServiceItem item) throws SQLException {
        validateService(item);
        String sql = "INSERT INTO services (name, price, unit) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, item.getName().trim());
            ps.setBigDecimal(2, item.getPrice());
            ps.setString(3, item.getUnit().trim());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
        }
        return item;
    }

    public void updateService(ServiceItem item) throws SQLException {
        if (item.getId() <= 0) {
            throw new IllegalArgumentException("Thiếu ID dịch vụ cần cập nhật!");
        }
        validateService(item);
        String sql = "UPDATE services SET name = ?, price = ?, unit = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getName().trim());
            ps.setBigDecimal(2, item.getPrice());
            ps.setString(3, item.getUnit().trim());
            ps.setInt(4, item.getId());
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("Không tìm thấy dịch vụ ID = " + item.getId());
            }
        }
    }

    public void deleteService(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("ID dịch vụ không hợp lệ!");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            // Không xóa nếu dịch vụ đã nằm trong hóa đơn đặt phòng
            try (PreparedStatement checkPs = conn.prepareStatement("SELECT COUNT(*) FROM booking_services WHERE service_id = ?")) {
                checkPs.setInt(1, id);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new IllegalArgumentException(
                                "Không thể xóa dịch vụ này vì đã từng được khách sử dụng trong hóa đơn!");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM services WHERE id = ?")) {
                ps.setInt(1, id);
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Không tìm thấy dịch vụ ID = " + id);
                }
            }
        }
    }

    private void validateService(ServiceItem item) {
        if (item.getName() == null || item.getName().isBlank()) {
            throw new IllegalArgumentException("Tên dịch vụ không được để trống!");
        }
        if (item.getPrice() == null || item.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá dịch vụ không được nhỏ hơn 0!");
        }
        if (item.getUnit() == null || item.getUnit().isBlank()) {
            throw new IllegalArgumentException("Đơn vị tính không được để trống (ví dụ: Chai, Lon, Suất)!");
        }
    }
}
