package model;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M (Model): Đại diện cho bảng bookings kèm thông tin khách hàng và phòng đã đặt.
 */
public class Booking {

    private int id;
    private String bookingCode;
    private int userId;
    private String customerName;
    private String customerPhone;
    private Object checkInDate;
    private Object checkOutDate;
    private Object actualCheckIn;
    private Object actualCheckOut;
    private BigDecimal totalAmount;
    private String status;
    private String note;
    private Object createdAt;
    private String roomNumbers;
    private BigDecimal serviceTotal;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public void setBookingCode(String bookingCode) {
        this.bookingCode = bookingCode;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public Object getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(Object checkInDate) {
        this.checkInDate = checkInDate;
    }

    public Object getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(Object checkOutDate) {
        this.checkOutDate = checkOutDate;
    }

    public Object getActualCheckIn() {
        return actualCheckIn;
    }

    public void setActualCheckIn(Object actualCheckIn) {
        this.actualCheckIn = actualCheckIn;
    }

    public Object getActualCheckOut() {
        return actualCheckOut;
    }

    public void setActualCheckOut(Object actualCheckOut) {
        this.actualCheckOut = actualCheckOut;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Object getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Object createdAt) {
        this.createdAt = createdAt;
    }

    public String getRoomNumbers() {
        return roomNumbers;
    }

    public void setRoomNumbers(String roomNumbers) {
        this.roomNumbers = roomNumbers;
    }

    public BigDecimal getServiceTotal() {
        return serviceTotal;
    }

    public void setServiceTotal(BigDecimal serviceTotal) {
        this.serviceTotal = serviceTotal;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("booking_code", bookingCode);
        map.put("user_id", userId);
        map.put("customer_name", customerName);
        map.put("customer_phone", customerPhone);
        map.put("check_in_date", checkInDate);
        map.put("check_out_date", checkOutDate);
        map.put("actual_check_in", actualCheckIn);
        map.put("actual_check_out", actualCheckOut);
        map.put("total_amount", totalAmount);
        map.put("status", status);
        map.put("note", note);
        map.put("created_at", createdAt);
        map.put("room_numbers", roomNumbers);
        map.put("service_total", serviceTotal);
        return map;
    }
}
