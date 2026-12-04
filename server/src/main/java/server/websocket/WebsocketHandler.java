package server.websocket;

import chess.ChessMove;
import com.google.gson.Gson;
import service.GameService;
import websocket.commands.*;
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
        try {
            UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
            switch (command.getCommandType()) {
                case CONNECT -> service.connect(command.getAuthToken(), command.getGameID(), ctx.session);
                case MAKE_MOVE -> {
                    MakeMoveCommand moveCommand = new Gson().fromJson(ctx.message(), MakeMoveCommand.class);
                    ChessMove move = moveCommand.getMove();
                    service.makeMove(moveCommand.getAuthToken(), moveCommand.getGameID(), move, ctx.session);
                }
                case LEAVE -> service.leaveGame(command.getAuthToken(), command.getGameID(), ctx.session);
                case RESIGN -> service.resign(command.getAuthToken(), command.getGameID());
            }
        } catch (Exception e) {
            connections.sendToClient(ctx.session, new ErrorMessage(e.getMessage()));
        }
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");

    }
}