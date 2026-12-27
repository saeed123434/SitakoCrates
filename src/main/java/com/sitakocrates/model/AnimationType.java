package com.sitakocrates.model;

public enum AnimationType {
    CSGO,
    ROULETTE,
    WHEEL,
    INSTANT;


    public static AnimationType fromString(String name) {
        if (name == null) {
            return CSGO;
        }
        try {
            return AnimationType.valueOf(name.toUpperCase());
        }
        catch (IllegalArgumentException e) {
            return CSGO;
        }
    }
}

