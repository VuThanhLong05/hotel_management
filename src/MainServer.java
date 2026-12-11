import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import config.DatabaseConnection;
import controller.AuthController;
import controller.BookingController;
import controller.RoomController;
import controller.ServiceController;
import model.User;
import util.JsonHelper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Điểm khởi chạy chính (Router) của ứng dụng Quản lý Khách sạn theo mô hình MVC:
 * - M (Model): model/User, RoomType, Room, ServiceItem, Booking (+ dao/* truy vấn MySQL)
 * - V (View): Thư mục web/ (HTML, CSS, JS)
 * - C (Controller): controller/AuthController, RoomController, ServiceController, BookingController
 */
public class MainServer {

    private static final int PORT = 8080;

    private static final AuthController AUTH_CONTROLLER = new AuthController();
    private static final RoomController ROOM_CONTROLLER = new RoomController();
    private static final ServiceController SERVICE_CONTROLLER = new ServiceController();
    private static final BookingController BOOKING_CONTROLLER = new BookingController();

    private static Path webDirectory;

    public static void main(String[] args) throws IOException {
        webDirectory = resolveWebDirectory();
        System.out.println("Thư mục giao diện (View): " + webDirectory.toAbsolutePath());

        // Kiểm tra kết nối MySQL lúc khởi động
        try (Connection ignored = DatabaseConnection.getConnection()) {
            System.out.println("==> Kết nối MySQL (hotel_management) THÀNH CÔNG!");
        } catch (SQLException e) {
            System.err.println("==> CẢNH BÁO: Chưa kết nối được MySQL: " + e.getMessage());
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/", MainServer::handleApiRequest);
        server.createContext("/", MainServer::handleStaticFile);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("============================================================");
        System.out.println("Server Quản lý Khách sạn (MVC) đang chạy tại: http://localhost:" + PORT);
        // System.out.println("Tài khoản đăng nhập mẫu: admin@hotel.vn / 123456");
        System.out.println("============================================================");
    }

    /**
     * Điều phối các request API tới đúng Controller tương ứng (có kiểm tra đăng nhập).
     */
    private static void handleApiRequest(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());
        String method = exchange.getRequestMethod().toUpperCase();

        if ("OPTIONS".equals(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        String path = exchange.getRequestURI().getPath();

        try {
            // 1. API công khai (Đăng nhập / Đăng xuất)
            if ("/api/auth/login".equals(path) || "/api/auth/logout".equals(path)) {
                AUTH_CONTROLLER.handlePublicAuth(exchange, method, path);
                return;
            }

            // 2. Mọi API khác đều bắt buộc phải đăng nhập hợp lệ
            User currentUser = AUTH_CONTROLLER.authenticate(exchange);
            if (currentUser == null) {
                sendJson(exchange, 401, Map.of("error", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại!"));
                return;
            }

            // 3. Phân luồng sang Controller phụ trách
            if (path.startsWith("/api/auth/") || "/api/customers".equals(path)) {
                AUTH_CONTROLLER.handleProtected(exchange, method, path, currentUser);
            } else if (path.startsWith("/api/room-types") || path.startsWith("/api/rooms")) {
                ROOM_CONTROLLER.handle(exchange, method, path);
            } else if (path.startsWith("/api/services")) {
                SERVICE_CONTROLLER.handle(exchange, method, path);
            } else if (path.startsWith("/api/bookings") || "/api/booking-services".equals(path) || "/api/payments".equals(path)) {
                BOOKING_CONTROLLER.handle(exchange, method, path);
            } else {
                sendJson(exchange, 404, Map.of("error", "Không tìm thấy API: " + method + " " + path));
            }
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        } catch (SQLException e) {
            e.printStackTrace();
            sendJson(exchange, 500, Map.of("error", "Lỗi MySQL: " + e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(exchange, 500, Map.of("error", "Lỗi hệ thống: " + e.getMessage()));
        }
    }

    /**
     * Phục vụ file tĩnh giao diện View (HTML, CSS, JS) từ thư mục web/.
     */
    private static void handleStaticFile(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "text/plain; charset=UTF-8", "Method Not Allowed");
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        if ("/".equals(requestPath) || requestPath.isBlank()) {
            requestPath = "/index.html";
        }

        String relativePath = requestPath.substring(1);
        Path targetFile = webDirectory.resolve(relativePath).normalize();

        if (!targetFile.startsWith(webDirectory) || !Files.exists(targetFile) || Files.isDirectory(targetFile)) {
            sendText(exchange, 404, "text/plain; charset=UTF-8", "404 - Không tìm thấy file: " + requestPath);
            return;
        }

        byte[] content = Files.readAllBytes(targetFile);
        String contentType = detectContentType(targetFile.getFileName().toString());
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(content);
        }
    }

    private static Path resolveWebDirectory() {
        Path direct = Paths.get("web").toAbsolutePath().normalize();
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = Paths.get("../web").toAbsolutePath().normalize();
        if (Files.isDirectory(parent)) {
            return parent;
        }
        return direct;
    }

    private static String detectContentType(String fileName) {
        if (fileName.endsWith(".html")) return "text/html; charset=UTF-8";
        if (fileName.endsWith(".css")) return "text/css; charset=UTF-8";
        if (fileName.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (fileName.endsWith(".json")) return "application/json; charset=UTF-8";
        return "application/octet-stream";
    }

    private static void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static void sendJson(HttpExchange exchange, int statusCode, Object data) throws IOException {
        sendText(exchange, statusCode, "application/json; charset=UTF-8", JsonHelper.toJson(data));
    }

    private static void sendText(HttpExchange exchange, int statusCode, String contentType, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
