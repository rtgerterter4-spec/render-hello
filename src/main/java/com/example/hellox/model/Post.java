package com.example.hellox.model;

import java.util.ArrayList;
import java.util.List;

public class Post {
    private String id, text, authorName, handle, avatar, createdAt, url;
    private List<String> images = new ArrayList<String>();

    // 新增：热门评论列表
    private List<Comment> comments = new ArrayList<Comment>();

    public String getId(){return id;} public void setId(String v){id=v;}
    public String getText(){return text;} public void setText(String v){text=v;}
    public String getAuthorName(){return authorName;} public void setAuthorName(String v){authorName=v;}
    public String getHandle(){return handle;} public void setHandle(String v){handle=v;}
    public String getAvatar(){return avatar;} public void setAvatar(String v){avatar=v;}
    public String getCreatedAt(){return createdAt;} public void setCreatedAt(String v){createdAt=v;}
    public String getUrl(){return url;} public void setUrl(String v){url=v;}
    public List<String> getImages(){return images;} public void setImages(List<String> v){images=v;}

    // 新增：评论 getter / setter
    public List<Comment> getComments() {
        return comments;
    }

    public void setComments(List<Comment> v) {
        comments = v;
    }
}