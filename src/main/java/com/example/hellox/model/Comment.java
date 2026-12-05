package com.example.hellox.model;

public class Comment {

    private String id;
    private String text;
    private String authorName;
    private String handle;
    private String avatar;
    private String createdAt;
    private String url;
    private int likes;

    public String getId() {
        return id;
    }

    public void setId(String v) {
        id = v;
    }

    public String getText() {
        return text;
    }

    public void setText(String v) {
        text = v;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String v) {
        authorName = v;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String v) {
        handle = v;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String v) {
        avatar = v;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String v) {
        createdAt = v;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String v) {
        url = v;
    }

    public int getLikes() {
        return likes;
    }

    public void setLikes(int v) {
        likes = v;
    }
}