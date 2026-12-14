package vn.cuong.doiloa;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only exact local commands. The recognizer's text never becomes a shell argument. */
final class VoiceCommands {
    static final int NONE = -1;
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern MARK = Pattern.compile("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]");
    private static final Pattern END = Pattern.compile("[.!?…。,]+$");
    private static final Pattern PREFIX = Pattern.compile(
            "^(?:đổi|doi|chuyển|chuyen)(?: (?:sang|qua|về|ve|ra))? ");
    private VoiceCommands() {}

    static boolean unfinished(CharSequence text) {
        if (text==null || text.length()>56) return false;
        String clean=SPACE.matcher(MARK.matcher(text).replaceAll("")).replaceAll(" ").trim();
        return clean.endsWith("…") || clean.endsWith("...");
    }

    static int parse(CharSequence text) {
        if (text == null || text.length() == 0 || text.length() > 56) return NONE;
        String phrase = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        phrase = MARK.matcher(phrase).replaceAll("");
        phrase = SPACE.matcher(phrase).replaceAll(" ").trim();
        phrase = END.matcher(phrase).replaceFirst("").trim();
        if (phrase.equals("đổi loa") || phrase.equals("doi loa")) return Protocol.TOGGLE;
        switch (PREFIX.matcher(phrase).replaceFirst("")) {
            case "loa ngoài": case "loa ngoai": return Protocol.OPTICAL;
            case "loa tv": case "loa t.v": case "loa t. v": case "loa t v": case "loa tivi": case "loa ti vi":
            case "loa ti-vi": case "loa ti‑vi": return Protocol.TV;
            default: return NONE;
        }
    }
}
