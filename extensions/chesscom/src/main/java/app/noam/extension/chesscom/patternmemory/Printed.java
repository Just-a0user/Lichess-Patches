package app.noam.extension.chesscom.patternmemory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the fields of a data class whose names were shortened when the app was built. Such a class still
 * prints its real names, in the order its fields were declared: "Game(id=5, accuracy=null)". Plain Java.
 */
final class Printed {
    private Printed() {}

    /** What an object prints as name and value, in order; empty when it does not print like a data class. */
    static Map<String, String> parts(String text) {
        Map<String, String> parts = new LinkedHashMap<>();
        int open = text.indexOf('(');
        if (open <= 0 || !text.endsWith(")")) return parts;
        int depth = 0, start = open + 1;
        for (int i = open + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean last = i == text.length() - 1;
            if (last || c == ',' && depth == 0 && i + 1 < text.length() && text.charAt(i + 1) == ' ') {
                String part = text.substring(start, i);
                int equals = part.indexOf('=');
                if (equals <= 0 || !part.substring(0, equals).matches("\\w+")) return new LinkedHashMap<>();
                parts.put(part.substring(0, equals), part.substring(equals + 1));
                start = i + 2;
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            }
        }
        return parts;
    }

    /**
     * The fields by the names the object prints. Null unless the count matches and every value a field holds
     * is the one printed for it, so a wrong guess is never used.
     */
    static Map<String, Field> fields(Object object) throws IllegalAccessException {
        Map<String, Field> known = known(object.getClass());
        if (known != null) return known;
        Map<String, String> parts = parts(String.valueOf(object));
        if (parts.isEmpty()) return null;
        List<Field> fields = new ArrayList<>();
        for (Field field : object.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            fields.add(field);
        }
        if (fields.size() < parts.size()) return null;
        Map<String, Field> named = new LinkedHashMap<>();
        for (String name : parts.keySet()) {
            for (Field field : fields) if (field.getName().equals(name)) named.put(name, field);
        }
        if (named.size() == parts.size()) return named;
        // With a field that is not printed the order proves nothing about the empty ones.
        if (fields.size() != parts.size()) return null;
        // Shortened names count up in the order of declaration: a, b, ... z, then two letters.
        Collections.sort(fields, (a, b) -> a.getName().length() != b.getName().length()
            ? Integer.compare(a.getName().length(), b.getName().length()) : rank(a.getName()).compareTo(rank(b.getName())));
        named.clear();
        int at = 0;
        for (Map.Entry<String, String> part : parts.entrySet()) {
            Field field = fields.get(at++);
            if (!String.valueOf(field.get(object)).equals(part.getValue())) return null;
            named.put(part.getKey(), field);
        }
        return named;
    }

    /** The fields of classes the patch has read: "com.a.B:gameId=a,whiteAccuracy=b|..." by class name. */
    private static final Map<String, String> LAYOUTS = new java.util.HashMap<>();
    private static final Map<Class<?>, Map<String, Field>> KNOWN = new java.util.concurrent.ConcurrentHashMap<>();

    static synchronized void layouts(String text) {
        for (String entry : text.split("\\|")) {
            int colon = entry.indexOf(':');
            if (colon > 0) LAYOUTS.put(entry.substring(0, colon), entry.substring(colon + 1));
        }
    }

    private static Map<String, Field> known(Class<?> type) {
        Map<String, Field> fields = KNOWN.get(type);
        if (fields != null) return fields;
        String layout;
        synchronized (Printed.class) {
            layout = LAYOUTS.get(type.getName());
        }
        if (layout == null) return null;
        fields = new LinkedHashMap<>();
        for (String pair : layout.split(",")) {
            int equals = pair.indexOf('=');
            try {
                Field field = type.getDeclaredField(pair.substring(equals + 1));
                field.setAccessible(true);
                fields.put(pair.substring(0, equals), field);
            } catch (NoSuchFieldException e) {
                return null;
            }
        }
        KNOWN.put(type, fields);
        return fields;
    }

    /** Lower case letters come before upper case ones in shortened names. */
    private static String rank(String name) {
        StringBuilder out = new StringBuilder();
        for (char c : name.toCharArray()) out.append(Character.isUpperCase(c) ? (char) (c + 100) : c);
        return out.toString();
    }
}
