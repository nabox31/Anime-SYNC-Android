package fr.animesync.partage;

import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ShareLink {
    private static final Pattern URL = Pattern.compile("(?i)https?://[^\\s<>]+");

    static String extract(CharSequence text) {
        if (text == null || text.length() > 16000) return "";
        Matcher urls = URL.matcher(text);
        if (!urls.find()) return "";
        String link = urls.group().replaceFirst("[)\\].,;!]+$", "");
        if (urls.find()) return "";
        return resolve(link, 0) != null || resolve(link, 1) != null ? link : "";
    }

    static Episode resolve(String link, int number) {
        return Episode.resolve(link, "", number == 0 ? Collections.emptySet() : Collections.singleton(number));
    }
}
