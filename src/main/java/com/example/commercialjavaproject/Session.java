package com.example.commercialjavaproject;

public class Session {
    public static Long userId;
    public static String userRole;
    public static String userName;
    public static String userEmail;

    public static void clear() {
        userId = null;
        userRole = null;
        userName = null;
        userEmail = null;
    }
}