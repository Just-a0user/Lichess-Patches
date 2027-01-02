/*
 * Copyright 2026 PrathxmOp
 * https://github.com/PrathxmOp/Prathxm-Patches
 *
 * Ported into Noam's chess.com patches (GPL-3.0).
 */

package app.noam.extension.chesscom.gamereview;

import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.patternmemory.ReviewCoach;

/** Entry points the Game Review patch's bytecode hooks call into. */
public final class GameReviewExtension {
    private static final String TAG = "GameReviewExtension";

    private GameReviewExtension() {}

    /**
     * Game Review entry point: the repository receives a ComputerAnalysisConfiguration whose
     * PGN is replayed through the local engine.
     *
     * @param flowClass the app's (obfuscated) coroutine Flow interface, supplied by the patch
     */
    public static Object getLocalAnalysisFlowForConfig(Class<?> flowClass, Object config) {
        return LocalAnalysisFlow.createFlow(flowClass, pgn(config), gameLink(config));
    }

    /** Every game the review screen asks for, chess.com's own reviews too, so the coach knows which one is open. */
    public static void noteReview(Object config) {
        try {
            CoachBridge.requested(pgn(config), gameLink(config));
            ReviewCoach.reviewStarts();
        } catch (Throwable t) {
            Log.e(TAG, "noteReview failed", t);
        }
    }

    private static String pgn(Object config) {
        String pgn = null;
        if (config instanceof String) {
            pgn = (String) config;
        } else if (config != null) {
            try {
                Object v = config.getClass().getMethod("getPgn").invoke(config);
                if (v instanceof String) pgn = (String) v;
            } catch (Throwable ignored) {}
        }
        return pgn;
    }

    /**
     * The game's address, when the configuration carries one: the review list links back to it.
     * The PGN's own Link header is tried as well, further on. Null when neither has it.
     */
    private static String gameLink(Object config) {
        if (config == null || config instanceof String) return null;
        for (Method method : config.getClass().getMethods()) {
            if (method.getParameterTypes().length != 0 || method.getReturnType() != String.class) continue;
            String name = method.getName().toLowerCase(java.util.Locale.ROOT);
            if (!name.contains("url") && !name.contains("link")) continue;
            try {
                Object value = method.invoke(config);
                if (value instanceof String) {
                    String text = (String) value;
                    if (text.startsWith("http") && text.contains("chess.com")) return text;
                }
            } catch (Throwable ignored) {
                // A getter that needs something this fork cannot give it: try the next one.
            }
        }
        return numberedLink(config);
    }

    private static final Pattern GAME_NUMBER = Pattern.compile("(?<![\\w-])\\d{6,}(?![\\w-])");

    private static final Pattern DAILY = Pattern.compile("(?i)daily(?!\\w*=false)");

