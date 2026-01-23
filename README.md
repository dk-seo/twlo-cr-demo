# twlo-cr-demo
Twilio ConversationRelay Demo

## Twilio ConversationRelay Demo (Java 17+ / Spring Boot)

This is a simple demo application for [Twilio ConversationRelay](https://www.twilio.com/docs/voice/conversationrelay) using Spring Boot 3.2+ and Maven. Unlike other demos that use OpenAI, this implementation provides simple, built-in responses to demonstrate how ConversationRelay works without requiring external AI services.

**Note**: This project uses Spring Boot 3.2.1 and requires Java 17+ (works with Java 21).

## Features

- 🎯 Simple ConversationRelay implementation with Spring Boot 3.2+
- 🚀 Uses Maven for dependency management
- 📡 Spring WebSocket support for real-time conversation
- 🔧 No OpenAI or external AI required - uses simple keyword-based responses
- 🌐 Supports GitHub Codespaces as a webhook server (no ngrok needed!)
- 💬 Handles setup, prompt, and interrupt message types
- ⚡ Minimal dependencies - only Spring Boot Web and WebSocket starters

## Prerequisites

To use this application, you will need:

- **Java 17+**: Download from [Oracle](https://www.oracle.com/java/technologies/downloads/) or [OpenJDK](https://jdk.java.net/) (Java 17, 21, or newer)
- **Maven 3.6+**: Download from [Apache Maven](https://maven.apache.org/download.cgi)
- **A Twilio Account**: Sign up for a free trial [here](https://www.twilio.com/try-twilio)
- **A Twilio Number with Voice Capabilities**: [Instructions to purchase a number](https://help.twilio.com/articles/223135247-How-to-Search-for-and-Buy-a-Twilio-Phone-Number-from-Console)

## Setup

### Option 1: Using GitHub Codespaces (Recommended)

GitHub Codespaces provides a cloud-based development environment with a public URL, eliminating the need for ngrok.

1. **Create a Codespace**: Click the "Code" button on this repository and select "Create codespace on main"

2. **Get Your Codespace URL**: 
   - In the Codespaces terminal, run: `echo $CODESPACE_NAME`
   - Your public URL will be: `https://<codespace-name>-8080.app.github.dev`
   - Or check the "Ports" tab in VS Code and copy the forwarded address

3. **Configure Environment Variables**:
   
   Spring Boot reads configuration from environment variables or `application.properties`.
   
   Set environment variables:
   ```bash
   export DOMAIN="<your-codespace-name>-8080.app.github.dev"
   export PORT=8080  # optional, defaults to 8080
   ```
   
   Or create a `.env` file (not used by Spring Boot directly, but can be loaded externally):
   ```
   DOMAIN=<your-codespace-name>-8080.app.github.dev
   PORT=8080
   ```

4. **Make Sure Port 8080 is Public**:
   - Go to the "Ports" tab in VS Code
   - Right-click port 8080 and select "Port Visibility" → "Public"

### Option 2: Using ngrok (Alternative)

If you prefer to run locally with ngrok:

1. **Run ngrok**:
   ```bash
   ngrok http 8080
   ```

2. **Configure Environment Variables**:
   ```bash
   cp .env.example .env
   ```
   Edit `.env` and set:
   ```
   DOMAIN="your-ngrok-subdomain.ngrok.app"
   ```

### Configure Twilio Phone Number

1. Go to the [Twilio Console](https://console.twilio.com/us1/develop/phone-numbers/manage/incoming)
2. Select your phone number with voice capabilities
3. Under "Voice Configuration" → "A call comes in":
   - Set to **Webhook**
   - Enter your URL: `https://<your-domain>/twiml`
   - For Codespaces: `https://<codespace-name>-8080.app.github.dev/twiml`
   - For ngrok: `https://<ngrok-subdomain>.ngrok.app/twiml`
4. Click **Save**

## Building and Running

### Build the project

```bash
mvn clean package
```

This creates an executable JAR file in the `target/` directory.

### Run the server

Using the run script (easiest):

```bash
./run.sh
```

Or run directly with Java:

```bash
java -jar target/conversation-relay-demo-1.0.0.jar
```

Or use Maven directly:

```bash
mvn exec:java -Dexec.mainClass="com.twilio.demo.ConversationRelayServer"
```

You should see output similar to:

```
[main] INFO com.twilio.demo.ConversationRelayServer - Loaded configuration:
[main] INFO com.twilio.demo.ConversationRelayServer -   PORT: 8080
[main] INFO com.twilio.demo.ConversationRelayServer -   DOMAIN: your-domain.app.github.dev
[main] INFO com.twilio.demo.ConversationRelayServer -   WS_URL: wss://your-domain.app.github.dev/ws
[main] INFO com.twilio.demo.ConversationRelayServer - Server started on port 8080
```

## Testing the Application

1. **Health Check**: Visit `https://<your-domain>/` in a browser to verify the server is running

2. **TwiML Endpoint**: Visit `https://<your-domain>/twiml` to see the ConversationRelay XML response

3. **Make a Call**: Call your Twilio phone number and start talking!

   The assistant will:
   - Greet you with the welcome message
   - Respond to basic keywords (hello, help, weather, time, etc.)
   - Echo back other messages with a friendly response

## How It Works

### ConversationRelay Message Types

The application handles three message types from Twilio:

1. **setup**: Initializes a new conversation session when a call connects
   ```json
   {
     "type": "setup",
     "callSid": "CA..."
   }
   ```

2. **prompt**: Contains the user's spoken message transcribed to text
   ```json
   {
     "type": "prompt",
     "voicePrompt": "Hello, how are you?"
   }
   ```

3. **interrupt**: Indicates the user started speaking while the assistant was talking
   ```json
   {
     "type": "interrupt"
   }
   ```

### Response Format

To send a response back to the caller, the application sends a JSON message:

```json
{
  "type": "text",
  "token": "Your response text here",
  "last": true
}
```

Setting `"last": true` indicates this is the final part of the response (no streaming).

## Architecture

```
┌──────────────┐         ┌──────────────┐         ┌──────────────────┐
│  Twilio      │  HTTP   │   /twiml     │         │  Spring Boot     │
│  Phone Call  ├────────>│   Endpoint   │         │  Server          │
│              │         └──────────────┘         │  (Port 8080)     │
└──────────────┘                                  │                  │
                                                  │  - Spring Web    │
┌──────────────┐         ┌──────────────┐         │  - WebSocket     │
│  Twilio      │   WSS   │   /ws        │         │  - Simple AI     │
│  Media       │<───────>│   WebSocket  │<────────┤                  │
│  Stream      │         └──────────────┘         └──────────────────┘
└──────────────┘
```

## Project Structure

```
.
├── pom.xml                                    # Maven configuration (Spring Boot)
├── src/
│   └── main/
│       ├── java/
│       │   └── com/twilio/demo/
│       │       └── ConversationRelayServer.java  # Spring Boot application
│       └── resources/
│           └── application.properties         # Spring Boot configuration
├── .env.example                               # Example environment variables
├── .gitignore                                 # Git ignore patterns
└── README.md                                  # This file
```

## Customization

You can customize the application by modifying `ConversationRelayServer.java`:

- **Welcome Greeting**: Change the `WELCOME_GREETING` constant
- **Response Logic**: Modify the `generateSimpleResponse()` method to add your own logic
- **Session Tracking**: Extend the `ConversationSession` class to store conversation history

## Troubleshooting

### Port 8080 is already in use
Change the port in your `.env` file:
```
PORT=3000
```

### WebSocket connection fails
- Ensure your Codespace port is set to Public visibility
- Verify the DOMAIN in `.env` matches your Codespace URL
- Check that you're using `wss://` (not `ws://`) in the WebSocket URL

### Twilio webhook fails
- Verify the TwiML endpoint URL is correct in Twilio Console
- Check server logs for any errors
- Test the `/twiml` endpoint directly in a browser

## References

- [Twilio ConversationRelay Documentation](https://www.twilio.com/docs/voice/conversationrelay)
- [Reference Implementation (Node.js)](https://github.com/robinske/cr-demo)
- [GitHub Codespaces Documentation](https://docs.github.com/en/codespaces)

## License

This is a demo application. Feel free to use and modify as needed.

