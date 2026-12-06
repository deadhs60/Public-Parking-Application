package com.parkingapp.model;

public class UserAccount {
    private final String id;
    private final String password;
    private final UserRole role;
    private final String displayName;

    public UserAccount(String id, String password, UserRole role, String displayName) {
        this.id = id.trim().toUpperCase();
        this.password = password;
        this.role = role;
        this.displayName = displayName;
    }

    public String getId() { return id; }
    public boolean verifyPassword(String inputPassword) {
        return password.equals(inputPassword);
    }
    public UserRole getRole() { return role; }
    public String getDisplayName() { return displayName; }
}