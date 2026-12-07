package controller;

import com.sun.net.httpserver.HttpExchange;
import dao.RoomDao;
import model.Room;
import model.RoomType;
import util.JsonHelper;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * C (Controller): Tiếp nhận các API quản lý Loại phòng (/api/room-types)
 * và quản lý Phòng (/api/rooms).
 */
public class RoomController extends BaseController {

    private final RoomDao roomDao = new RoomDao();

    public void handle(HttpExchange exchange, String method, String path) throws IOException, SQLException {
        // =====================================================================
        // 1. QUẢN LÝ LOẠI PHÒNG (/api/room-types)
        // =====================================================================
        if ("GET".equals(method) && "/api/room-types".equals(path)) {
            List<Map<String, Object>> list = roomDao.getAllRoomTypes().stream().map(RoomType::toMap).toList();
            sendJson(exchange, 200, list);

        } else if ("POST".equals(method) && "/api/room-types".equals(path)) {
            RoomType rt = buildRoomTypeFromBody(readJsonBody(exchange), false);
            RoomType created = roomDao.createRoomType(rt);
            sendJson(exchange, 201, Map.of("message", "Thêm loại phòng thành công!", "roomType", created.toMap()));

        } else if ("PUT".equals(method) && "/api/room-types".equals(path)) {
            RoomType rt = buildRoomTypeFromBody(readJsonBody(exchange), true);
            roomDao.updateRoomType(rt);
            sendJson(exchange, 200, Map.of("message", "Cập nhật loại phòng thành công!"));

        } else if ("DELETE".equals(method) && "/api/room-types".equals(path)) {
            int id = parseIntOrThrow(getQueryParam(exchange, "id"), "Thiếu ID loại phòng cần xóa.");
            roomDao.deleteRoomType(id);
            sendJson(exchange, 200, Map.of("message", "Đã xóa loại phòng!"));

        // =====================================================================
        // 2. QUẢN LÝ PHÒNG & SƠ ĐỒ PHÒNG (/api/rooms)
        // =====================================================================
        } else if ("GET".equals(method) && "/api/rooms".equals(path)) {
            List<Map<String, Object>> list = roomDao.getAllRooms().stream().map(Room::toMap).toList();
            sendJson(exchange, 200, list);

        } else if ("POST".equals(method) && "/api/rooms".equals(path)) {
            Room room = buildRoomFromBody(readJsonBody(exchange), false);
            Room created = roomDao.createRoom(room);
            sendJson(exchange, 201, Map.of("message", "Thêm phòng mới thành công!", "room", created.toMap()));

        } else if ("PUT".equals(method) && "/api/rooms".equals(path)) {
            Room room = buildRoomFromBody(readJsonBody(exchange), true);
            roomDao.updateRoom(room);
            sendJson(exchange, 200, Map.of("message", "Cập nhật thông tin phòng thành công!"));

        } else if ("POST".equals(method) && "/api/rooms/status".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int roomId = JsonHelper.getInt(body, "roomId", 0);
            String status = JsonHelper.getString(body, "status");
            roomDao.updateRoomStatus(roomId, status);
            sendJson(exchange, 200, Map.of("message", "Cập nhật trạng thái phòng thành công!"));

        } else if ("DELETE".equals(method) && "/api/rooms".equals(path)) {
            int id = parseIntOrThrow(getQueryParam(exchange, "id"), "Thiếu ID phòng cần xóa.");
            roomDao.deleteRoom(id);
            sendJson(exchange, 200, Map.of("message", "Đã xóa phòng!"));

        } else {
            sendError(exchange, 404, "Không tìm thấy API: " + method + " " + path);
        }
    }

    private RoomType buildRoomTypeFromBody(Map<String, Object> body, boolean requireId) {
        RoomType rt = new RoomType();
        if (requireId) {
            rt.setId(JsonHelper.getInt(body, "id", 0));
        }
        rt.setName(JsonHelper.getString(body, "name"));
        rt.setBasePrice(JsonHelper.getBigDecimal(body, "basePrice", BigDecimal.ZERO));
        rt.setCapacity(JsonHelper.getInt(body, "capacity", 2));
        rt.setDescription(JsonHelper.getString(body, "description"));
        rt.setImageUrl(JsonHelper.getString(body, "imageUrl"));
        return rt;
    }

    private Room buildRoomFromBody(Map<String, Object> body, boolean requireId) {
        Room room = new Room();
        if (requireId) {
            room.setId(JsonHelper.getInt(body, "id", 0));
        }
        room.setRoomTypeId(JsonHelper.getInt(body, "roomTypeId", 0));
        room.setRoomNumber(JsonHelper.getString(body, "roomNumber"));
        room.setFloor(JsonHelper.getInt(body, "floor", 1));
        room.setStatus(JsonHelper.getString(body, "status"));
        return room;
    }
}
