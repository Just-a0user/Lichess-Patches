package app.morphe.extension.chess.coach

// TODO: PGN -> SAN list -> FEN per ply -> UCI "position fen / go depth N"
// -> parse "score cp/mate" -> convert to White's view -> CPL per mover
// -> classification. Run libstockfish.so from nativeLibraryDir, on a background thread.
object StockfishAnalyzer
