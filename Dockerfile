FROM openjdk:21-slim
WORKDIR /app
COPY . /app
RUN javac ChatWebSocketServer.java WebSocketClientHandler.java
EXPOSE 8080
CMD ["java", "ChatWebSocketServer"]
