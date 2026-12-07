package dao;

import config.DatabaseConnection;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng DAO (Data Access Object): Chứa các câu lệnh SQL liên quan đến bảng users
 * (đăng nhập nhân viên/quản lý và lấy danh sách khách hàng).
 */
public class AuthDao {

    /**
     * Kiểm tra thông tin đăng nhập bằng Email hoặc Số điện thoại + Mật khẩu.
     * Chỉ cho phép tài khoản có role là 'admin' hoặc 'staff' đăng nhập trang quản lý.
     */
    public User login(String username, String password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ Email/SĐT và mật khẩu!");
        }

        String sql = """
                SELECT id, full_name, email, phone, password_hash, cccd, role, created_at
                FROM users
                WHERE (email = ? OR phone = ?)
                  AND password_hash = ?
                LIMIT 1
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            ps.setString(2, username.trim());
            ps.setString(3, password);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String role = rs.getString("role");
                if (!"admin".equalsIgnoreCase(role) && !"staff".equalsIgnoreCase(role)) {
                    throw new IllegalArgumentException(
                            "Tài khoản khách hàng không có quyền truy cập trang quản lý khách sạn!");
                }
                return mapUser(rs);
            }
        }
    }

    /**
     * Lấy danh sách khách hàng (role = 'customer') để chọn khi đặt phòng ở Tab 2.
     */
    public List<User> getAllCustomers() throws SQLException {
        String sql = """
                SELECT id, full_name, email, phone, cccd, role, created_at
                FROM users
                WHERE role = 'customer'
                ORDER BY id DESC
                """;
        List<User> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapUser(rs));
            }
        }
        return list;
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPhone(rs.getString("phone"));
        user.setCccd(rs.getString("cccd"));
        user.setRole(rs.getString("role"));
        user.setCreatedAt(rs.getObject("created_at"));
        return user;
    }
}
