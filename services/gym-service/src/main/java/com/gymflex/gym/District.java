package com.gymflex.gym;

import jakarta.persistence.*;

@Entity
@Table(name = "districts")
public class District {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "state_id") private State state;
    private String name;

    protected District() {}
    District(State state, String name) { this.state = state; this.name = name; }

    public State getState() { return state; }
    public String getName() { return name; }
}
