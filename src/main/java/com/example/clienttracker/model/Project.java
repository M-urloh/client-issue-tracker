package com.example.clienttracker.model;

import jakarta.persistence.*;

@Entity
@Table(name = "projects",
       uniqueConstraints = @UniqueConstraint(
           columnNames = {"client_id", "name"}))
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    protected Project() {
    }

    public Project(long id, Client client, String name) {
        this.id = id;
        this.client = client;
        this.name = name;
    }

    public Project(Client client, String name) {
        this.client = client;
        this.name = name;
    }

    public void deactivate() {
        this.active = false;
    }

    public long getId() {
        return id;
    }

    public Client getClient() {
        return client;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }
}