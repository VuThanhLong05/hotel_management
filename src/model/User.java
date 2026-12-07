package model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M (Model): Đại diện cho một bản ghi trong bảng users (nhân viên, quản lý hoặc khách hàng).
 */
public class User {

    private int id;
    private String fullName;
    private String email;
    private String phone;
    private String cccd;
    private String role;
    private Object createdAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCccd() {
        return cccd;
    }

    public void setCccd(String cccd) {
        this.cccd = cccd;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Object getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Object createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Chuyển đổi sang Map để xuất JSON (cố tình KHÔNG đưa password_hash vào để bảo mật).
     */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("full_name", fullName);
        map.put("email", email);
        map.put("phone", phone);
        map.put("cccd", cccd);
        map.put("role", role);
        map.put("created_at", createdAt);
        return map;
    }
}
