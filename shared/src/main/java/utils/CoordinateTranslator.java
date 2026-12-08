package utils;

import chess.*;

public class CoordinateTranslator {
    public static String toNotation(ChessPosition position) {
        int row = position.getRow();
        int col = position.getColumn();
        char colChar = (char) ('a' + col - 1);
        return "" + colChar + row;
    }

    public static void assertValidNotation(String notation) throws Exception {
        if (!notation.matches("[a-h][1-8]")) {
            throw new Exception("Invalid position '" + notation + "'. Please enter a position A1 - H8");
        }
    }

    public static ChessMove fromNotation(String start, String end, String promoteString) {
        int col = start.charAt(0) - 'a' + 1;
        int row = Character.getNumericValue(start.charAt(1));
        int endCol = end.charAt(0) - 'a' + 1;
        int endRow = Character.getNumericValue(end.charAt(1));
        if (promoteString == null) {
            return new ChessMove(new ChessPosition(row, col), new ChessPosition(endRow, endCol), null);
        }
        ChessPiece.PieceType promotion;
        switch (promoteString) {
            case "queen" -> promotion = ChessPiece.PieceType.QUEEN;
            case "rook" -> promotion = ChessPiece.PieceType.ROOK;
            case "bishop" -> promotion = ChessPiece.PieceType.BISHOP;
            case "knight" -> promotion = ChessPiece.PieceType.KNIGHT;
            default -> promotion = null;
        };
        return new ChessMove(new ChessPosition(row, col), new ChessPosition(endRow, endCol), promotion);
    }
}
