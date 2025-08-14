package com.example.chatbox;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

@RestController
@CrossOrigin(origins = "*")
public class ChatController {
    private final TogetherService togetherService;
    public ChatController(TogetherService togetherService) { this.togetherService = togetherService; }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest req) {
        try {
            // detect if last user message is an image request
            java.util.List<Message> msgs = req.getMessages();
            String lastUser = "";
            for (int i=msgs.size()-1;i>=0;i--) if ("user".equalsIgnoreCase(msgs.get(i).getRole())) { lastUser = msgs.get(i).getContent(); break; }
            boolean wantsImage = lastUser.toLowerCase().contains("image") || lastUser.toLowerCase().startsWith("image:") || lastUser.toLowerCase().contains("show me");
            if (wantsImage) {
                // build prompt: if starts with image:, strip it
                String prompt = lastUser;
                if (prompt.toLowerCase().startsWith("image:")) prompt = prompt.substring(6).trim();
                String md = togetherService.generateImageMarkdown(prompt);
                return ResponseEntity.ok(new ChatResponse(md));
            }
            String reply = togetherService.chatReply(req.getMessages());
            return ResponseEntity.ok(new ChatResponse(reply));
        } catch (Exception e) {
            return ResponseEntity.ok(new ChatResponse("Error: " + e.getMessage()));
        }
    }
}
