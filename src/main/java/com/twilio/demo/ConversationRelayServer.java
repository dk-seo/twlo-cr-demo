package com.twilio.demo;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.github.cdimascio.dotenv.Dotenv;
import io.javalin.Javalin;
import io.javalin.websocket.WsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple Twilio ConversationRelay demo application using Java 21.
 * This app demonstrates how to handle ConversationRelay without OpenAI,
 * providing simple echo and informative responses.
 */
public class ConversationRelayServer {
    private static final Logger logger = LoggerFactory.getLogger(ConversationRelayServer.class);
    private static final Gson gson = new Gson();
    
    // Configuration
    private static final int PORT;
    private static final String DOMAIN;
    private static final String WS_URL;
    private static final String WELCOME_GREETING = 
        "Hi! I am a voice assistant powered by Twilio ConversationRelay. " +
        "This is a simple demo without AI. Ask me something!";
    
    // Store conversation sessions by callSid
    private static final Map<String, ConversationSession> sessions = new ConcurrentHashMap<>();
    
    static {
        // Load environment variables
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        PORT = Integer.parseInt(dotenv.get("PORT", "8080"));
        DOMAIN = dotenv.get("DOMAIN", "localhost:8080");
        WS_URL = String.format("wss://%s/ws", DOMAIN);
        
        logger.info("Loaded configuration:");
        logger.info("  PORT: {}", PORT);
        logger.info("  DOMAIN: {}", DOMAIN);
        logger.info("  WS_URL: {}", WS_URL);
    }
    
    public static void main(String[] args) {
        Javalin app = Javalin.create(config -> {
            config.showJavalinBanner = false;
        }).start(PORT);
        
        // TwiML endpoint - returns ConversationRelay connection XML
        app.get("/twiml", ctx -> {
            String twiml = String.format("""
                <?xml version="1.0" encoding="UTF-8"?>
                <Response>
                  <Connect>
                    <ConversationRelay url="%s" welcomeGreeting="%s" />
                  </Connect>
                </Response>
                """, WS_URL, WELCOME_GREETING);
            
            ctx.contentType("text/xml").result(twiml);
            logger.info("Served TwiML for incoming call");
        });
        
        app.post("/twiml", ctx -> {
            String twiml = String.format("""
                <?xml version="1.0" encoding="UTF-8"?>
                <Response>
                  <Connect>
                    <ConversationRelay url="%s" welcomeGreeting="%s" />
                  </Connect>
                </Response>
                """, WS_URL, WELCOME_GREETING);
            
            ctx.contentType("text/xml").result(twiml);
            logger.info("Served TwiML for incoming call");
        });
        
        // WebSocket endpoint for ConversationRelay
        app.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                logger.info("WebSocket connection established");
            });
            
            ws.onMessage(ctx -> {
                try {
                    String message = ctx.message();
                    JsonObject json = gson.fromJson(message, JsonObject.class);
                    String type = json.get("type").getAsString();
                    
                    switch (type) {
                        case "setup":
                            handleSetup(ctx, json);
                            break;
                        case "prompt":
                            handlePrompt(ctx, json);
                            break;
                        case "interrupt":
                            handleInterrupt(ctx, json);
                            break;
                        default:
                            logger.warn("Unknown message type received: {}", type);
                            break;
                    }
                } catch (Exception e) {
                    logger.error("Error processing WebSocket message", e);
                }
            });
            
            ws.onClose(ctx -> {
                String callSid = ctx.attribute("callSid");
                if (callSid != null) {
                    sessions.remove(callSid);
                    logger.info("WebSocket closed for call: {}", callSid);
                }
            });
            
            ws.onError(ctx -> {
                logger.error("WebSocket error", ctx.error());
            });
        });
        
        // Health check endpoint
        app.get("/", ctx -> ctx.result("Twilio ConversationRelay Demo Server is running!"));
        
        logger.info("Server started on port {} - WebSocket available at {}", PORT, WS_URL);
        logger.info("Configure your Twilio phone number to: https://{}/twiml", DOMAIN);
    }
    
    private static void handleSetup(io.javalin.websocket.WsMessageContext ctx, JsonObject json) {
        String callSid = json.get("callSid").getAsString();
        ctx.attribute("callSid", callSid);
        
        ConversationSession session = new ConversationSession(callSid);
        sessions.put(callSid, session);
        
        logger.info("Setup completed for call: {}", callSid);
    }
    
    private static void handlePrompt(io.javalin.websocket.WsMessageContext ctx, JsonObject json) {
        String callSid = ctx.attribute("callSid");
        String voicePrompt = json.get("voicePrompt").getAsString();
        
        logger.info("Processing prompt for call {}: {}", callSid, voicePrompt);
        
        ConversationSession session = sessions.get(callSid);
        if (session != null) {
            session.addUserMessage(voicePrompt);
            
            // Generate simple response without AI
            String response = generateSimpleResponse(voicePrompt, session);
            session.addAssistantMessage(response);
            
            // Send response back to Twilio
            JsonObject responseJson = new JsonObject();
            responseJson.addProperty("type", "text");
            responseJson.addProperty("token", response);
            responseJson.addProperty("last", true);
            
            ctx.send(gson.toJson(responseJson));
            logger.info("Sent response for call {}: {}", callSid, response);
        } else {
            logger.warn("No session found for call: {}", callSid);
        }
    }
    
    private static void handleInterrupt(io.javalin.websocket.WsMessageContext ctx, JsonObject json) {
        String callSid = ctx.attribute("callSid");
        logger.info("Handling interruption for call: {}", callSid);
        // In a real implementation, you might want to stop any ongoing processing
    }
    
    /**
     * Generate a simple response without AI.
     * This implementation provides basic responses based on keywords.
     */
    private static String generateSimpleResponse(String prompt, ConversationSession session) {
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
            logger.debug("User message #{} for call {}: {}", messageCount, callSid, message);
        }
        
        public void addAssistantMessage(String message) {
            logger.debug("Assistant message #{} for call {}: {}", messageCount, callSid, message);
        }
        
        public int getMessageCount() {
            return messageCount;
        }
    }
}
