package dao;

import config.DatabaseConnection;
import model.Room;
import model.RoomType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng DAO (Data Access Object): Toàn bộ câu lệnh SQL quản lý Loại phòng (room_types) và Phòng (rooms).
 */
public class RoomDao {

    // =========================================================================
    // PHẦN 1: QUẢN LÝ LOẠI PHÒNG (CRUD room_types)
    // =========================================================================

    public List<RoomType> getAllRoomTypes() throws SQLException {
        String sql = "SELECT id, name, base_price, capacity, description, image_url FROM room_types ORDER BY id ASC";
        List<RoomType> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RoomType rt = new RoomType();
                rt.setId(rs.getInt("id"));
                rt.setName(rs.getString("name"));
                rt.setBasePrice(rs.getBigDecimal("base_price"));
                rt.setCapacity(rs.getInt("capacity"));
                rt.setDescription(rs.getString("description"));
                rt.setImageUrl(rs.getString("image_url"));
                list.add(rt);
            }
        }
        return list;
    }

    public RoomType createRoomType(RoomType rt) throws SQLException {
        validateRoomType(rt);
        String sql = "INSERT INTO room_types (name, base_price, capacity, description, image_url) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, rt.getName().trim());
            ps.setBigDecimal(2, rt.getBasePrice());
            ps.setInt(3, rt.getCapacity());
            ps.setString(4, emptyToNull(rt.getDescription()));
            ps.setString(5, emptyToNull(rt.getImageUrl()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    rt.setId(keys.getInt(1));
                }
            }
        }
        return rt;
    }

    public void updateRoomType(RoomType rt) throws SQLException {
        if (rt.getId() <= 0) {
            throw new IllegalArgumentException("Thiếu ID loại phòng cần cập nhật!");
        }
        validateRoomType(rt);
        String sql = "UPDATE room_types SET name = ?, base_price = ?, capacity = ?, description = ?, image_url = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rt.getName().trim());
            ps.setBigDecimal(2, rt.getBasePrice());
            ps.setInt(3, rt.getCapacity());
            ps.setString(4, emptyToNull(rt.getDescription()));
            ps.setString(5, emptyToNull(rt.getImageUrl()));
            ps.setInt(6, rt.getId());
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("Không tìm thấy loại phòng ID = " + rt.getId());
            }
        }
    }

    public void deleteRoomType(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("ID loại phòng không hợp lệ!");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            // Kiểm tra xem có phòng nào đang thuộc loại phòng này hay không
            try (PreparedStatement checkPs = conn.prepareStatement("SELECT COUNT(*) FROM rooms WHERE room_type_id = ?")) {
                checkPs.setInt(1, id);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new IllegalArgumentException(
                                "Không thể xóa loại phòng này vì vẫn còn phòng thuộc loại này! Hãy chuyển hoặc xóa các phòng đó trước.");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM room_types WHERE id = ?")) {
                ps.setInt(1, id);
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Không tìm thấy loại phòng ID = " + id);
                }
            }
        }
    }

    private void validateRoomType(RoomType rt) {
        if (rt.getName() == null || rt.getName().isBlank()) {
            throw new IllegalArgumentException("Tên loại phòng không được để trống!");
        }
        if (rt.getBasePrice() == null || rt.getBasePrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Giá phòng mặc định phải lớn hơn 0!");
        }
        if (rt.getCapacity() <= 0) {
            throw new IllegalArgumentException("Sức chứa tối thiểu phải là 1 người!");
        }
    }

    // =========================================================================
    // PHẦN 2: QUẢN LÝ PHÒNG (CRUD rooms & ĐỔI TRẠNG THÁI NHANH)
    // =========================================================================

    public List<Room> getAllRooms() throws SQLException {
        String sql = """
                SELECT r.id,
                       r.room_number,
                       r.floor,
                       r.status,
                       rt.id AS room_type_id,
                       rt.name AS room_type_name,
                       rt.base_price,
                       rt.capacity,
                       rt.description,
                       rt.image_url,
                       active_b.booking_id AS active_booking_id,
                       active_b.booking_code AS active_booking_code,
                       active_b.customer_name AS current_guest_name
                FROM rooms r
                JOIN room_types rt ON r.room_type_id = rt.id
                LEFT JOIN (
                    SELECT br.room_id,
                           b.id AS booking_id,
                           b.booking_code,
                           u.full_name AS customer_name
                    FROM booking_rooms br
                    JOIN bookings b ON br.booking_id = b.id
                    JOIN users u ON b.user_id = u.id
                    WHERE b.status = 'checked_in'
                ) active_b ON r.id = active_b.room_id
                ORDER BY r.floor ASC, r.room_number ASC
                """;

        List<Room> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Room r = new Room();
                r.setId(rs.getInt("id"));
                r.setRoomTypeId(rs.getInt("room_type_id"));
                r.setRoomNumber(rs.getString("room_number"));
                r.setFloor(rs.getInt("floor"));
                r.setStatus(rs.getString("status"));
                r.setRoomTypeName(rs.getString("room_type_name"));
                r.setBasePrice(rs.getBigDecimal("base_price"));
                r.setCapacity(rs.getInt("capacity"));
                r.setDescription(rs.getString("description"));
                r.setImageUrl(rs.getString("image_url"));

                Object activeId = rs.getObject("active_booking_id");
                r.setActiveBookingId(activeId == null ? null : ((Number) activeId).intValue());
                r.setActiveBookingCode(rs.getString("active_booking_code"));
                r.setCurrentGuestName(rs.getString("current_guest_name"));
                list.add(r);
            }
        }
        return list;
    }

    public Room createRoom(Room room) throws SQLException {
        validateRoom(room);
        try (Connection conn = DatabaseConnection.getConnection()) {
            ensureRoomTypeExists(conn, room.getRoomTypeId());
            ensureRoomNumberUnique(conn, room.getRoomNumber().trim(), 0);

            String sql = "INSERT INTO rooms (room_type_id, room_number, floor, status) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, room.getRoomTypeId());
                ps.setString(2, room.getRoomNumber().trim());
                ps.setInt(3, room.getFloor());
                ps.setString(4, room.getStatus());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        room.setId(keys.getInt(1));
                    }
                }
            }
        }
        return room;
    }

    public void updateRoom(Room room) throws SQLException {
        if (room.getId() <= 0) {
            throw new IllegalArgumentException("Thiếu ID phòng cần cập nhật!");
        }
        validateRoom(room);

        try (Connection conn = DatabaseConnection.getConnection()) {
            ensureRoomTypeExists(conn, room.getRoomTypeId());
            ensureRoomNumberUnique(conn, room.getRoomNumber().trim(), room.getId());
            if (!"occupied".equals(room.getStatus())) {
                ensureRoomNotCheckedIn(conn, room.getId());
            }

            String sql = "UPDATE rooms SET room_type_id = ?, room_number = ?, floor = ?, status = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, room.getRoomTypeId());
                ps.setString(2, room.getRoomNumber().trim());
                ps.setInt(3, room.getFloor());
                ps.setString(4, room.getStatus());
                ps.setInt(5, room.getId());
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Không tìm thấy phòng ID = " + room.getId());
                }
            }
        }
    }

    public void updateRoomStatus(int roomId, String newStatus) throws SQLException {
        validateStatus(newStatus);
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (!"occupied".equals(newStatus)) {
                ensureRoomNotCheckedIn(conn, roomId);
            }
            try (PreparedStatement ps = conn.prepareStatement("UPDATE rooms SET status = ? WHERE id = ?")) {
                ps.setString(1, newStatus);
                ps.setInt(2, roomId);
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Không tìm thấy phòng có ID = " + roomId);
                }
            }
        }
    }

    public void deleteRoom(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("ID phòng không hợp lệ!");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            // Không xóa nếu phòng từng xuất hiện trong bảng booking_rooms để giữ lịch sử hóa đơn
            try (PreparedStatement checkPs = conn.prepareStatement("SELECT COUNT(*) FROM booking_rooms WHERE room_id = ?")) {
                checkPs.setInt(1, id);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new IllegalArgumentException(
                                "Không thể xóa phòng này vì đã có lịch sử đặt phòng! Bạn hãy chuyển trạng thái sang 'Bảo trì'.");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rooms WHERE id = ?")) {
                ps.setInt(1, id);
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Không tìm thấy phòng ID = " + id);
                }
            }
        }
    }

    private void validateRoom(Room room) {
        if (room.getRoomNumber() == null || room.getRoomNumber().isBlank()) {
            throw new IllegalArgumentException("Số phòng không được để trống!");
        }
        if (room.getFloor() <= 0) {
            throw new IllegalArgumentException("Tầng phải lớn hơn hoặc bằng 1!");
        }
        if (room.getRoomTypeId() <= 0) {
            throw new IllegalArgumentException("Vui lòng chọn loại phòng!");
        }
        if (room.getStatus() == null || room.getStatus().isBlank()) {
            room.setStatus("available");
        }
        validateStatus(room.getStatus());
    }

    private void validateStatus(String status) {
        if (status == null || !List.of("available", "occupied", "cleaning", "maintenance").contains(status)) {
            throw new IllegalArgumentException("Trạng thái phòng không hợp lệ: " + status);
        }
    }

    private void ensureRoomTypeExists(Connection conn, int roomTypeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM room_types WHERE id = ?")) {
            ps.setInt(1, roomTypeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Loại phòng đã chọn không tồn tại!");
                }
            }
        }
    }

    private void ensureRoomNumberUnique(Connection conn, String roomNumber, int excludeId) throws SQLException {
        String sql = "SELECT id FROM rooms WHERE room_number = ? AND id <> ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roomNumber);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalArgumentException("Số phòng '" + roomNumber + "' đã tồn tại!");
                }
            }
        }
    }

    private void ensureRoomNotCheckedIn(Connection conn, int roomId) throws SQLException {
        String checkSql = """
                SELECT b.booking_code
                FROM booking_rooms br
                JOIN bookings b ON br.booking_id = b.id
                WHERE br.room_id = ? AND b.status = 'checked_in'
                LIMIT 1
                """;
        try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
            checkPs.setInt(1, roomId);
            try (ResultSet rs = checkPs.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalArgumentException(
                            "Phòng này đang có khách ở (đơn " + rs.getString("booking_code")
                                    + "). Vui lòng thực hiện Check-out / Thanh toán trước!");
                }
            }
        }
    }

    private String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
