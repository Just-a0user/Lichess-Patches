#!/usr/bin/env python3
"""Prints the values RulesCheck and ReviewCheck compare with, worked out by python-chess instead of by our code.

    pip install chess && python3 tools/chess_oracle.py

Both sides play the same games: from each start position, move (seed >> 8) % n of the n legal moves in
alphabetical order, with the seed stepped like rand(). Only needed again when the checks themselves change.
"""
import math
import zlib

import chess

STARTS = [
    chess.STARTING_FEN,
    "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
    "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
    "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
    "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
    "7k/8/8/Q6Q/8/8/8/Q5K1 w - - 0 1",
    "4k3/1P6/8/2N1N3/8/2N1N3/6p1/4K3 b - - 3 40",
    "8/8/8/K2pP2q/8/8/8/7k w - d6 0 1",
    "r3k2r/8/8/8/1b6/8/8/R3K2R w KQkq - 0 1",
    "8/8/1k6/8/8/5bn1/1p6/K7 b - - 0 1",
]


class Rand:
    def __init__(self, seed):
        self.seed = seed

    def next(self, n):
        self.seed = (self.seed * 1103515245 + 12345) & 0x7FFFFFFF
        return (self.seed >> 8) % n


def moves(board):
    return sorted(m.uci() for m in board.legal_moves)


def walk(start, seed, plies):
    board, rand, out = chess.Board(start), Rand(seed), []
    while len(out) < plies:
        legal = moves(board)
        if not legal:
            break
        move = legal[rand.next(len(legal))]
        out.append(move)
        board.push_uci(move)
    return out


def crc(lines):
    return "%08x" % zlib.crc32("\n".join(lines).encode())


def text(board, line):
    """The numbered moves; chess.com writes "1...e5" where python-chess writes "1... e5"."""
    return board.variation_san(line).replace("... ", "...")


def ending(board):
    """Mate, stalemate, or no material left to mate with."""
    return (("#" if board.is_checkmate() else "") + ("=" if board.is_stalemate() else "")
            + ("0" if board.is_insufficient_material() else ""))


def rules():
    games, trees = [], []
    for at, start in enumerate(STARTS):
        for seed in range(3):
            board = chess.Board(start)
            played = [chess.Move.from_uci(m) for m in walk(start, 100 * at + seed, 160)]
            games.append(text(board, played))
            for move in played:
                board.push(move)
                games.append(board.board_fen() + ending(board))
        board = chess.Board(start)
        for first in moves(board):
            board.push_uci(first)
            for second in moves(board) or [None]:
                line = [chess.Move.from_uci(m) for m in (first, second) if m]
                trees.append(text(chess.Board(start), line))
            board.pop()
    return crc(games), crc(trees)


VALUE = {chess.PAWN: 1, chess.KNIGHT: 3, chess.BISHOP: 3, chess.ROOK: 5, chess.QUEEN: 9, chess.KING: 0}


def fen_order(square):
    return square ^ 56


def exchange(board, square, white):
    """What a side wins by starting captures on a square, each side taking with its cheapest piece."""
    victim = board.piece_at(square)
    if victim is None:
        return 0
    takers = sorted(board.attackers(white, square), key=lambda s: (VALUE[board.piece_type_at(s)], fen_order(s)))
    if board.attackers(not white, square):
        takers = [s for s in takers if board.piece_type_at(s) != chess.KING]
    if not takers:
        return 0
    after = board.copy(stack=False)
    after.set_piece_at(square, after.remove_piece_at(takers[0]))
    return max(0, VALUE[victim.piece_type] - exchange(after, square, not white))


def offered(board, owner):
    return {s for s, p in board.piece_map().items()
            if p.color == owner and p.piece_type != chess.PAWN and exchange(board, s, not owner) >= 2}


def sacrifice(board, move):
    mover = board.turn
    if board.is_en_passant(move):
        gained = 1
    elif board.is_castling(move):
        gained = 0
    else:
        gained = VALUE.get(board.piece_type_at(move.to_square), 0)
    before = offered(board, mover)
    after = board.copy(stack=False)
    after.push(move)
    value = lambda s: VALUE[after.piece_type_at(s)]
    if after.is_check():
        to = move.to_square
        return value(to) - gained >= 2 and exchange(after, to, not mover) >= 2
    return any(s not in before and value(s) - gained >= 2 for s in offered(after, mover))


