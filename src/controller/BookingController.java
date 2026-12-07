package controller;

import com.sun.net.httpserver.HttpExchange;
import dao.BookingDao;
import model.Booking;
import util.JsonHelper;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * C (Controller): Tiếp nhận các API Đặt phòng, Check-in, Hủy đơn,
 * Gọi dịch vụ, Thanh toán & Trả phòng (/api/bookings, /api/booking-services, /api/payments).
 */
public class BookingController extends BaseController {

    private final BookingDao bookingDao = new BookingDao();

    public void handle(HttpExchange exchange, String method, String path) throws IOException, SQLException {
        if ("GET".equals(method) && "/api/bookings".equals(path)) {
            List<Map<String, Object>> bookings = bookingDao.getAllBookings()
                    .stream()
                    .map(Booking::toMap)
                    .toList();
            sendJson(exchange, 200, bookings);

        } else if ("GET".equals(method) && "/api/bookings/detail".equals(path)) {
            int bookingId = parseIntOrThrow(getQueryParam(exchange, "id"), "Thiếu tham số id đơn đặt phòng.");
            sendJson(exchange, 200, bookingDao.getBookingDetail(bookingId));

        } else if ("POST".equals(method) && "/api/bookings".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int customerId = JsonHelper.getInt(body, "customerId", 0);
            String newCustomerName = JsonHelper.getString(body, "newCustomerName");
            String newCustomerPhone = JsonHelper.getString(body, "newCustomerPhone");
            String newCustomerCccd = JsonHelper.getString(body, "newCustomerCccd");
            String checkInDate = JsonHelper.getString(body, "checkInDate");
            String checkOutDate = JsonHelper.getString(body, "checkOutDate");
            List<Integer> roomIds = JsonHelper.getIntList(body, "roomIds");
            String note = JsonHelper.getString(body, "note");
            boolean checkInNow = JsonHelper.getBoolean(body, "checkInNow", false);

            Map<String, Object> created = bookingDao.createBooking(
                    customerId, newCustomerName, newCustomerPhone, newCustomerCccd,
                    checkInDate, checkOutDate, roomIds, note, checkInNow);
            sendJson(exchange, 201, created);

        } else if ("POST".equals(method) && "/api/bookings/checkin".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int bookingId = JsonHelper.getInt(body, "bookingId", 0);
            bookingDao.checkInBooking(bookingId);
            sendJson(exchange, 200, Map.of("message", "Check-in thành công! Phòng đã chuyển sang Đang ở."));

        } else if ("POST".equals(method) && "/api/bookings/cancel".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int bookingId = JsonHelper.getInt(body, "bookingId", 0);
            bookingDao.cancelBooking(bookingId);
            sendJson(exchange, 200, Map.of("message", "Đã hủy đơn đặt phòng."));

        } else if ("POST".equals(method) && "/api/booking-services".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int bookingId = JsonHelper.getInt(body, "bookingId", 0);
            int serviceId = JsonHelper.getInt(body, "serviceId", 0);
            int quantity = JsonHelper.getInt(body, "quantity", 1);
            bookingDao.addServiceToBooking(bookingId, serviceId, quantity);
            sendJson(exchange, 201, Map.of("message", "Đã thêm dịch vụ vào hóa đơn!"));

        } else if ("POST".equals(method) && "/api/bookings/checkout".equals(path)) {
            Map<String, Object> body = readJsonBody(exchange);
            int bookingId = JsonHelper.getInt(body, "bookingId", 0);
            String paymentMethod = JsonHelper.getString(body, "paymentMethod");
            sendJson(exchange, 200, bookingDao.checkoutAndPay(bookingId, paymentMethod));

        } else if ("GET".equals(method) && "/api/payments".equals(path)) {
            sendJson(exchange, 200, bookingDao.getAllPayments());

        } else {
            sendError(exchange, 404, "Không tìm thấy API: " + method + " " + path);
        }
    }
}
