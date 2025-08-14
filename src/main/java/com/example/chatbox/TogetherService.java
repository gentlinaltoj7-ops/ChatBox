package com.example.chatbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
public class TogetherService {
    @Value("${together.api.key:}")
    private String apiKey;

    @Value("${together.api.chat.url:https://api.together.xyz/v1/chat/completions}")
    private String chatUrl;

    @Value("${together.api.image.url:https://api.together.xyz/v1/images/generate}")
    private String imageUrl;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public String chatReply(java.util.List<Message> messages) throws Exception {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("Together API key not configured");
        Map<String,Object> sys = new HashMap<>();
        sys.put("role","system");
        sys.put("content","You are a helpful assistant. ALWAYS respond in Markdown. Use headings, lists, code blocks, and images (with URLs) when appropriate.");

        java.util.List<Map<String,String>> payloadMessages = new java.util.ArrayList<>();
        payloadMessages.add((Map)sys);
        for (Message m: messages) {
            Map<String,String> mm = new HashMap<>();
            mm.put("role", m.getRole());
            mm.put("content", m.getContent());
            payloadMessages.add(mm);
        }
        Map<String,Object> payload = new HashMap<>();
        payload.put("model","meta-llama/Meta-Llama-3.1-8B-Instruct-Turbo");
        payload.put("messages", payloadMessages);
        payload.put("max_tokens", 800);

        String body = mapper.writeValueAsString(payload);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(chatUrl))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) throw new RuntimeException("Together chat error " + res.statusCode() + ": " + res.body());
        JsonNode root = mapper.readTree(res.body());
        String reply = "";
        if (root.has("choices") && root.get("choices").isArray() && root.get("choices").size()>0) {
            reply = root.get("choices").get(0).path("message").path("content").asText("");
        } else if (root.has("output")) {
            reply = root.path("output").asText("");
        } else reply = root.toString();
        if (reply==null || reply.isBlank()) reply="(empty reply)";
        return reply.trim();
    }

    public String generateImageMarkdown(String prompt) throws Exception {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("Together API key not configured");
        Map<String,Object> p = new HashMap<>();
        p.put("model","image-alpha-001");
        p.put("prompt", prompt);
        p.put("size","1024x1024");
        String body = mapper.writeValueAsString(p);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(imageUrl))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) throw new RuntimeException("Together image error " + res.statusCode() + ": " + res.body());
        JsonNode root = mapper.readTree(res.body());
        String imageFound = null;
        if (root.has("data") && root.get("data").isArray() && root.get("data").size()>0) {
            JsonNode d = root.get("data").get(0);
            if (d.has("url")) imageFound = d.get("url").asText();
            else if (d.has("b64_json")) imageFound = "data:image/png;base64," + d.get("b64_json").asText();
        } else if (root.has("url")) imageFound = root.get("url").asText();
        if (imageFound==null || imageFound.isBlank()) throw new RuntimeException("Could not parse image URL: " + res.body());
        return "![generated image](" + imageFound + ")";
    }
}
