package com.gymflex.gym;

import jakarta.persistence.*;

@Entity
@Table(name = "states")
public class State {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String code;
    private String name;

    protected State() {}
    State(String code, String name) { this.code = code; this.name = name; }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
}
