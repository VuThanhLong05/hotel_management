package dao;

import config.DatabaseConnection;
import model.Booking;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tầng DAO (Data Access Object): Toàn bộ câu lệnh SQL xử lý Đặt phòng, Check-in,
 * Gọi thêm dịch vụ, Thanh toán & Trả phòng (Check-out).
 */
public class BookingDao {

    private static final AtomicInteger BOOKING_SEQUENCE = new AtomicInteger(0);

    private List<Map<String, Object>> resultSetToList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<>();
        ResultSetMetaData meta = rs.getMetaData();
        int columnCount = meta.getColumnCount();
        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                row.put(meta.getColumnLabel(i), rs.getObject(i));
            }
            list.add(row);
        }
        return list;
    }

    /**
     * Lấy danh sách tất cả đơn đặt phòng dưới dạng List<Booking>.
     */
    public List<Booking> getAllBookings() throws SQLException {
        String sql = """
                SELECT b.id,
                       b.booking_code,
                       b.user_id,
                       u.full_name AS customer_name,
                       u.phone AS customer_phone,
                       b.check_in_date,
                       b.check_out_date,
                       b.actual_check_in,
                       b.actual_check_out,
                       b.total_amount,
                       b.status,
                       b.note,
                       b.created_at,
                       (SELECT GROUP_CONCAT(r.room_number ORDER BY r.room_number SEPARATOR ', ')
                        FROM booking_rooms br
                        JOIN rooms r ON br.room_id = r.id
                        WHERE br.booking_id = b.id) AS room_numbers,
                       (SELECT COALESCE(SUM(bs.quantity * bs.unit_price), 0)
                        FROM booking_services bs
                        WHERE bs.booking_id = b.id) AS service_total
                FROM bookings b
                JOIN users u ON b.user_id = u.id
                ORDER BY b.id DESC
                """;
        List<Booking> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Booking b = new Booking();
                b.setId(rs.getInt("id"));
                b.setBookingCode(rs.getString("booking_code"));
                b.setUserId(rs.getInt("user_id"));
                b.setCustomerName(rs.getString("customer_name"));
                b.setCustomerPhone(rs.getString("customer_phone"));
                b.setCheckInDate(rs.getObject("check_in_date"));
                b.setCheckOutDate(rs.getObject("check_out_date"));
                b.setActualCheckIn(rs.getObject("actual_check_in"));
                b.setActualCheckOut(rs.getObject("actual_check_out"));
                b.setTotalAmount(rs.getBigDecimal("total_amount"));
                b.setStatus(rs.getString("status"));
                b.setNote(rs.getString("note"));
                b.setCreatedAt(rs.getObject("created_at"));
                b.setRoomNumbers(rs.getString("room_numbers"));
                b.setServiceTotal(rs.getBigDecimal("service_total"));
                list.add(b);
            }
        }
        return list;
    }

    /**
     * Tạo đơn đặt phòng mới (hỗ trợ thêm nhanh khách hàng mới nếu customerId <= 0).
     */
    public Map<String, Object> createBooking(
            int customerId,
            String newCustomerName,
            String newCustomerPhone,
            String newCustomerCccd,
            String checkInStr,
            String checkOutStr,
            List<Integer> roomIds,
            String note,
            boolean checkInNow) throws SQLException {

        LocalDate checkInDate;
        LocalDate checkOutDate;
        try {
            checkInDate = LocalDate.parse(checkInStr);
            checkOutDate = LocalDate.parse(checkOutStr);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("Vui lòng chọn đầy đủ ngày nhận phòng và ngày trả phòng hợp lệ!");
        }

        if (!checkOutDate.isAfter(checkInDate)) {
            throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 đêm!");
        }
        if (roomIds == null || roomIds.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 phòng trống để đặt!");
        }

        Set<Integer> uniqueRoomIds = new LinkedHashSet<>(roomIds);
        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int finalUserId = customerId;

                if (finalUserId <= 0) {
                    if (newCustomerName == null || newCustomerName.isBlank()
                            || newCustomerPhone == null || newCustomerPhone.isBlank()) {
                        throw new IllegalArgumentException("Vui lòng chọn khách hàng cũ hoặc nhập đầy đủ Họ tên và SĐT khách mới!");
                    }
                    String insertUserSql = "INSERT INTO users (full_name, phone, cccd, role) VALUES (?, ?, ?, 'customer')";
                    try (PreparedStatement userPs = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
                        userPs.setString(1, newCustomerName.trim());
                        userPs.setString(2, newCustomerPhone.trim());
                        userPs.setString(3, (newCustomerCccd != null && !newCustomerCccd.isBlank()) ? newCustomerCccd.trim() : null);
                        userPs.executeUpdate();
                        try (ResultSet keys = userPs.getGeneratedKeys()) {
                            if (keys.next()) {
                                finalUserId = keys.getInt(1);
                            } else {
                                throw new SQLException("Không lấy được ID khách hàng mới tạo.");
                            }
                        }
                    }
                } else {
                    try (PreparedStatement checkUserPs = conn.prepareStatement("SELECT id FROM users WHERE id = ?")) {
                        checkUserPs.setInt(1, finalUserId);
                        try (ResultSet rs = checkUserPs.executeQuery()) {
                            if (!rs.next()) {
                                throw new IllegalArgumentException("Khách hàng đã chọn không tồn tại!");
                            }
                        }
                    }
                }

                Map<Integer, BigDecimal> roomPrices = new LinkedHashMap<>();
                BigDecimal sumPricePerNight = BigDecimal.ZERO;

                String roomInfoSql = """
                        SELECT r.room_number, r.status, rt.base_price
                        FROM rooms r
                        JOIN room_types rt ON r.room_type_id = rt.id
                        WHERE r.id = ?
                        """;
                String overlapSql = """
                        SELECT b.booking_code
                        FROM booking_rooms br
                        JOIN bookings b ON br.booking_id = b.id
                        WHERE br.room_id = ?
                          AND b.status IN ('pending', 'confirmed', 'checked_in')
                          AND b.check_in_date < ?
                          AND b.check_out_date > ?
                        LIMIT 1
                        """;

                for (Integer roomId : uniqueRoomIds) {
                    String roomNumber;
                    String status;
                    BigDecimal basePrice;

                    try (PreparedStatement roomPs = conn.prepareStatement(roomInfoSql)) {
                        roomPs.setInt(1, roomId);
                        try (ResultSet rs = roomPs.executeQuery()) {
                            if (!rs.next()) {
                                throw new IllegalArgumentException("Không tìm thấy phòng có ID = " + roomId);
                            }
                            roomNumber = rs.getString("room_number");
                            status = rs.getString("status");
                            basePrice = rs.getBigDecimal("base_price");
                        }
                    }

                    if (!"available".equals(status)) {
                        throw new IllegalArgumentException(
                                "Phòng " + roomNumber + " hiện không trống (trạng thái: " + status + "), không thể đặt!");
                    }

                    try (PreparedStatement overlapPs = conn.prepareStatement(overlapSql)) {
                        overlapPs.setInt(1, roomId);
                        overlapPs.setDate(2, Date.valueOf(checkOutDate));
                        overlapPs.setDate(3, Date.valueOf(checkInDate));
                        try (ResultSet rs = overlapPs.executeQuery()) {
                            if (rs.next()) {
                                throw new IllegalArgumentException(
                                        "Phòng " + roomNumber + " bị trùng lịch với đơn " + rs.getString("booking_code") + "!");
                            }
                        }
                    }

                    roomPrices.put(roomId, basePrice);
                    sumPricePerNight = sumPricePerNight.add(basePrice);
                }

                BigDecimal totalAmount = sumPricePerNight.multiply(BigDecimal.valueOf(nights));
                String bookingCode = "BK"
                        + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"))
                        + String.format("%02d", BOOKING_SEQUENCE.incrementAndGet() % 100);
                String initialStatus = checkInNow ? "checked_in" : "confirmed";

                String insertBookingSql = """
                        INSERT INTO bookings
                            (booking_code, user_id, check_in_date, check_out_date, actual_check_in, total_amount, status, note)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                int bookingId;
                try (PreparedStatement bookingPs = conn.prepareStatement(insertBookingSql, Statement.RETURN_GENERATED_KEYS)) {
                    bookingPs.setString(1, bookingCode);
                    bookingPs.setInt(2, finalUserId);
                    bookingPs.setDate(3, Date.valueOf(checkInDate));
                    bookingPs.setDate(4, Date.valueOf(checkOutDate));
                    bookingPs.setTimestamp(5, checkInNow ? Timestamp.valueOf(LocalDateTime.now()) : null);
                    bookingPs.setBigDecimal(6, totalAmount);
                    bookingPs.setString(7, initialStatus);
                    bookingPs.setString(8, (note != null && !note.isBlank()) ? note.trim() : null);
                    bookingPs.executeUpdate();

                    try (ResultSet keys = bookingPs.getGeneratedKeys()) {
                        if (keys.next()) {
                            bookingId = keys.getInt(1);
                        } else {
                            throw new SQLException("Không lấy được ID đơn đặt phòng vừa tạo.");
                        }
                    }
                }

                String insertRoomSql = "INSERT INTO booking_rooms (booking_id, room_id, price_per_night) VALUES (?, ?, ?)";
                try (PreparedStatement brPs = conn.prepareStatement(insertRoomSql)) {
                    for (Map.Entry<Integer, BigDecimal> entry : roomPrices.entrySet()) {
                        brPs.setInt(1, bookingId);
                        brPs.setInt(2, entry.getKey());
                        brPs.setBigDecimal(3, entry.getValue());
                        brPs.addBatch();
                    }
                    brPs.executeBatch();
                }

                if (checkInNow) {
                    String occupySql = "UPDATE rooms SET status = 'occupied' WHERE id = ?";
                    try (PreparedStatement occupyPs = conn.prepareStatement(occupySql)) {
                        for (Integer roomId : uniqueRoomIds) {
                            occupyPs.setInt(1, roomId);
                            occupyPs.addBatch();
                        }
                        occupyPs.executeBatch();
                    }
                }

                conn.commit();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("bookingId", bookingId);
                result.put("bookingCode", bookingCode);
                result.put("status", initialStatus);
                result.put("totalAmount", totalAmount);
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public void checkInBooking(int bookingId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String currentStatus;
                try (PreparedStatement ps = conn.prepareStatement("SELECT status FROM bookings WHERE id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Không tìm thấy đơn đặt phòng #" + bookingId);
                        }
                        currentStatus = rs.getString("status");
                    }
                }

                if (!"confirmed".equals(currentStatus) && !"pending".equals(currentStatus)) {
                    throw new IllegalArgumentException(
                            "Chỉ có thể Check-in đơn đang chờ nhận phòng (trạng thái hiện tại: " + currentStatus + ")!");
                }

                String checkRoomsSql = """
                        SELECT r.room_number, r.status
                        FROM booking_rooms br
                        JOIN rooms r ON br.room_id = r.id
                        WHERE br.booking_id = ?
                        """;
                int roomCount = 0;
                try (PreparedStatement ps = conn.prepareStatement(checkRoomsSql)) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            roomCount++;
                            String roomStatus = rs.getString("status");
                            if (!"available".equals(roomStatus)) {
                                throw new IllegalArgumentException(
                                        "Phòng " + rs.getString("room_number") + " hiện đang ở trạng thái '" + roomStatus
                                                + "', chưa thể Check-in! Hãy chuyển phòng về 'available' trước.");
                            }
                        }
                    }
                }

                if (roomCount == 0) {
                    throw new IllegalArgumentException("Đơn đặt phòng này chưa gắn phòng nào!");
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE bookings SET status = 'checked_in', actual_check_in = NOW() WHERE id = ?")) {
                    ps.setInt(1, bookingId);
                    ps.executeUpdate();
                }

                String updateRoomsSql = """
                        UPDATE rooms r
                        JOIN booking_rooms br ON r.id = br.room_id
                        SET r.status = 'occupied'
                        WHERE br.booking_id = ?
                        """;
                try (PreparedStatement ps = conn.prepareStatement(updateRoomsSql)) {
                    ps.setInt(1, bookingId);
                    ps.executeUpdate();
                }

                conn.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public void cancelBooking(int bookingId) throws SQLException {
        String sql = "UPDATE bookings SET status = 'cancelled' WHERE id = ? AND status IN ('pending', 'confirmed')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("Không thể hủy đơn (đơn không tồn tại hoặc đã Check-in / Check-out).");
            }
        }
    }

    private Map<String, Object> computeBookingTotals(Connection conn, int bookingId) throws SQLException {
        Date checkInDate;
        Date checkOutDate;
        String status;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT check_in_date, check_out_date, status FROM bookings WHERE id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không tìm thấy đơn đặt phòng #" + bookingId);
                }
                checkInDate = rs.getDate("check_in_date");
                checkOutDate = rs.getDate("check_out_date");
                status = rs.getString("status");
            }
        }

        long nights = Math.max(1, ChronoUnit.DAYS.between(checkInDate.toLocalDate(), checkOutDate.toLocalDate()));

        BigDecimal pricePerNightSum = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COALESCE(SUM(price_per_night), 0) AS total_per_night FROM booking_rooms WHERE booking_id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pricePerNightSum = rs.getBigDecimal("total_per_night");
                }
            }
        }
        BigDecimal roomTotal = pricePerNightSum.multiply(BigDecimal.valueOf(nights));

        BigDecimal serviceTotal = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COALESCE(SUM(quantity * unit_price), 0) AS total_service FROM booking_services WHERE booking_id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    serviceTotal = rs.getBigDecimal("total_service");
                }
            }
        }

        BigDecimal grandTotal = roomTotal.add(serviceTotal);

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("status", status);
        totals.put("nights", nights);
        totals.put("roomTotal", roomTotal);
        totals.put("serviceTotal", serviceTotal);
        totals.put("grandTotal", grandTotal);
        return totals;
    }

    public Map<String, Object> getBookingDetail(int bookingId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String headerSql = """
                    SELECT b.id, b.booking_code, b.user_id,
                           u.full_name AS customer_name, u.phone AS customer_phone,
                           b.check_in_date, b.check_out_date, b.actual_check_in, b.actual_check_out,
                           b.total_amount, b.status, b.note
                    FROM bookings b
                    JOIN users u ON b.user_id = u.id
                    WHERE b.id = ?
                    """;
            List<Map<String, Object>> headers;
            try (PreparedStatement ps = conn.prepareStatement(headerSql)) {
                ps.setInt(1, bookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    headers = resultSetToList(rs);
                }
            }
            if (headers.isEmpty()) {
                throw new IllegalArgumentException("Không tìm thấy đơn đặt phòng #" + bookingId);
            }

            Map<String, Object> detail = new LinkedHashMap<>(headers.get(0));

            String roomsSql = """
                    SELECT br.id, br.room_id, r.room_number, r.floor,
                           rt.name AS room_type_name, br.price_per_night
                    FROM booking_rooms br
                    JOIN rooms r ON br.room_id = r.id
                    JOIN room_types rt ON r.room_type_id = rt.id
                    WHERE br.booking_id = ?
                    ORDER BY r.room_number ASC
                    """;
            try (PreparedStatement ps = conn.prepareStatement(roomsSql)) {
                ps.setInt(1, bookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    detail.put("rooms", resultSetToList(rs));
                }
            }

            String servicesSql = """
                    SELECT bs.id, bs.service_id, s.name AS service_name, s.unit,
                           bs.quantity, bs.unit_price,
                           (bs.quantity * bs.unit_price) AS line_total,
                           bs.created_at
                    FROM booking_services bs
                    JOIN services s ON bs.service_id = s.id
                    WHERE bs.booking_id = ?
                    ORDER BY bs.id ASC
                    """;
            try (PreparedStatement ps = conn.prepareStatement(servicesSql)) {
                ps.setInt(1, bookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    detail.put("services", resultSetToList(rs));
                }
            }

            Map<String, Object> totals = computeBookingTotals(conn, bookingId);
            detail.put("nights", totals.get("nights"));
            detail.put("roomTotal", totals.get("roomTotal"));
            detail.put("serviceTotal", totals.get("serviceTotal"));
            detail.put("grandTotal", totals.get("grandTotal"));
            return detail;
        }
    }

    public void addServiceToBooking(int bookingId, int serviceId, int quantity) throws SQLException {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng dịch vụ phải lớn hơn hoặc bằng 1!");
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("SELECT status FROM bookings WHERE id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Không tìm thấy đơn đặt phòng #" + bookingId);
                        }
                        if (!"checked_in".equals(rs.getString("status"))) {
                            throw new IllegalArgumentException("Chỉ có thể thêm dịch vụ cho đơn đang ở (checked_in)!");
                        }
                    }
                }

                BigDecimal unitPrice;
                try (PreparedStatement ps = conn.prepareStatement("SELECT price FROM services WHERE id = ?")) {
                    ps.setInt(1, serviceId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Không tìm thấy dịch vụ có ID = " + serviceId);
                        }
                        unitPrice = rs.getBigDecimal("price");
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO booking_services (booking_id, service_id, quantity, unit_price) VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, bookingId);
                    ps.setInt(2, serviceId);
                    ps.setInt(3, quantity);
                    ps.setBigDecimal(4, unitPrice);
                    ps.executeUpdate();
                }

                Map<String, Object> totals = computeBookingTotals(conn, bookingId);
                BigDecimal grandTotal = (BigDecimal) totals.get("grandTotal");
                try (PreparedStatement ps = conn.prepareStatement("UPDATE bookings SET total_amount = ? WHERE id = ?")) {
                    ps.setBigDecimal(1, grandTotal);
                    ps.setInt(2, bookingId);
                    ps.executeUpdate();
                }

                conn.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public Map<String, Object> checkoutAndPay(int bookingId, String paymentMethod) throws SQLException {
        String method = (paymentMethod == null || paymentMethod.isBlank()) ? "cash" : paymentMethod.trim();
        if (!List.of("cash", "bank_transfer", "card", "momo").contains(method)) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ: " + method);
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Map<String, Object> totals = computeBookingTotals(conn, bookingId);
                String currentStatus = (String) totals.get("status");
                if (!"checked_in".equals(currentStatus)) {
                    throw new IllegalArgumentException(
                            "Chỉ có thể Thanh toán & Trả phòng cho đơn đang ở (trạng thái hiện tại: " + currentStatus + ")!");
                }

                BigDecimal roomTotal = (BigDecimal) totals.get("roomTotal");
                BigDecimal serviceTotal = (BigDecimal) totals.get("serviceTotal");
                BigDecimal grandTotal = (BigDecimal) totals.get("grandTotal");

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE bookings SET status = 'checked_out', actual_check_out = NOW(), total_amount = ? WHERE id = ?")) {
                    ps.setBigDecimal(1, grandTotal);
                    ps.setInt(2, bookingId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO payments (booking_id, amount, payment_method, payment_type, status) VALUES (?, ?, ?, 'full', 'completed')")) {
                    ps.setInt(1, bookingId);
                    ps.setBigDecimal(2, grandTotal);
                    ps.setString(3, method);
                    ps.executeUpdate();
                }

                String updateRoomsSql = """
                        UPDATE rooms r
                        JOIN booking_rooms br ON r.id = br.room_id
                        SET r.status = 'cleaning'
                        WHERE br.booking_id = ?
                        """;
                try (PreparedStatement ps = conn.prepareStatement(updateRoomsSql)) {
                    ps.setInt(1, bookingId);
                    ps.executeUpdate();
                }

                conn.commit();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("bookingId", bookingId);
                result.put("roomTotal", roomTotal);
                result.put("serviceTotal", serviceTotal);
                result.put("grandTotal", grandTotal);
                result.put("paymentMethod", method);
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public List<Map<String, Object>> getAllPayments() throws SQLException {
        String sql = """
                SELECT p.id,
                       p.booking_id,
                       b.booking_code,
                       u.full_name AS customer_name,
                       p.amount,
                       p.payment_method,
                       p.payment_type,
                       p.status,
                       p.paid_at
                FROM payments p
                JOIN bookings b ON p.booking_id = b.id
                JOIN users u ON b.user_id = u.id
                ORDER BY p.id DESC
                LIMIT 50
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return resultSetToList(rs);
        }
    }
}
