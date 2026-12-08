package client;

import client.websocket.ServerMessageObserver;
import model.*;
import chess.*;

import static chess.ChessGame.TeamColor.*;

import client.ChessClient.UserStatus;
import websocket.messages.*;

import java.util.Collection;
import java.util.Arrays;
import java.util.Objects;
import java.util.Scanner;

import static ui.EscapeSequences.*;
import static model.EvalResponse.ResultType.*;

public class REPL implements ServerMessageObserver {
    private final ChessClient client;

    public REPL(ChessClient client) {
        this.client = client;
    }

    public void run() {
        System.out.println("Chess Game :)");
        System.out.print(client.help().data());

        Scanner scanner = new Scanner(System.in);
        EvalResponse result = new EvalResponse(SUCCESS, "");
        while (result.type() != QUIT) {
            printPrompt();
            String line = scanner.nextLine();
            try {
                String[] tokens = line.toLowerCase().split(" ");
                String cmd = tokens[0];
                String[] params = Arrays.copyOfRange(tokens, 1, tokens.length);
                if (validCommand(cmd, params)) {
                    if (cmd.equals("resign")) {
                        System.out.print("\n" + RESET_TEXT_COLOR + RESET_BG_COLOR + "Are you sure? [Y|N] >>> ");
                        String response = scanner.nextLine();
                        if (!response.equalsIgnoreCase("y")) {
                            continue;
                        }
                    }
                    if (cmd.equals("redraw")) {
                        printBoard(client.getCurrGame(), null);
                        continue;
                    }
                    if (cmd.equals("highlight")) {
                        int col = params[0].charAt(0) - 'a' + 1;
                        int row = Character.getNumericValue(params[0].charAt(1));
                        GameData gameData = client.getCurrGame();
                        printBoard(gameData, gameData.game().validMoves(new ChessPosition(row, col)));
                        continue;
                    }
                    result = client.eval(new Command(cmd, params));
//                    System.out.print(result.data());
                    handleResponse(result);
                    Thread.sleep(100);
                } else {
                    System.out.println("Command or arguments invalid. Please enter a valid command.\n");
                }
            } catch (Throwable e) {
                var msg = e.toString();
                System.out.print(msg);
            }
        }
        System.out.println();
    }

    private void printPrompt() {
        String loginStatus;
        switch (client.getUserStatus()){
            case UserStatus.LOGGED_IN -> loginStatus = SET_TEXT_COLOR_BLUE + "[LOGGED IN] ";
            case UserStatus.LOGGED_OUT -> loginStatus = SET_TEXT_COLOR_YELLOW + "[LOGGED OUT] ";
            default -> loginStatus = SET_TEXT_COLOR_BLUE + "[IN-GAME] ";
        }
        System.out.print("\n" + loginStatus + RESET_TEXT_COLOR + RESET_BG_COLOR + ">>> ");
    }

    private void handleResponse(EvalResponse response) {
        switch (response.type()) {
            case ERROR -> System.out.println(SET_TEXT_COLOR_RED + response.data());
            case SUCCESS -> System.out.println(SET_TEXT_COLOR_GREEN + response.data());
            case GAMES_LIST -> printGamesList((Collection<GameData>) response.data());
        }
    }

    private void printGamesList(Collection<GameData> games) {
        if (games.isEmpty()) {
            System.out.println("No games");
        }
        System.out.println();
        for (GameData game : games) {
            int id = game.gameID();
            String name = game.gameName();
            String white = game.whiteUsername() == null ? "EMPTY" : game.whiteUsername();
            String black = game.blackUsername() == null ? "EMPTY" : game.blackUsername();
            System.out.printf("   %d - %s | WHITE PLAYER: %s | BLACK PLAYER: %s\n", id, name, white, black);
        }
    }

