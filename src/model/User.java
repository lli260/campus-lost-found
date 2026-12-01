package model;

import java.time.LocalDateTime;

/** 用户实体，对应表 user */
public class User {
    private int id;
    private String username;
    private String password;
    private String realName;
    private String phone;
    private String email;
    private String role;      // STUDENT / ADMIN
    private String status;    // ACTIVE / DISABLED
    private LocalDateTime createdAt;

    public String displayName() {
        return realName == null || realName.trim().isEmpty() ? username : realName;
    }
    public boolean isAdmin() { return "ADMIN".equals(role); }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
