package client.websocket;

import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.messages.*;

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

    //Endpoint requires this method, but you don't have to do anything
    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }
}