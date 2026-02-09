package com.twilio.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple Twilio ConversationRelay demo application using Java 21 and Spring Boot.
 * This app demonstrates how to handle ConversationRelay without OpenAI,
 * providing simple echo and informative responses.
 */
@SpringBootApplication
public class ConversationRelayServer {
    private static final Logger logger = LoggerFactory.getLogger(ConversationRelayServer.class);

    public static void main(String[] args) {
        SpringApplication.run(ConversationRelayServer.class, args);
    }
}

@RestController
class TwiMLController {
    private static final Logger logger = LoggerFactory.getLogger(TwiMLController.class);
    
    @Value("${app.domain:localhost:8080}")
    private String domain;
    
    private static final String WELCOME_GREETING = 
        "Hi! I am a voice assistant powered by Twilio ConversationRelay. " +
        "This is a simple demo without AI. Ask me something!";
    
    @GetMapping("/")
    public String health() {
        return "Twilio ConversationRelay Demo Server is running!";
    }
    
    @GetMapping(value = "/twiml", produces = MediaType.APPLICATION_XML_VALUE)
    public String getTwiml() {
        logger.info("Served TwiML for incoming call");
        return generateTwiML();
    }
    
    @PostMapping(value = "/twiml", produces = MediaType.APPLICATION_XML_VALUE)
    public String postTwiml() {
        logger.info("Served TwiML for incoming call");
        return generateTwiML();
    }
    
    private String generateTwiML() {
        String wsUrl = String.format("wss://%s/ws", domain);
        return String.format("""
            <?xml version="1.0" encoding="UTF-8"?>
            <Response>
              <Connect>
                <ConversationRelay url="%s" welcomeGreeting="%s" />
              </Connect>
            </Response>
            """, wsUrl, WELCOME_GREETING);
    }
}

@Configuration
@EnableWebSocket
class WebSocketConfig implements WebSocketConfigurer {
    private final ConversationRelayWebSocketHandler webSocketHandler;
    
    public WebSocketConfig(ConversationRelayWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;
    }
    
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Note: setAllowedOrigins("*") is used for demo purposes only.
        // In production, restrict to specific trusted origins.
        registry.addHandler(webSocketHandler, "/ws").setAllowedOrigins("*");
    }
}

@Component
class ConversationRelayWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(ConversationRelayWebSocketHandler.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, ConversationSession> sessions = new ConcurrentHashMap<>();
    private final Map<WebSocketSession, String> sessionToCallSid = new ConcurrentHashMap<>();
    
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        logger.info("WebSocket connection established: {}", session.getId());
    }
    
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // Log message payload at DEBUG level for troubleshooting (enable only in non-production environments)
        logger.debug("Received message payload: {}", message.getPayload());
        try {
            JsonNode json = objectMapper.readTree(message.getPayload());
            String type = json.get("type").asText();
            
            switch (type) {
                case "setup" -> handleSetup(session, json);
                case "prompt" -> handlePrompt(session, json);
                case "interrupt" -> handleInterrupt(session, json);
                default -> logger.warn("Unknown message type received: {}", type);
            }
        } catch (Exception e) {
            logger.error("Error processing WebSocket message", e);
        }
    }
    
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String callSid = sessionToCallSid.remove(session);
        if (callSid != null) {
            sessions.remove(callSid);
            logger.info("WebSocket closed for call: {}", callSid);
        }
    }
    
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        logger.error("WebSocket error for session: {}", session.getId(), exception);
    }
    
    private void handleSetup(WebSocketSession session, JsonNode json) {
        String callSid = json.get("callSid").asText();
        sessionToCallSid.put(session, callSid);
        
        ConversationSession convSession = new ConversationSession(callSid);
        sessions.put(callSid, convSession);
        
        logger.info("Setup completed for call: {}", callSid);
    }
    
    private void handlePrompt(WebSocketSession session, JsonNode json) throws Exception {
        String callSid = sessionToCallSid.get(session);
        String voicePrompt = json.get("voicePrompt").asText();
        
        logger.info("Processing prompt for call {}: {}", callSid, voicePrompt);
        
        ConversationSession convSession = sessions.get(callSid);
        if (convSession != null) {
            convSession.addUserMessage(voicePrompt);
            
            // Generate simple response without AI
            String response = generateSimpleResponse(voicePrompt, convSession);
            convSession.addAssistantMessage(response);
            
            // Send response back to Twilio
            ObjectNode responseJson = objectMapper.createObjectNode();
            responseJson.put("type", "text");
            responseJson.put("token", response);
            responseJson.put("last", true);
            
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(responseJson)));
            logger.info("Sent response for call {}: {}", callSid, response);
        } else {
            logger.warn("No session found for call: {}", callSid);
        }
    }
    
    private void handleInterrupt(WebSocketSession session, JsonNode json) {
        String callSid = sessionToCallSid.get(session);
        logger.info("Handling interruption for call: {}", callSid);
    }
    
    /**
     * Generate a simple response without AI.
     * This implementation provides basic responses based on keywords.
     */
    private String generateSimpleResponse(String prompt, ConversationSession session) {
        String lowerPrompt = prompt.toLowerCase();
        
        // Simple keyword-based responses
        if (lowerPrompt.contains("hello") || lowerPrompt.contains("hi")) {
            return "Hello! How can I help you today?";
        } else if (lowerPrompt.contains("how are you")) {
            return "I'm doing great! Thank you for asking. I'm a simple voice assistant demo.";
        } else if (lowerPrompt.contains("time")) {
            return "I'm a simple demo, so I don't have access to the current time. But I can echo back what you say!";
        } else if (lowerPrompt.contains("weather")) {
            return "I don't have access to weather information in this demo. This is a basic ConversationRelay example without external integrations.";
        } else if (lowerPrompt.contains("name")) {
            return "I'm a Twilio ConversationRelay demo assistant. I'm here to demonstrate how ConversationRelay works!";
        } else if (lowerPrompt.contains("help")) {
            return "I'm a simple demo application. I can respond to basic questions. Try asking me about the weather, time, or just say hello!";
        } else if (lowerPrompt.contains("thank")) {
            return "You're welcome! Is there anything else I can help you with?";
        } else if (lowerPrompt.contains("bye") || lowerPrompt.contains("goodbye")) {
            return "Goodbye! Thanks for trying out this ConversationRelay demo. Have a great day!";
        } else {
            // Echo back what was said with a friendly message
            return String.format("You said: %s. This is a simple demo that echoes your messages. " +
                "Try saying 'help' for more information!", prompt);
        }
    }
    
    /**
     * Simple session to track conversation state
     */
    private static class ConversationSession {
        private final String callSid;
        private int messageCount = 0;
        
        public ConversationSession(String callSid) {
            this.callSid = callSid;
        }
        
        public void addUserMessage(String message) {
            messageCount++;
        }
        
        public void addAssistantMessage(String message) {
            // Track assistant messages if needed
        }
        
        public int getMessageCount() {
            return messageCount;
        }
    }
}
