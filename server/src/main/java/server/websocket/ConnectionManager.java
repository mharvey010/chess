package server.websocket;

import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;

public class ConnectionManager {
    public final ConcurrentHashMap<Integer, HashSet<Connection>> connections = new ConcurrentHashMap<>();

    public void add(String authToken, Integer gameID, Session session) {
        Connection connection = new Connection(session, authToken);
        connections.computeIfAbsent(gameID, k -> new HashSet<>()).add(connection);
    }

    public void remove(String authToken, Integer gameID, Session session) {
        var playerConnections = connections.get(gameID);
        if (playerConnections != null) {
            playerConnections.removeIf(conn -> conn.authToken().equals(authToken));
        }
        if (session.isOpen()) {
            session.close();
        }
    }

    public void broadcast(String excludeAuthToken, Integer gameID, ServerMessage message) throws IOException {
        var playerConnections = connections.get(gameID);
        for (var connection : playerConnections) {
            if (connection.isOpen()) {
                if (!connection.authToken().equals(excludeAuthToken)) {
                    connection.send(new Gson().toJson(message));
                }
            }
        }
    }

    public void sendToClient(Session session, ServerMessage message) throws IOException {
        if (session.isOpen()) {
            session.getRemote().sendString(new Gson().toJson(message));
        }
    }
}
