package model;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M (Model): Đại diện cho bảng rooms kèm các thông tin hiển thị từ bảng room_types và khách đang ở.
 */
public class Room {

    private int id;
    private int roomTypeId;
    private String roomNumber;
    private int floor;
    private String status;

    // Các trường mở rộng lấy từ phép JOIN để hiển thị trên giao diện
    private String roomTypeName;
    private BigDecimal basePrice;
    private int capacity;
    private String description;
    private String imageUrl;
    private Integer activeBookingId;
    private String activeBookingCode;
    private String currentGuestName;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getRoomTypeId() {
        return roomTypeId;
    }

    public void setRoomTypeId(int roomTypeId) {
        this.roomTypeId = roomTypeId;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public int getFloor() {
        return floor;
    }

    public void setFloor(int floor) {
        this.floor = floor;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRoomTypeName() {
        return roomTypeName;
    }

    public void setRoomTypeName(String roomTypeName) {
        this.roomTypeName = roomTypeName;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Integer getActiveBookingId() {
        return activeBookingId;
    }

    public void setActiveBookingId(Integer activeBookingId) {
        this.activeBookingId = activeBookingId;
    }

    public String getActiveBookingCode() {
        return activeBookingCode;
    }

    public void setActiveBookingCode(String activeBookingCode) {
        this.activeBookingCode = activeBookingCode;
    }

    public String getCurrentGuestName() {
        return currentGuestName;
    }

    public void setCurrentGuestName(String currentGuestName) {
        this.currentGuestName = currentGuestName;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("room_type_id", roomTypeId);
        map.put("room_number", roomNumber);
        map.put("floor", floor);
        map.put("status", status);
        map.put("room_type_name", roomTypeName);
        map.put("base_price", basePrice);
        map.put("capacity", capacity);
        map.put("description", description);
        map.put("image_url", imageUrl);
        map.put("active_booking_id", activeBookingId);
        map.put("active_booking_code", activeBookingCode);
        map.put("current_guest_name", currentGuestName);
        return map;
    }
}
