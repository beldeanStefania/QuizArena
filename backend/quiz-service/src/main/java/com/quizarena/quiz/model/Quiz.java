package com.quizarena.quiz.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Column;

import java.util.UUID;

@Entity
public class Quiz {
    @Id
    private String id;

    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @JsonProperty("owner_id")
    @Column(name = "owner_id")
    private String ownerId;

    private String status;

    protected Quiz() {
    }

    public Quiz(String title, String description, String ownerId, String status) {
        this.id = UUID.randomUUID().toString();
        this.title = title;
        this.description = description;
        this.ownerId = ownerId;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
