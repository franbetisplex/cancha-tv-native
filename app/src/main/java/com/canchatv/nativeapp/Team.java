package com.canchatv.nativeapp;

public class Team {

    public String name = "";
    public String logo = "";
    public String color = "";

    public boolean hasLogo() {
        return logo != null && !logo.isEmpty();
    }
}
