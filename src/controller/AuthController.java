package controller;

import com.sun.net.httpserver.HttpExchange;
import dao.AuthDao;
import model.User;
import util.JsonHelper;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * C (Controller): Xử lý đăng nhập, đăng xuất, kiểm tra phiên làm việc (Session Token)
 * và lấy danh sách khách hàng.
 */
public class AuthController extends BaseController {

    private final AuthDao authDao = new AuthDao();

    // Lưu các phiên đăng nhập đang hoạt động trong bộ nhớ: Token -> Thông tin User
    private final Map<String, User> activeSessions = new ConcurrentHashMap<>();

    /**
     * Kiểm tra header "Authorization: Bearer <token>" từ trình duyệt.
     * Trả về User nếu hợp lệ, ngược lại trả về null.
     */
    public User authenticate(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7).trim();
        if (token.isEmpty()) {
            return null;
        }
        return activeSessions.get(token);
    }

    /**
     * Xử lý các route không cần đăng nhập trước: /api/auth/login và /api/auth/logout.
     */
    public void handlePublicAuth(HttpExchange exchange, String method, String path) throws IOException, SQLException {
        if ("POST".equals(method) && "/api/auth/login".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            String username = JsonHelper.getString(body, "username");
            String password = JsonHelper.getString(body, "password");

            User user = authDao.login(username, password);
            if (user == null) {
                sendError(exchange, 401, "Sai Email/SĐT hoặc mật khẩu!");
                return;
            }

            // Tạo mã phiên đăng nhập ngẫu nhiên và lưu lại
            String token = UUID.randomUUID().toString();
            activeSessions.put(token, user);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("token", token);
            response.put("user", user.toMap());
            sendJson(exchange, 200, response);

        } else if ("POST".equals(method) && "/api/auth/logout".equals(path)) {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                activeSessions.remove(authHeader.substring(7).trim());
            }
            sendJson(exchange, 200, Map.of("message", "Đăng xuất thành công!"));

        } else {
            sendError(exchange, 404, "Không tìm thấy API: " + method + " " + path);
        }
    }

    /**
     * Xử lý các route yêu cầu đã đăng nhập: /api/auth/me và /api/customers.
     */
    public void handleProtected(HttpExchange exchange, String method, String path, User currentUser)
            throws IOException, SQLException {
        if ("GET".equals(method) && "/api/auth/me".equals(path)) {
            sendJson(exchange, 200, currentUser.toMap());

        } else if ("GET".equals(method) && "/api/customers".equals(path)) {
            List<Map<String, Object>> customers = authDao.getAllCustomers()
                    .stream()
                    .map(User::toMap)
                    .toList();
            sendJson(exchange, 200, customers);

        } else {
            sendError(exchange, 404, "Không tìm thấy API: " + method + " " + path);
        }
    }
}
