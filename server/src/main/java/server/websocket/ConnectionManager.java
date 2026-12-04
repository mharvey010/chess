package server.websocket;

import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;

public class ConnectionManager {
    public final ConcurrentHashMap<Integer, HashSet<Session>> connections = new ConcurrentHashMap<>();

    public void add(Integer gameID, Session session) {
        connections.computeIfAbsent(gameID, k -> new HashSet<>()).add(session);
    }

    public void remove(Integer gameID, Session session) {
        var playerConnections = connections.get(gameID);
        if (playerConnections != null) {
            playerConnections.removeIf(conn -> conn.equals(session));
        }
    }

    public void broadcast(Integer gameID, Session excludeSession, ServerMessage message) throws IOException {
        var playerConnections = connections.get(gameID);
        for (var session : playerConnections) {
            if (session.isOpen()) {
                if (!session.equals(excludeSession)) {
                    session.getRemote().sendString(new Gson().toJson(message));
                }
            }
        }
    }

    public void sendToClient(Integer gameID, Session clientSession, ServerMessage message) throws IOException {
        var playerConnections = connections.get(gameID);
        for (var session : playerConnections) {
            if (session.isOpen()) {
                if (!session.equals(clientSession)) {
                    session.getRemote().sendString(new Gson().toJson(message));
                    break;
                }
            }
        }
    }
}