    /** The address made from the game's number, for a configuration that only carries that. */
    static String numberedLink(Object config) {
        for (Field field : config.getClass().getDeclaredFields()) {
            String name = (field.getName() + " " + field.getType().getSimpleName()).toLowerCase(java.util.Locale.ROOT);
            if (!name.contains("game") || !name.contains("id") || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            try {
                field.setAccessible(true);
                String text = String.valueOf(field.get(config));
                Matcher number = GAME_NUMBER.matcher(text);
                if (!number.find()) continue;
                // "DailyGame(id=..." or "type=DAILY", but not "isDaily=false".
                boolean daily = DAILY.matcher(text).find();
                return "https://www.chess.com/game/" + (daily ? "daily/" : "live/") + number.group();
            } catch (Throwable ignored) {
                // Not readable: the next one.
            }
        }
        return null;
    }

    public static Object getFullGameAnalysisPermissions() {
        try {
            return AppTypes.fullPermissions();
        } catch (Throwable t) {
            Log.e(TAG, "getFullGameAnalysisPermissions failed", t);
            return null;
        }
    }

    /** CEE experiment: the review repository the review screen built, for its CEE engine. */
    public static void noteCeeRepository(Object repository) {
        try {
            CeeProbe.noteRepository(repository);
        } catch (Throwable t) {
            Log.e(TAG, "noteCeeRepository failed", t);
        }
    }

    /** CEE experiment: the coach text id, locale and asset JSON the app loads. */
    public static void noteCoachAssets(String textId, String locale, String json) {
        try {
            CeeProbe.noteCoachAssets(textId, locale, json);
        } catch (Throwable t) {
            Log.e(TAG, "noteCoachAssets failed", t);
        }
    }

    /** CEE experiment: a coach request the app sends (it carries the text asset). */
    public static void noteCoachRequest(Object request) {
        try {
            CeeProbe.noteCoachRequest(request);
        } catch (Throwable t) {
            Log.e(TAG, "noteCoachRequest failed", t);
        }
    }

    public static boolean getAnalysisPermission(boolean defaultValue, String permissionName) {
        return GameReview.localPermissions() || defaultValue;
    }

    /**
     * The navigation view model's "is signed in" check: a signed-out user may still open Game
     * Review when a reviewer on this phone or on the user's computer is available.
     */
    public static boolean allowGuestReview(boolean signedIn) {
        GameReview.noteSignedIn(signedIn);
        return signedIn || GameReview.localReview();
    }

    /**
     * Whether a review item should fall back to a neutral "book" entry instead of the locally
     * synthesised one, because the app's own move converter cannot replay the suggested move
     * (chess.com's converter assumes server data with certain guarantees our local review
     * cannot always meet exactly). A review from chess.com's servers always keeps its own items.
     */
    public static boolean shouldUseDummyMove(Object positionObj, Object positionAndMoveObj) {
        if (!GameReview.local()) return false;
        if (positionObj == null) return true;
        try {
            Object playedMove = getPlayedMove(positionObj);
            if (playedMove == null) return true;

            Object suggestedMove = getSuggestedMove(positionObj);
            if (suggestedMove != null) {
                String moveStr = getSuggestedMoveString(suggestedMove);
                if (moveStr != null) {
                    Object position = getPositionFromPositionAndMove(positionAndMoveObj);
                    if (position != null) {
                        Object convertedMove = convertMove(position, moveStr);
                        if (convertedMove == null) {
                            Log.d(TAG, "Suggested move conversion failed for " + moveStr + "; using the dummy move");
                            return true;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "shouldUseDummyMove failed, falling back to the dummy move", t);
            return true;
        }
        return false;
    }

    /**
     * Builds the neutral review item that replaces an un-renderable one: the played move marked
     * as a book move with a 0.00 score and no continuation. Constructed reflectively from the
     * result type's constructor, filling parameters by type.
     *
     * @param resultClass     the review item pair type supplied by the patch
     * @param positionAndMove the history entry for this ply
     */
    public static Object buildDummyMoveResult(Class<?> resultClass, Object positionAndMove) {
        try {
            Constructor<?> pairCtor = AppTypes.primaryCtor(resultClass);
            if (pairCtor == null || pairCtor.getParameterTypes().length == 0) return null;
            Class<?> moveInfoClass = pairCtor.getParameterTypes()[0];
            Constructor<?> infoCtor = AppTypes.primaryCtor(moveInfoClass);
            if (infoCtor == null) return null;

            Class<?> classificationClass = Class.forName("com.chess.compengine.AnalysisMoveClassification");
            Class<?> scoreClass = Class.forName("com.chess.entities.Score");
            Class<?> colorClass = Class.forName("com.chess.entities.Color");

            Object position = null;
            for (Method method : positionAndMove.getClass().getMethods()) {
                if (method.getParameterTypes().length != 0 || method.getReturnType().isPrimitive()) continue;
                if (method.getName().equals("e") || position == null && hasSide(method.getReturnType())) {
                    Object value = method.invoke(positionAndMove);
                    if (value != null && hasSide(value.getClass())) position = value;
                }
            }
            if (position == null) return null;
            Object side = position.getClass().getMethod("getSideToMove").invoke(position);
            Object companion = scoreClass.getField("Companion").get(null);
            Object score = companion.getClass()
                .getMethod("from", float.class, Integer.class, colorClass)
                .invoke(companion, 0f, null, side);
            Object book = null;
            for (Object c : classificationClass.getEnumConstants()) {
                if ("BOOK".equals(((Enum<?>) c).name())) { book = c; break; }
            }

            Class<?>[] p = infoCtor.getParameterTypes();
            Object[] args = new Object[p.length];
            boolean historyUsed = false;
            for (int i = 0; i < p.length; i++) {
                if (p[i] != Object.class && p[i].isInstance(positionAndMove) && !historyUsed) { args[i] = positionAndMove; historyUsed = true; }
                else if (p[i] == classificationClass) args[i] = book;
                else if (p[i] == scoreClass) args[i] = score;
                else args[i] = AppTypes.defaultFor(p[i]);
            }
            Object info = infoCtor.newInstance(args);

            Object[] pairArgs = new Object[pairCtor.getParameterTypes().length];
            pairArgs[0] = info;
            for (int i = 1; i < pairArgs.length; i++) pairArgs[i] = AppTypes.defaultFor(pairCtor.getParameterTypes()[i]);
            return pairCtor.newInstance(pairArgs);
        } catch (Throwable t) {
            Log.e(TAG, "buildDummyMoveResult failed", t);
            return null;
        }
    }

    private static boolean hasSide(Class<?> type) {
        try {
            type.getMethod("getSideToMove");
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static Object getPlayedMove(Object positionObj) {
        try {
            Class<?> pmClass = positionObj.getClass().getClassLoader().loadClass(positionObj.getClass().getName() + "$PlayedMove");
            for (Field f : positionObj.getClass().getDeclaredFields()) {
                if (f.getType().equals(pmClass)) {
                    f.setAccessible(true);
                    return f.get(positionObj);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to get playedMove via reflection", t);
        }
        return null;
    }

    private static Object getSuggestedMove(Object positionObj) {
        try {
            Class<?> smClass = positionObj.getClass().getClassLoader().loadClass(positionObj.getClass().getName() + "$SuggestedMove");
            for (Field f : positionObj.getClass().getDeclaredFields()) {
                if (f.getType().equals(smClass)) {
                    f.setAccessible(true);
                    return f.get(positionObj);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to get suggestedMove via reflection", t);
        }
        return null;
    }

    private static String getSuggestedMoveString(Object suggestedMoveObj) {
        try {
            for (Field f : suggestedMoveObj.getClass().getDeclaredFields()) {
                if (f.getType().equals(String.class)) {
                    f.setAccessible(true);
                    return (String) f.get(suggestedMoveObj);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to get the suggested move string", t);
        }
        return null;
    }

    private static Object getPositionFromPositionAndMove(Object pmObj) {
        if (pmObj == null) return null;
        try {
            Class<?> dClass = Class.forName("com.chess.chessboard.variants.d");
            for (Field f : pmObj.getClass().getDeclaredFields()) {
                if (dClass.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return f.get(pmObj);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to get the position from PositionAndMove", t);
        }
        return null;
    }

    private static Object convertMove(Object position, String moveStr) {
        try {
            Method convertMethod;
            try {
                convertMethod = Class.forName("com.chess.chessboard.compengine.MoveConverterKt")
                    .getMethod("d", Class.forName("com.chess.chessboard.variants.d"), String.class, boolean.class);
            } catch (ReflectiveOperationException e) {
                // Renamed in this build: nothing is known against the move, so it is not replaced.
                return moveStr;
            }
            return convertMethod.invoke(null, position, moveStr, true);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to convert move", t);
            return null;
        }
    }
}
