package ir.msi.identity.domain;

import java.util.Optional;
import java.util.regex.Pattern;

/** Normalizes user input to E.164, so one phone can only ever be one account. */
public final class PhoneNumber {

    private static final Pattern E164 = Pattern.compile("\\+[1-9][0-9]{7,14}");
    private static final Pattern IRAN_MOBILE = Pattern.compile("\\+989[0-9]{9}");

    private PhoneNumber() {
    }

    /** Only the digits of what was typed, Persian and Arabic ones as ASCII. */
    public static String digitsOnly(String input) {
        StringBuilder out = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (Character.isDigit(c)) {
                out.append((char) ('0' + Character.digit(c, 10)));
            }
        }
        return out.toString();
    }

    public static Optional<String> normalize(String input) {
        if (input == null || input.length() > 32) {
            return Optional.empty();
        }
        StringBuilder digits = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (c == ' ' || c == '-' || c == '(' || c == ')') {
                continue;
            }
            // Maps Persian and Arabic digits to ASCII.
            digits.append(Character.isDigit(c) ? (char) ('0' + Character.digit(c, 10)) : c);
        }
        String value = digits.toString();
        if (value.startsWith("00")) {
            value = "+" + value.substring(2);
        } else if (value.startsWith("09")) {
            value = "+98" + value.substring(1);
        } else if (value.startsWith("9") && value.length() == 10) {
            value = "+98" + value;
        }
        if (!E164.matcher(value).matches()) {
            return Optional.empty();
        }
        if (value.startsWith("+98") && !IRAN_MOBILE.matcher(value).matches()) {
            return Optional.empty();
        }
        return Optional.of(value);
    }
}
