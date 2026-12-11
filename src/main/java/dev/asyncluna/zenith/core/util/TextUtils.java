package dev.asyncluna.zenith.core.util;

import lombok.NoArgsConstructor;

/** Small string helpers replacing the previous commons-lang3/commons-text dependency. */
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class TextUtils {

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static String capitalize(String value) {
        if (value == null || value.isEmpty()) return value;
        char first = value.charAt(0);
        char titled = Character.toTitleCase(first);
        return first == titled ? value : titled + value.substring(1);
    }

    public static String capitalizeFully(String value) {
        if (value == null || value.isEmpty()) return value;
        StringBuilder result = new StringBuilder(value.length());
        boolean capitalizeNext = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isWhitespace(c)) {
                result.append(c);
                capitalizeNext = true;
            } else if (capitalizeNext) {
                result.append(Character.toTitleCase(c));
                capitalizeNext = false;
            } else {
                result.append(Character.toLowerCase(c));
            }
        }
        return result.toString();
    }
}
