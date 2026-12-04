package server.websocket;

import com.google.gson.Gson;
import service.GameService;
import websocket.commands.UserGameCommand;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.*;

public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

    private final ConnectionManager connections;
    private final GameService service;

    public WebsocketHandler(ConnectionManager connections, GameService service) {
        this.connections = connections;
        this.service = service;
    }

    @Override
    public void handleConnect(WsConnectContext ctx) {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(WsMessageContext ctx) throws Exception {
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        switch (command.getCommandType()) {
            case CONNECT -> service.connect(command.getAuthToken(), command.getGameID(), ctx.session);
//            case CONNECT -> connect(command.getGameID(), ctx.session);
//            case MAKE_MOVE -> ;
//            case LEAVE -> ;
//            case RESIGN -> ;
        }
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
    }

//    private void connect(Integer gameID, Session session) {
//        connections.add(gameID, session);
//        // create server message
//        // broadcast the message to the websocket sessions
//    }
}