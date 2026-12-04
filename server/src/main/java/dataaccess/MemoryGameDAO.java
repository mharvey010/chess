package dataaccess;

import model.GameData;
import model.GameStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;

public class MemoryGameDAO implements GameDAO {
    private int nextID = 1;
    private final HashMap<Integer, GameData> games = new HashMap<>();

    public int createGame(String gameName) throws DataAccessException {
        int gameID = nextID++;
        GameData newGame = new GameData(
                gameID, null, null, gameName, new chess.ChessGame(), GameStatus.ACTIVE);
        games.put(gameID, newGame);
        return gameID;
    }

    public GameData getGame(int gameID) throws DataAccessException {
        return games.get(gameID);
    }

    public void updateGame(int gameID, GameData newGame) throws DataAccessException {
        games.put(gameID, newGame);
    }

    public Collection<GameData> listGames() throws DataAccessException {
        return new ArrayList<>(games.values());
    }

    public void clear() throws DataAccessException {
        games.clear();
    }
}
