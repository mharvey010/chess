package server;

import com.google.gson.Gson;
import dataaccess.sql.SQLAuthDAO;
import dataaccess.sql.SQLGameDAO;
import dataaccess.sql.SQLUserDAO;
import io.javalin.*;
import io.javalin.http.Context;
import dataaccess.*;
import model.*;
import server.websocket.ConnectionManager;
import server.websocket.WebsocketHandler;
import service.*;

import java.util.Collection;
import java.util.Map;

public class Server {

    private final Javalin javalin;
    private final UserDAO userDAO = new SQLUserDAO();
    private final GameDAO gameDAO = new SQLGameDAO();
    private final AuthDAO authDAO = new SQLAuthDAO();
    private final ClearService clearService = new ClearService(userDAO, gameDAO, authDAO);
    private final UserService userService = new UserService(userDAO, authDAO);
    private final GameService gameService;
    private final Gson gson = new Gson();
    private final WebsocketHandler websocketHandler;
    private final ConnectionManager connections;

    public Server() {
        connections = new ConnectionManager();
        gameService = new GameService(gameDAO, authDAO, connections);
        websocketHandler = new WebsocketHandler(connections, gameService);
        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        // Register your endpoints and exception handlers here.
        javalin.delete("/db", this::clearApplication);
        javalin.post("/user", this::register);
        javalin.post("/session", this::login);
        javalin.delete("/session", this::logout);
        javalin.get("/game", this::listGames);
        javalin.post("/game", this::createGame);
        javalin.put("/game", this::joinGame);
        javalin.ws("/ws", ws -> {
            ws.onConnect(websocketHandler);
            ws.onMessage(websocketHandler);
            ws.onClose(websocketHandler);
        });


        javalin.exception(BadRequestException.class, (_, ctx) ->
                ctx.status(400).json(gson.toJson(Map.of("message", "Error: bad request"))));
        javalin.exception(AlreadyTakenException.class, (_, ctx) ->
                ctx.status(403).json(gson.toJson(Map.of("message", "Error: already taken"))));
        javalin.exception(UnauthorizedException.class, (_, ctx) ->
                ctx.status(401).json(gson.toJson(Map.of("message", "Error: unauthorized"))));
        javalin.exception(DataAccessException.class, (e, ctx) ->
                ctx.status(500).json(gson.toJson(Map.of("message", "Error: " + e.getMessage()))));
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }

    private void register(Context ctx) throws Exception {
        AuthData result = userService.register(gson.fromJson(ctx.body(), UserData.class));
        ctx.result(gson.toJson(result));
    }

    private void login(Context ctx) throws Exception {
        AuthData result = userService.login(gson.fromJson(ctx.body(), UserData.class));
        ctx.result(gson.toJson(result));
    }

    private void logout(Context ctx) throws Exception {
        userService.logout(ctx.header("authorization"));
        ctx.json("{}");
    }

    private void listGames(Context ctx) throws Exception {
        Collection<GameData> games = gameService.listGames(ctx.header("authorization"));
        ctx.result(gson.toJson(Map.of("games", games)));
    }

    private void createGame(Context ctx) throws Exception {
        CreateGameRequest gameName = gson.fromJson(ctx.body(), CreateGameRequest.class);
        int result = gameService.createGame(ctx.header("authorization"), gameName);
        ctx.result(gson.toJson(Map.of("gameID", result)));
    }

    private void joinGame(Context ctx) throws Exception {
        JoinGameRequest joinGameRequest = gson.fromJson(ctx.body(), JoinGameRequest.class);
        gameService.joinGame(ctx.header("authorization"), joinGameRequest);
        ctx.json("{}");
    }

    private void clearApplication(Context ctx) throws Exception {
            clearService.clear();
            ctx.json("{}");
    }
}
