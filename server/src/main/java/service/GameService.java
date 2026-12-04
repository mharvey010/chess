package service;

import dataaccess.*;
import model.*;
import static model.GameStatus.*;
import server.websocket.ConnectionManager;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import org.eclipse.jetty.websocket.api.Session;

import java.util.Collection;
import java.util.Objects;

public class GameService {
    private final GameDAO gameDAO;
    private final AuthDAO authDAO;
    private final ConnectionManager connections;

    public GameService(GameDAO gameDAO, AuthDAO authDAO, ConnectionManager connections) {
        this.gameDAO = gameDAO;
        this.authDAO = authDAO;
        this.connections = connections;
    }

    public Collection<GameData> listGames(String token) throws Exception {
        if (authDAO.getAuth(token) == null) {
            throw new UnauthorizedException();
        }
        return gameDAO.listGames();
    }

    public int createGame(String token, CreateGameRequest request) throws Exception {
        if (authDAO.getAuth(token) == null) {
            throw new UnauthorizedException();
        }
        if (request.gameName() == null) {
            throw new BadRequestException();
        }
        return gameDAO.createGame(request.gameName());
    }

    public void joinGame(String token, JoinGameRequest request) throws Exception {
        if (authDAO.getAuth(token) == null) {
            throw new UnauthorizedException();
        }
        if (isBadJoinRequest(request)) {
            throw new BadRequestException();
        }
        GameData game = gameDAO.getGame(request.gameID());
        if (game.gameStatus() == GAME_OVER) {
            throw new BadRequestException();
        }
        String user = authDAO.getAuth(token).username();
        if (request.playerColor().equals("WHITE")) {
            if (game.whiteUsername() != null) {
                throw new AlreadyTakenException();
            }
            GameData newGame = new GameData(
                    request.gameID(), user, game.blackUsername(), game.gameName(), game.game(), ACTIVE);
            gameDAO.updateGame(request.gameID(), newGame);
        } else if (request.playerColor().equals("BLACK")) {
            if (game.blackUsername() != null) {
                throw new AlreadyTakenException();
            }
            GameData newGame = new GameData(
                    request.gameID(), game.whiteUsername(), user, game.gameName(), game.game(), ACTIVE);
            gameDAO.updateGame(request.gameID(), newGame);
        }
    }

    public void connect(String authToken, int gameID, Session session) throws Exception {
        AuthData auth = authDAO.getAuth(authToken);
        String username = auth.username();
        GameData gameData = gameDAO.getGame(gameID);
        if (gameData == null) {
            throw new BadRequestException();
        }
        connections.add(authToken, gameID, session);
        String message;
        if (username.equals(gameData.whiteUsername())) {
            message = String.format("%s joined the game as White", username);
        } else if (username.equals(gameData.blackUsername())) {
            message = String.format("%s joined the game as Black", username);
        } else {
            message = String.format("%s joined the game as an observer", username);
        }
        NotificationMessage notification = new NotificationMessage(message);
        LoadGameMessage loadNotification = new LoadGameMessage(gameData.game());
        connections.sendToClient(session, loadNotification);
        connections.broadcast(authToken, gameID, notification);
    }

    private boolean isBadJoinRequest(JoinGameRequest request) throws Exception {
        return request.playerColor() == null ||
                request.gameID() == null ||
                gameDAO.getGame(request.gameID()) == null || !(
                Objects.equals(request.playerColor(), "WHITE") ||
                Objects.equals(request.playerColor(), "BLACK"));
    }
}
