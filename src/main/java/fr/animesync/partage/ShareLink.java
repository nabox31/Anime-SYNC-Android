package fr.animesync.partage;

import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ShareLink {
    private static final Pattern URL = Pattern.compile("(?i)https?://[^\\s<>]+");

    static String single(CharSequence text) {
        if (text == null || text.length() > 16000) return "";
        Matcher urls = URL.matcher(text);
        if (!urls.find()) return "";
        String link = urls.group().replaceFirst("[)\\].,;!]+$", "");
        if (urls.find()) return "";
        return link;
    }

    // Positive for AniList, negative for MyAnimeList. Never follow an untrusted URL.
    static int catalogue(String link) {
        try {
            java.net.URI uri=java.net.URI.create(link);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null ||
                (uri.getPort()!=-1 && uri.getPort()!=443)) return 0;
            String host=uri.getHost().toLowerCase(java.util.Locale.ROOT);
            if (host.startsWith("www.")) host=host.substring(4);
            Matcher path=Pattern.compile("/anime/([1-9][0-9]{0,8})(?:/.*)?").matcher(uri.getRawPath());
            if (!path.matches()) return 0;
            int id=Integer.parseInt(path.group(1));
            return "anilist.co".equals(host)?id:"myanimelist.net".equals(host)?-id:0;
        } catch (IllegalArgumentException ex) { return 0; }
    }

    static String extract(CharSequence text) {
        String link=single(text);
        return resolve(link, 0) != null || resolve(link, 1) != null ? link : "";
    }

    static Episode resolve(String link, int number) {
        return Episode.resolve(link, "", number == 0 ? Collections.emptySet() : Collections.singleton(number));
    }
}
