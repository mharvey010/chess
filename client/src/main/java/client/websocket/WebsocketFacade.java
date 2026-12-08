package client.websocket;

import chess.ChessMove;
import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.commands.*;
import websocket.messages.*;

import static websocket.commands.UserGameCommand.CommandType.*;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

public class WebsocketFacade extends Endpoint {

    Session session;
    ServerMessageObserver observer;

    public WebsocketFacade(String url, ServerMessageObserver observer) throws Exception {
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.observer = observer;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            this.session.addMessageHandler(String.class, message -> {
                ServerMessage serverMessage = new Gson().fromJson(message, ServerMessage.class);
                switch (serverMessage.getServerMessageType()) {
                    case LOAD_GAME -> {
                        LoadGameMessage loadMessage = new Gson().fromJson(message, LoadGameMessage.class);
                        observer.notify(loadMessage);
                    }
                    case ERROR -> {
                        ErrorMessage errorMessage = new Gson().fromJson(message, ErrorMessage.class);
                        observer.notify(errorMessage);
                    }
                    case NOTIFICATION -> {
                        NotificationMessage notificationMessage = new Gson().fromJson(message, NotificationMessage.class);
                        observer.notify(notificationMessage);
                    }
                }
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new Exception();
        }
    }

    public void connectToGame(String authToken, int gameID) throws Exception {
        UserGameCommand command = new UserGameCommand(CONNECT, authToken, gameID);
        session.getBasicRemote().sendText(new Gson().toJson(command));
    }

    public void resign(String authToken, int gameID) throws Exception {
        UserGameCommand command = new UserGameCommand(RESIGN, authToken, gameID);
        session.getBasicRemote().sendText(new Gson().toJson(command));
    }

    public void leave(String authToken, int gameID) throws Exception {
        UserGameCommand command = new UserGameCommand(LEAVE, authToken, gameID);
        session.getBasicRemote().sendText(new Gson().toJson(command));
    }

    public void makeMove(String authToken, int gameID, ChessMove move) throws Exception {
        MakeMoveCommand command = new MakeMoveCommand(MAKE_MOVE, authToken, gameID, move);
        session.getBasicRemote().sendText(new Gson().toJson(command));
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }
}