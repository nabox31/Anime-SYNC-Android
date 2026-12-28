package fr.animesync.partage;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Episode {
    final String title;
    final int season, number;

    Episode(String title, int season, int number) {
        this.title = title;
        this.season = season;
        this.number = number;
    }

    String key() {
        return title.toLowerCase(Locale.ROOT) + "/" + season + "/" + number;
    }

    private static final Pattern SAMA = Pattern.compile("/catalogue/([a-z0-9-]+)/saison([1-9][0-9]{0,2})/(?:vf|vostfr)/?");
    private static final Pattern TITLE = Pattern.compile("(?iu)^(.+?) - Saison ([1-9][0-9]{0,2}) [|] Anime-Sama(?: .*)?$");
    private static final Pattern VOIR = Pattern.compile("/anime/([a-z0-9-]+)/([a-z0-9-]+)/?");
    private static final Pattern NUMBER = Pattern.compile("(?:episode-|ep-)?([0-9]{1,4})(?:-(?:vf|vostfr))?");
    private static final Pattern SEASON = Pattern.compile("(.+?)-(?:saison|season)-([1-9][0-9]{0,2})");
    private static final Pattern LABEL = Pattern.compile("(?iu)^\\s*[eé]pisode\\s+(\\d{1,4})\\s*$");

    static void collect(Set<Integer> values, String label) {
        Matcher m = LABEL.matcher(label);
        if (m.matches()) {
            int value = Integer.parseInt(m.group(1));
            if (value > 0) values.add(value);
        }
    }

    static Episode resolve(String address, String webTitle, Set<Integer> selected) {
        try {
            URI url = URI.create(address.contains("://") ? address : "https://" + address);
            if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null ||
                    url.getUserInfo() != null || (url.getPort() != -1 && url.getPort() != 443)) return null;
            String host = url.getHost().toLowerCase(Locale.ROOT);
            String path = url.getRawPath();
            if (VoiranimePage.domain(host)) {
                VoiranimePage.Route route=VoiranimePage.route(url.toString());
                if (route==null || (!selected.isEmpty() && (selected.size()!=1 ||
                    !selected.contains(route.episode.number))))return null;
                return route.episode;
            }
            if (host.matches("(?:www\\.)?anime-sama\\.(?:tv|to)")) {
                if (selected.size() != 1) return null;
                boolean compact = path.isEmpty() || path.equals("/");
                Matcher m = compact ? TITLE.matcher(webTitle) : SAMA.matcher(path);
                if (!m.matches()) return null;
                return new Episode(compact ? m.group(1) : m.group(1).replace('-', ' '),
                        Integer.parseInt(m.group(2)), selected.iterator().next());
            }
            if (!host.matches("(?:(?:www|v[0-9]+)\\.)?(?:voiranime\\.(?:com|tv|to)|voir-anime\\.to)")) return null;
            Matcher parts = VOIR.matcher(path);
            if (!parts.matches()) return null;
            String slug = parts.group(1).replaceFirst("-(vf|vostfr)$", "");
            String prefix = parts.group(2).startsWith(parts.group(1) + "-") ? parts.group(1) : slug;
            if (!parts.group(2).startsWith(prefix + "-")) return null;
            Matcher ep = NUMBER.matcher(parts.group(2).substring(prefix.length() + 1));
            if (!ep.matches()) return null;
            int number = Integer.parseInt(ep.group(1));
            if (number == 0 || (!selected.isEmpty() && (selected.size() != 1 || !selected.contains(number)))) return null;
            Matcher season = SEASON.matcher(slug);
            if (season.matches()) return new Episode(season.group(1).replace('-', ' '), Integer.parseInt(season.group(2)), number);
            return new Episode(slug.replace('-', ' '), 1, number);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