def reachable(board):
    """What a piece of the side to move can do when the safety of its king is left open."""
    out = set()
    for move in board.generate_pseudo_legal_moves():
        if not board.is_castling(move):
            out.add(move.uci()[:4])
    home = chess.E1 if board.turn else chess.E8
    if board.piece_at(home) == chess.Piece(chess.KING, board.turn):
        if board.has_kingside_castling_rights(board.turn) and not any(board.piece_at(home + d) for d in (1, 2)):
            out.add(chess.Move(home, home + 2).uci())
        if board.has_queenside_castling_rights(board.turn) and not any(board.piece_at(home - d) for d in (1, 2, 3)):
            out.add(chess.Move(home, home - 2).uci())
    return "".join(sorted(out))


# scalachess, core/src/main/scala/Divider.scala
def region(y, white, black):
    table = {
        (1, 0): 1 + (8 - y), (2, 0): 2 + (y - 2) if y > 2 else 0, (3, 0): 3 + (y - 1) if y > 1 else 0,
        (4, 0): 3 + (y - 1) if y > 1 else 0, (0, 1): 1 + y, (1, 1): 5 + abs(4 - y), (2, 1): 4 + (y - 1),
        (3, 1): 5 + (y - 1), (0, 2): 2 + (6 - y) if y < 6 else 0, (1, 2): 4 + (7 - y), (2, 2): 7,
        (0, 3): 3 + (7 - y) if y < 7 else 0, (1, 3): 5 + (7 - y), (0, 4): 3 + (7 - y) if y < 7 else 0,
    }
    return table.get((white, black), 0)


def mixedness(board):
    total = 0
    for y in range(7):
        for x in range(7):
            block = [board.color_at(chess.square(x + dx, y + dy)) for dx in (0, 1) for dy in (0, 1)]
            total += region(y + 1, block.count(True), block.count(False))
    return total


def pieces(board):
    return sum(p.piece_type not in (chess.PAWN, chess.KING) for p in board.piece_map().values())


def sparse(board):
    white = sum(board.color_at(chess.square(f, 0)) is True for f in range(8))
    black = sum(board.color_at(chess.square(f, 7)) is False for f in range(8))
    return white < 4 or black < 4


def division(boards):
    middle = next((i for i, b in enumerate(boards) if pieces(b) <= 10 or sparse(b) or mixedness(b) > 150), -1)
    end = -1 if middle < 0 else next((i for i, b in enumerate(boards) if pieces(b) <= 6), -1)
    return (-1 if 0 <= end <= middle else middle), end


def review():
    lines = []
    for at, start in enumerate(STARTS):
        for seed in range(2):
            board = chess.Board(start)
            boards = [board.copy(stack=False)]
            for ply, uci in enumerate(walk(start, 500 + 100 * at + seed, 90)):
                move = chess.Move.from_uci(uci)
                attacked = "".join("1" if board.is_attacked_by(side, s ^ 56) else "0"
                                   for side in (True, False) for s in range(64))
                lines.append("%s %s %d" % (reachable(board) if ply % 8 == 0 else "", attacked, sacrifice(board, move)))
                board.push(move)
                boards.append(board.copy(stack=False))
            lines.append("%d %d" % division(boards))
            lines.append(" ".join("%d" % division([b])[0] for b in boards))
    # The mix of pawns that makes a middlegame, between two full back ranks.
    rand, bits = Rand(11), []
    for _ in range(600):
        board, white, black = chess.Board(), rand.next(45), rand.next(45)
        for square in range(8, 56):
            dice = rand.next(100)
            color = True if dice < white else False if dice < white + black else None
            board.set_piece_at(square, None if color is None else chess.Piece(chess.PAWN, color))
        bits.append("%d" % (division([board])[0] + 1))
    lines.append("".join(bits))
    return crc(lines)


