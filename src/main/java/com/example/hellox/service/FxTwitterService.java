package com.example.hellox.service;

import com.example.hellox.model.Post;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class FxTwitterService {
    private static final Logger log = LoggerFactory.getLogger(FxTwitterService.class);
    private final RestTemplate restTemplate; private final ObjectMapper mapper;
    @Value("${fxtwitter.base-url:https://api.fxtwitter.com}") private String baseUrl;
    @Value("${fxtwitter.users:}") private String configuredUsers;
    @Value("${fxtwitter.posts-per-user:30}") private int postsPerUser;
    @Value("${fxtwitter.max-posts:30}") private int maxPosts;

    private Map<String,String> imgUrlMap = new HashMap<>();
    public FxTwitterService(RestTemplate restTemplate, ObjectMapper mapper) { this.restTemplate=restTemplate; this.mapper=mapper; }

    public List<Post> fetchLatestPosts(String username) {
        List<Post> all = new ArrayList<Post>();
        String handle = username.trim().replaceFirst("^@", "");
        try { all.addAll(fetchUser(handle)); }
        catch (Exception ex) { log.warn("读取 X 用户 @{} 失败: {}", handle, ex.getMessage()); }
        Collections.sort(all, new Comparator<Post>() { public int compare(Post a, Post b) { return b.getCreatedAt().compareTo(a.getCreatedAt()); }});
        if (all.size() > maxPosts) return new ArrayList<Post>(all.subList(0, maxPosts));
        return all;
    }

    private List<Post> fetchUser(String handle) throws Exception {
        String encoded = URLEncoder.encode(handle, "UTF-8");
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl).path("/2/profile/{handle}/statuses").queryParam("count", Math.max(10, Math.min(postsPerUser, 50))).buildAndExpand(encoded).toUriString();
        HttpHeaders headers = new HttpHeaders(); headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON)); headers.set("User-Agent", "HelloXReader/1.0 (personal reading dashboard)");
        ResponseEntity<String> response = restTemplate.exchange(new URI(url), HttpMethod.GET, new HttpEntity<String>(headers), String.class);
        JsonNode root = mapper.readTree(response.getBody()); JsonNode results = root.path("results");
        List<Post> posts = new ArrayList<Post>();
        if (results.isArray()) for (JsonNode item : results) {
            if (!"status".equals(item.path("type").asText("status"))) continue;
            Post post = new Post();
            post.setId(item.path("id").asText());
            post.setText(item.path("text").asText(""));
            JsonNode author = item.path("author");
            post.setAuthorName(author.path("name").asText(handle));
            post.setHandle(author.path("screen_name").asText(handle));
            post.setAvatar(firstText(author, "avatar_url", "avatar", "profile_image_url"));
            post.setCreatedAt(item.path("created_at").asText(""));
            post.setUrl(item.path("url").asText("https://x.com/"+handle+"/status/"+post.getId()));
            collectImages(item.path("media"), post.getImages());
            posts.add(post); if (posts.size() >= postsPerUser) break;
        }
        return posts;
    }

    private String firstText(JsonNode node, String... fields) { for(String f:fields) if(node.hasNonNull(f) && node.get(f).isValueNode()) return node.get(f).asText(); return ""; }
    private void collectImages(JsonNode media, List<String> urls) {
        JsonNode photos = media.path("photos");
        if (photos.isArray()) for(JsonNode photo:photos) addImage(photo, urls);
        JsonNode all = media.path("all");
        if (all.isArray()) for(JsonNode item:all) if ("photo".equalsIgnoreCase(item.path("type").asText())) addImage(item, urls);
    }
    private void addImage(JsonNode node, List<String> urls) {
        String value = firstText(node, "url", "src", "media_url_https");
        if (value.startsWith("https://") && !urls.contains(value)){
            String imgUrlKey = UUID.randomUUID().toString();
            urls.add(imgUrlKey);
            imgUrlMap.put(imgUrlKey,value);
        }
    }

    public Map<String, String> getImgUrlMap() {
        return imgUrlMap;
    }
}
