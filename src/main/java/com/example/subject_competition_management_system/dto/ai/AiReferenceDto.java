package com.example.subject_competition_management_system.dto.ai;

public class AiReferenceDto {
    private String type;
    private String id;
    private String title;
    private String description;
    private String url;

    public AiReferenceDto() {
    }

    public AiReferenceDto(String type, String id, String title, String description, String url) {
        this.type = type;
        this.id = id;
        this.title = title;
        this.description = description;
        this.url = url;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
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

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }
}