# lila, modules/tree Advice.scala and modules/analyse AccuracyPercent.scala
SCORES = [0.0, 0.15, 0.5, -0.5, 1.0, -1.25, 2.5, -3.0, 6.0, -7.5, 9.5, -9.5, 12.0, -14.0, 97.0, -96.0]


def chances(cp):
    return 2 / (1 + math.exp(-0.00368208 * cp)) - 1


def win(score):
    cp = math.copysign(1000, score) if abs(score) >= 50 else max(-1000, min(1000, score * 100))
    return 50 + 50 * chances(cp)


def judged(before, after, white):
    sign = 1 if white else -1
    b, a = before * sign, after * sign
    if abs(b) < 50 and abs(a) < 50:
        drop = chances(b * 100) - chances(a * 100)
        return "blunder" if drop >= .3 else "mistake" if drop >= .2 else "inaccuracy" if drop >= .1 else "null"
    if abs(b) < 50 and a <= -50:
        return "inaccuracy" if b * 100 < -999 else "mistake" if b * 100 < -700 else "blunder"
    if b >= 50 and a < 50:
        left = a * 100 if abs(a) < 50 else 0
        return "inaccuracy" if left > 999 else "mistake" if left > 700 else "blunder"
    return "null"


def move_accuracy(before, after):
    if after >= before:
        return 100
    raw = 103.1668100711649 * math.exp(-0.04354415386753951 * (before - after)) - 3.166924740191411
    return max(0, min(100, raw + 1))


def accuracies(before, after, white_starts):
    evals = [before] + after
    window = max(2, min(8, len(after) // 10))
    spans = [evals[:window]] * (min(window, len(evals)) - 2)
    spans += [evals[i:i + window] for i in range(max(1, len(evals) - window + 1))]
    sides = {True: [], False: []}
    for i, span in enumerate(spans[:len(after)]):
        mean = sum(span) / len(span)
        weight = max(.5, min(12, math.sqrt(sum((v - mean) ** 2 for v in span) / len(span))))
        white = (i % 2 == 0) == white_starts
        pair = (evals[i], evals[i + 1]) if white else (evals[i + 1], evals[i])
        sides[white].append((move_accuracy(*pair), weight))
    out = {}
    for side, scored in sides.items():
        if not scored:
            continue
        weighted = sum(a * w for a, w in scored) / sum(w for _, w in scored)
        harmonic = len(scored) / sum(1 / max(1, a) for a, _ in scored)
        out[side] = (weighted + harmonic) / 2
    return out


def tenth(value):
    return "%d" % math.floor(value * 10 + .5)


def numbers():
    lines = []
    for before in SCORES:
        for after in SCORES:
            for white in (True, False):
                lines.append("%s %s" % (judged(before, after, white), tenth(win(after))))
    rand = Rand(7)
    # Quiet games as well as wild ones: in the wild ones every move counts the same.
    for plies, wild in ((p, w) for w in (len(SCORES), 6) for p in (1, 2, 3, 9, 24, 40, 77, 120)):
        for white_starts in (True, False):
            wins = [win(SCORES[rand.next(wild)]) for _ in range(plies)]
            sides = accuracies(win(.15), wins, white_starts)
            lines.append("%s %s" % (tenth(sides.get(True, 100)), tenth(sides.get(False, 100))))
            for middle, end in ((-1, -1), (0, -1), (12, -1), (12, 30), (-1, 8), (plies, -1), (20, 21)):
                if middle < 0:
                    continue
                shown = []
                for phase in range(3):
                    inside = [k for k in range(plies) if (0 if k + 1 < middle else 2 if 0 <= end <= k + 1 else 1) == phase]
                    if not inside:
                        continue
                    first = inside[0]
                    part = accuracies(wins[first - 1] if first else win(.15), wins[first:inside[-1] + 1],
                                      (first % 2 == 0) == white_starts)
                    if len(part) == 2:
                        shown.append("%d:%s/%s" % (phase, tenth(part[True]), tenth(part[False])))
                lines.append(" ".join(shown))
    return crc(lines)


if __name__ == "__main__":
    print("RulesCheck games %s, first two moves %s" % rules())
    print("ReviewCheck boards", review())
    print("ReviewCheck numbers", numbers())
