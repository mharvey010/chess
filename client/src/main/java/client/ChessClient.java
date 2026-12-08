package client;

import chess.ChessMove;
import client.websocket.ServerMessageObserver;
import client.websocket.WebsocketFacade;
import model.*;
import websocket.messages.*;
import static utils.CoordinateTranslator.*;

import java.util.Collection;
import static model.EvalResponse.ResultType.*;

public class ChessClient {

    private final String serverURL;
    private final ServerFacade server;
    private WebsocketFacade ws;
    private ServerMessageObserver observer;
    private String authToken = null;
    private String username = null;
    private GameData currGame;
    private UserStatus userStatus = UserStatus.LOGGED_OUT;

    public ChessClient(ServerFacade facade, String url) {
        server = facade;
        serverURL = url;
    }

    public void setObserver(ServerMessageObserver observer) {
        this.observer = observer;
    }

    public enum UserStatus {
        LOGGED_OUT,
        LOGGED_IN,
        WHITE,
        BLACK,
        OBSERVER
    }

    public EvalResponse eval(Command command) {
        try {
            return switch (command.cmd()) {
                case "register" -> register(command.params());
                case "login" -> login(command.params());
                case "create" -> createGame(command.params());
                case "list" -> listGames();
                case "join" -> joinGame(command.params());
                case "observe" -> observe(command.params());
                case "move" -> makeMove(command.params());
                case "logout" -> logout();
                case "resign" -> resign();
                case "leave" -> leave();
                case "quit" -> new EvalResponse(QUIT, "quit");
                case "help" -> help();
                default -> new EvalResponse(ERROR, "Unknown command. Please enter a valid command.");
            };
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse register(String... params) {
        try {
            UserData user = new UserData(params[0], params[1], params[2]);
            AuthData auth = server.register(user);
            authToken = auth.authToken();
            username = auth.username();
            userStatus = UserStatus.LOGGED_IN;
            return new EvalResponse(SUCCESS, String.format("You registered as %s.", username));
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse login(String... params) {
        try {
            UserData user = new UserData(params[0], params[1], null);
            AuthData auth = server.login(user);
            authToken = auth.authToken();
            username = auth.username();
            userStatus = UserStatus.LOGGED_IN;
            return new EvalResponse(SUCCESS, String.format("You are logged in as %s.", username));
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse logout() throws Exception {
        assertLoggedIn();
        try {
            server.logout(authToken);
            authToken = null;
            username = null;
            userStatus = UserStatus.LOGGED_OUT;
            return new EvalResponse(SUCCESS, "Logging out...");
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse createGame(String... params) throws Exception {
        assertLoggedIn();
        try {
            int gameID = server.createGame(authToken, new CreateGameRequest(params[0]));
            return new EvalResponse(SUCCESS, String.format("The game %s has been created with ID - %d.", params[0], gameID));
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse joinGame(String... params) throws Exception {
        assertLoggedIn();
        try {
            ws = new WebsocketFacade(serverURL, observer);
            int gameID = Integer.parseInt(params[0]);
            server.joinGame(authToken, new JoinGameRequest(params[1].toUpperCase(), gameID));
            String teamColor = params[1].toUpperCase();
            userStatus = teamColor.equals("WHITE") ? UserStatus.WHITE : UserStatus.BLACK;
            ws.connectToGame(authToken, gameID);
            currGame = getGame(gameID);
            return new EvalResponse(BOARD, null);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse observe(String... params) throws Exception {
        assertLoggedIn();
        try {
            ws = new WebsocketFacade(serverURL, observer);
            int gameID = Integer.parseInt(params[0]);
            ws.connectToGame(authToken, gameID);
            currGame = getGame(gameID);
            userStatus = UserStatus.OBSERVER;
            return new EvalResponse(BOARD, null);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse listGames() throws Exception {
        assertLoggedIn();
        try {
            Collection<GameData> games = server.listGames(authToken);
            return new EvalResponse(GAMES_LIST, games);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse resign() throws Exception {
        assertInGame();
        try {
            ws.resign(authToken, currGame.gameID());
//            currGame = getGame(currGame.gameID());
            return new EvalResponse(BOARD, null);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse leave() throws Exception {
        assertInGame();
        try {
            ws.leave(authToken, currGame.gameID());
            userStatus = UserStatus.LOGGED_IN;
//            currGame = getGame(currGame.gameID());
            return new EvalResponse(BOARD, null);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private EvalResponse makeMove(String... params) throws Exception {
        assertInGame();
        try {
            assertValidNotation(params[0]);
            assertValidNotation(params[1]);
            ChessMove move;
            if (params.length < 3) {
                move = fromNotation(params[0], params[1], null);
            } else {
                move = fromNotation(params[0], params[1], params[2]);
            }
            ws.makeMove(authToken, currGame.gameID(), move);
//            currGame = getGame(currGame.gameID());
            return new EvalResponse(BOARD, null);
        } catch (Exception ex) {
            return new EvalResponse(ERROR, ex.getMessage());
        }
    }

    private GameData getGame(int id) throws Exception {
        for (GameData game : server.listGames(authToken)) {
            if (game.gameID() == id) {
                return game;
            }
        }
        throw new Exception("Game not found");
    }

    public EvalResponse help() {
        return switch (userStatus) {
            case LOGGED_OUT -> new EvalResponse(SUCCESS, """
                    
                    - register <USERNAME> <PASSWORD> <EMAIL>
                    - login <USERNAME> <PASSWORD>
                    - quit
                    - help
                    """);
            case LOGGED_IN -> new EvalResponse(SUCCESS, """
                    
                    - create <NAME>
                    - list
                    - join <ID> [WHITE|BLACK]
                    - observe <ID>
                    - logout
                    - quit
                    - help
                    """);
            case WHITE, BLACK -> new EvalResponse(SUCCESS, """
                    
                    - redraw (redraws the chess board)
                    - leave (leaves the current game)
                    - move <piece position> <position to move to> <promotion piece (only if allowed)>
                    - resign (!!you will forfeit and end the game!!)
                    - highlight <position of piece> (highlights all legal moves for desired piece)
                    - help
                    """);
            case OBSERVER -> new EvalResponse(SUCCESS, """
                    
                    - redraw (redraws the chess board)
                    - highlight <position of piece> (highlights all legal moves for desired piece)
                    - leave (leaves the current game)
                    - help
                    """);
        };
    }

    private void assertLoggedIn() throws Exception {
        if (userStatus == UserStatus.LOGGED_OUT) {
            throw new Exception("You need to sign in");
        }
    }

    private void assertInGame() throws Exception {
        if (userStatus == UserStatus.LOGGED_OUT || userStatus == UserStatus.LOGGED_IN) {
            throw new Exception("You need to be in game");
        }
    }

    public String getAuthToken() {
        return authToken;
    }

    public String getUsername() {
        return username;
    }

    public UserStatus getUserStatus() {
        return userStatus;
    }

    public GameData getCurrGame() {
        return currGame;
    }

    public void setCurrGame(GameData game) {
        currGame = game;
    }
}
