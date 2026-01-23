#!/bin/bash

# Twilio ConversationRelay Demo - Run Script

echo "=========================================="
echo "Twilio ConversationRelay Demo"
echo "=========================================="
echo ""

# Check if .env exists
if [ ! -f .env ]; then
    echo "⚠️  Warning: .env file not found!"
    echo "Creating .env from .env.example..."
    cp .env.example .env
    echo ""
    echo "📝 Please edit .env and set your DOMAIN before running again."
    echo "   For Codespaces, use: <codespace-name>-8080.app.github.dev"
    echo ""
    exit 1
fi

# Check if target directory exists (project is built)
if [ ! -d "target" ]; then
    echo "📦 Building project for the first time..."
    mvn clean package
    if [ $? -ne 0 ]; then
        echo ""
        echo "❌ Build failed! Please check the error messages above."
        exit 1
    fi
    echo ""
fi

echo "🚀 Starting Twilio ConversationRelay server..."
echo ""

# Run the application
java -jar target/conversation-relay-demo-1.0.0.jar