    private void printBoard(GameData gameInfo, Collection<ChessMove> validMoves) {
        ChessGame game = gameInfo.game();
        ChessBoard board = game.getBoard();

        boolean isWhite = !Objects.equals(client.getUserStatus(), ChessClient.UserStatus.BLACK);

        System.out.println();
        printHeader(isWhite);
        for (int i = 0; i < 8; i++) {
            int row = isWhite ? (7 - i) : i;
            System.out.print(SET_BG_COLOR_DARK_GREY + SET_TEXT_COLOR_BLACK);
            System.out.print(" " + (row + 1) + " "); // Left border: rank #

            for (int j = 0; j < 8; j++) {
                int col = isWhite ? j : (7 - j);
                ChessPosition pos = new ChessPosition(row + 1, col + 1);
                ChessPiece piece = board.getPiece(pos);
                String pieceColor;
                String pieceType = " ";
                if (piece != null) {
                    pieceColor = piece.getTeamColor() == WHITE ? SET_TEXT_COLOR_RED : SET_TEXT_COLOR_BLUE;
                    pieceType = pieceString(piece.getPieceType());
                    System.out.print(pieceColor);
                }
                String squareColor;
                if (validMoves != null && isMoveInList(pos, validMoves)) {
                    squareColor = SET_BG_COLOR_YELLOW;
                } else {
                    squareColor = (row + col) % 2 == 1 ? SET_BG_COLOR_LIGHT_GREY : SET_BG_COLOR_BLACK;
                }
                System.out.print(squareColor);
                System.out.print(" " + pieceType + " ");
            }
            System.out.print(SET_BG_COLOR_DARK_GREY + SET_TEXT_COLOR_BLACK);
            System.out.print(" " + (row + 1) + " ");
            System.out.println(RESET_BG_COLOR);
        }
        printHeader(isWhite);
        System.out.print(RESET_TEXT_COLOR);
    }

    private boolean isMoveInList(ChessPosition pos, Collection<ChessMove> moves) {
        for (ChessMove move : moves) {
            if (move.getEndPosition().equals(pos)) {
                return true;
            }
        }
        return false;
    }

    private void printHeader(boolean isWhite) {
        System.out.print(SET_BG_COLOR_DARK_GREY + SET_TEXT_COLOR_BLACK);
        System.out.print("   ");
        for (int i = 0; i < 8; i++) {
            if (isWhite) {
                System.out.print(" " + (char) ('a' + i) + " ");
            } else {
                System.out.print(" " + (char) ('h' - i) + " ");
            }
        }
        System.out.print("   ");
        System.out.println(RESET_BG_COLOR);
    }

    @Override
    public void notify(ServerMessage message) {
        System.out.println();
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadGame = (LoadGameMessage) message;
                client.setCurrGame(loadGame.getGame());
                printBoard(loadGame.getGame(), null);
            }
            case ERROR -> {
                ErrorMessage error = (ErrorMessage) message;
                System.out.println(error.getErrorMessage());
                printPrompt();
            }
            case NOTIFICATION -> {
                NotificationMessage notification = (NotificationMessage) message;
                System.out.println(notification.getMessage());
                printPrompt();
            }
        }
    }

    private String pieceString(ChessPiece.PieceType type) {
        return switch (type) {
            case KING -> "K";
            case QUEEN -> "Q";
            case BISHOP -> "B";
            case KNIGHT -> "N";
            case ROOK -> "R";
            case PAWN -> "P";
        };
    }

    private boolean validCommand(String cmd, String... params) {
        return switch (cmd) {
            case "help", "quit", "logout", "list", "redraw", "leave", "resign" -> params.length == 0;
            case "login" -> params.length == 2;
            case "register" -> params.length == 3;
            case "move" -> params.length == 2 || params.length == 3;
            case "create", "highlight" -> params.length == 1;
            case "join" -> params.length == 2 && isInteger(params[0]);
            case "observe" -> params.length == 1 && isInteger(params[0]);
            default -> false;
        };
    }

    private boolean isInteger(String s) {
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
