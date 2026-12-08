package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.InvalidMoveException;
import dataaccess.*;
import model.*;
import static chess.ChessGame.TeamColor.*;
import static model.GameStatus.*;
import server.websocket.ConnectionManager;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import org.eclipse.jetty.websocket.api.Session;

import javax.swing.*;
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
        if (auth == null) {
            throw new Exception("Error: Unauthorized");
        }
        String username = auth.username();
        GameData gameData = gameDAO.getGame(gameID);
        if (gameData == null) {
            throw new Exception("Error: Game not found");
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
        LoadGameMessage loadNotification = new LoadGameMessage(gameData);
        connections.sendToClient(session, loadNotification);
        connections.broadcast(authToken, gameID, notification);
    }

    public void leaveGame(String authToken, int gameID, Session session) throws Exception {
        connections.remove(authToken, gameID, session);
        GameData game = gameDAO.getGame(gameID);
        AuthData auth = authDAO.getAuth(authToken);
        if (game.gameStatus().equals(ACTIVE)) {
            if (auth.username().equals(game.blackUsername())) {
                GameData updatedGame = new GameData(
                        gameID, game.whiteUsername(), null, game.gameName(), game.game(), game.gameStatus());
                gameDAO.updateGame(gameID, updatedGame);
            } else if (auth.username().equals(game.whiteUsername())) {
                GameData updatedGame = new GameData(
                        gameID, null, game.blackUsername(), game.gameName(), game.game(), game.gameStatus());
                gameDAO.updateGame(gameID, updatedGame);
            }
        }
        String message = String.format("%s left the game.", auth.username());
        NotificationMessage notification = new NotificationMessage(message);
        connections.broadcast(null, gameID, notification);
    }

    public void resign(String authToken, int gameID) throws Exception {
        GameData game = gameDAO.getGame(gameID);
        AuthData auth = authDAO.getAuth(authToken);
        String user = auth.username();
        assertIsPlayer(user, game);
        assertGameOver(game);
        GameData updatedGame = new GameData(
                gameID, game.whiteUsername(), game.blackUsername(), game.gameName(), game.game(), GAME_OVER);
        gameDAO.updateGame(gameID, updatedGame);
        String message = String.format("%s resigned from the game.", auth.username());
        NotificationMessage notification = new NotificationMessage(message);
        connections.broadcast(null, gameID, notification);
    }

    public void makeMove(String authToken, int gameID, ChessMove move) throws Exception {
        GameData gameData = gameDAO.getGame(gameID);
        ChessGame game = gameData.game();
        AuthData auth = authDAO.getAuth(authToken);
        if (auth == null) {
            throw new Exception("Error: Unauthorized");
        }
        String user = auth.username();
        assertGameOver(gameData);
        assertIsPlayer(user, gameData);
        ChessPiece piece = game.getBoard().getPiece(move.getStartPosition());
        if (piece == null) {
            throw new Exception("Error: No piece to move at that spot.");
        }
//        ChessGame.TeamColor color = Objects.equals(user, gameData.whiteUsername()) ? WHITE : BLACK;
//        if (piece.getTeamColor() != color) {
//            throw new Exception("Error: Cannot make move. Not your piece.");
//        }
        String authorizedPlayer = (piece.getTeamColor() == ChessGame.TeamColor.WHITE)
                ? gameData.whiteUsername()
                : gameData.blackUsername();

// 3. Verify the requester is that person
        if (!user.equals(authorizedPlayer)) {
            throw new Exception("Error: You are not authorized to move this piece.");
        }
        try {
            game.makeMove(move);
        } catch (InvalidMoveException e) {
            throw new Exception("Error: Not your turn");
        }
        connections.broadcast(null, gameID, new LoadGameMessage(gameData));
        String message = String.format("%s moved from.", user);
        connections.broadcast(authToken, gameID, new NotificationMessage(message));

        GameData updatedGame = new GameData(gameID, gameData.whiteUsername(), gameData.blackUsername(),
                gameData.gameName(), game, gameData.gameStatus());
        GameData finishedGame = new GameData(gameID, gameData.whiteUsername(), gameData.blackUsername(),
                gameData.gameName(), game, GAME_OVER);
        if (game.isInCheckmate(game.getTeamTurn())) {
            updatedGame = finishedGame;
            String notification = String.format("%s is in Checkmate. Game Over!", user);
            connections.broadcast(null, gameID, new NotificationMessage(notification));
        } else if (game.isInStalemate(game.getTeamTurn())) {
            updatedGame = finishedGame;
            String notification = String.format("%s is in Stalemate. Game Over!", user);
            connections.broadcast(null, gameID, new NotificationMessage(notification));
        } else if (game.isInCheck(game.getTeamTurn())) {
            String notification = String.format("%s is in Check!", user);
            connections.broadcast(null, gameID, new NotificationMessage(notification));
        }
        gameDAO.updateGame(gameID, updatedGame);

    }

    private boolean isBadJoinRequest(JoinGameRequest request) throws Exception {
        return request.playerColor() == null ||
                request.gameID() == null ||
                gameDAO.getGame(request.gameID()) == null || !(
                Objects.equals(request.playerColor(), "WHITE") ||
                Objects.equals(request.playerColor(), "BLACK"));
    }

    private void assertIsPlayer(String user, GameData game) throws Exception {
        if (!user.equals(game.whiteUsername()) && !user.equals(game.blackUsername())) {
            throw new Exception("Error: Invalid command. You are not a player.");
        }
    }

    private void assertGameOver(GameData game) throws Exception {
        if (game.gameStatus().equals(GAME_OVER)) {
            throw new Exception("Error: Invalid command. Game already over.");
        }
    }
}
