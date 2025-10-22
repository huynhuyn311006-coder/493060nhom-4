package com.dnu.eventhub.model;

import java.io.Serializable;

public class User implements Serializable {
    private String name;
    private Role role;

    public User() {}

    public User(String name, Role role) {
        this.name = name;
        this.role = role;
    }

    public String getName() {
        return name;
    }

    public Role getRole() {
        return role;
    }
}