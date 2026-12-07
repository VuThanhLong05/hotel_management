package controller;

import com.sun.net.httpserver.HttpExchange;
import dao.ServiceDao;
import model.ServiceItem;
import util.JsonHelper;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * C (Controller): Tiếp nhận các API quản lý Danh mục dịch vụ (/api/services).
 */
public class ServiceController extends BaseController {

    private final ServiceDao serviceDao = new ServiceDao();

    public void handle(HttpExchange exchange, String method, String path) throws IOException, SQLException {
        if ("GET".equals(method) && "/api/services".equals(path)) {
            List<Map<String, Object>> list = serviceDao.getAllServices().stream().map(ServiceItem::toMap).toList();
            sendJson(exchange, 200, list);

        } else if ("POST".equals(method) && "/api/services".equals(path)) {
            ServiceItem item = buildServiceFromBody(readJsonBody(exchange), false);
            ServiceItem created = serviceDao.createService(item);
            sendJson(exchange, 201, Map.of("message", "Thêm dịch vụ mới thành công!", "service", created.toMap()));

        } else if ("PUT".equals(method) && "/api/services".equals(path)) {
            ServiceItem item = buildServiceFromBody(readJsonBody(exchange), true);
            serviceDao.updateService(item);
            sendJson(exchange, 200, Map.of("message", "Cập nhật dịch vụ thành công!"));

        } else if ("DELETE".equals(method) && "/api/services".equals(path)) {
            int id = parseIntOrThrow(getQueryParam(exchange, "id"), "Thiếu ID dịch vụ cần xóa.");
            serviceDao.deleteService(id);
            sendJson(exchange, 200, Map.of("message", "Đã xóa dịch vụ!"));

        } else {
            sendError(exchange, 404, "Không tìm thấy API: " + method + " " + path);
        }
    }

    private ServiceItem buildServiceFromBody(Map<String, Object> body, boolean requireId) {
        ServiceItem item = new ServiceItem();
        if (requireId) {
            item.setId(JsonHelper.getInt(body, "id", 0));
        }
        item.setName(JsonHelper.getString(body, "name"));
        item.setPrice(JsonHelper.getBigDecimal(body, "price", BigDecimal.ZERO));
        item.setUnit(JsonHelper.getString(body, "unit"));
        return item;
    }
}
