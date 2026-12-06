package com.example.hellox.service;

import com.example.hellox.model.Post;
import com.example.hellox.model.Comment;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class FxTwitterService {

    private static final Logger log = LoggerFactory.getLogger(FxTwitterService.class);
    private static final String USER_AGENT = "HelloXReader/1.0 (personal reading dashboard)";
    private static final int MAX_COMMENTS = 10;

    private final RestTemplate restTemplate;
    private final ObjectMapper mapper;
    private final Map<String, String> imgUrlMap = new ConcurrentHashMap<String, String>();

    @Value("${fxtwitter.base-url:https://api.fxtwitter.com}")
    private String baseUrl;
    @Value("${fxtwitter.posts-per-user:30}")
    private int postsPerUser;
    @Value("${fxtwitter.max-posts:30}")
    private int maxPosts;

    public FxTwitterService(RestTemplate restTemplate, ObjectMapper mapper) {
        this.restTemplate = restTemplate;
        this.mapper = mapper;
    }

    public List<Post> fetchLatestPosts(String username) {
        String handle = username.trim().replaceFirst("^@", "");

        List<Post> posts = new ArrayList<Post>();
        try {
            posts.addAll(fetchUser(handle));
        } catch (Exception ex) {
            log.warn("读取 X 用户 @{} 失败: {}", handle, ex.getMessage());
        }

        posts.sort(Comparator.comparing(Post::getCreatedAt).reversed());

        List<Post> latest = posts.stream().limit(Math.max(0, maxPosts)).collect(Collectors.toList());
        fetchCommentsForPosts(latest);
        return latest;
    }

    private List<Post> fetchUser(String handle) throws Exception {
        JsonNode results = requestJson(UriComponentsBuilder.fromHttpUrl(baseUrl)
                .path("/2/profile/{handle}/statuses")
                .queryParam("count", Math.max(10, Math.min(postsPerUser, 50)))
                .buildAndExpand(handle)
                .toUri());

        List<Post> posts = new ArrayList<Post>();

        if (results.path("results").isArray()) {
            results.path("results").forEach(item -> {
                if (!"status".equals(item.path("type").asText("status")) || posts.size() >= postsPerUser) return;

                Post post = new Post();
                post.setId(item.path("id").asText());
                post.setText(item.path("text").asText(""));
                post.setAuthorName(item.path("author").path("name").asText(handle));
                post.setHandle(item.path("author").path("screen_name").asText(handle));
                post.setAvatar(firstText(item.path("author"), "avatar_url", "avatar", "profile_image_url"));
                post.setCreatedAt(item.path("created_at").asText(""));
                post.setUrl(item.path("url").asText("https://x.com/" + handle + "/status/" + post.getId()));
                collectImages(item.path("media"), post.getImages());
                posts.add(post);
            });
        }

        return posts;
    }

    private void fetchCommentsForPosts(List<Post> posts) {
        posts.forEach(post -> {
            try {
                post.setComments(fetchTopComments(post.getId()));
            } catch (Exception ex) {
                log.warn("获取帖子 {} 的评论失败: {}", post.getId(), ex.getMessage());
                post.setComments(new ArrayList<Comment>());
            }
        });
    }

    private List<Comment> fetchTopComments(String postId) throws Exception {
        JsonNode replies = requestJson(UriComponentsBuilder.fromHttpUrl(baseUrl)
                .path("/2/conversation/{id}")
                .queryParam("ranking_mode", "likes")
                .buildAndExpand(postId)
                .toUri()).path("replies");

        if (!replies.isArray()) return new ArrayList<Comment>();

        return toComments(replies);
    }

    private List<Comment> toComments(JsonNode replies) {
        List<Comment> comments = new ArrayList<Comment>();

        replies.forEach(item -> {
            if (!"status".equals(item.path("type").asText())) return;

            Comment comment = new Comment();
            comment.setId(item.path("id").asText(""));
            comment.setText(item.path("text").asText(""));
            comment.setAuthorName(item.path("author").path("name").asText(""));
            comment.setHandle(item.path("author").path("screen_name").asText(""));
            comment.setAvatar(firstText(item.path("author"), "avatar_url", "avatar", "profile_image_url"));
            comment.setCreatedAt(item.path("created_at").asText(""));
            comment.setUrl(item.path("url").asText(""));
            comment.setLikes(item.path("likes").asInt(0));
            comments.add(comment);
        });

        comments.sort(Comparator.comparingInt(Comment::getLikes).reversed());
        return comments.stream().limit(MAX_COMMENTS).collect(Collectors.toList());
    }

    private JsonNode requestJson(URI uri) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set("User-Agent", USER_AGENT);

        return mapper.readTree(restTemplate.exchange(uri, HttpMethod.GET, new HttpEntity<String>(headers), String.class).getBody());
    }

    private String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.hasNonNull(field) && node.get(field).isValueNode()) return node.get(field).asText();
        }
        return "";
    }

    private void collectImages(JsonNode media, List<String> urls) {
        if (media.path("all").isArray()) media.path("all").forEach(item -> {
            if ("photo".equalsIgnoreCase(item.path("type").asText())) addImage(item, urls);
        });
    }

    private void addImage(JsonNode node, List<String> urls) {
        String value = firstText(node, "url", "src", "media_url_https");
        if (value.startsWith("https://") && !imgUrlMap.containsValue(value)) {
            String key = UUID.randomUUID().toString();
            urls.add(key);
            imgUrlMap.put(key, value);
        }
    }

    public Map<String, String> getImgUrlMap() {
        return imgUrlMap;
    }
}