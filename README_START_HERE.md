# Cine Cinema — n8n Lesson 3.1 starter

Copy `chatbot/` into the **root** of the Cinema repository (`cinema-app-cinema-side/`).

```bash
cd ~/Desktop/"Cine Cinema"/cinema-app-cinema-side
# After extracting this archive into the project root:
cd chatbot
docker compose config
docker compose up -d
docker compose ps
```

Read `chatbot/docs/si/01_DOCKER_SETUP_SI.md` before running.

**What this package does:** starts **n8n only**, with persistent storage and editor bound to localhost. It does not add or modify any Cinema/Fan REST, Kafka, gRPC, PostgreSQL, or React code, and does not yet implement an intelligent chatbot.

**Important:** Running a Docker container and exposing a webhook are different things. Do not expose the editor to the LAN or Internet without separate authentication/TLS/routing design. A future Spring Boot gateway will invoke n8n webhooks and enforce user permissions.
