package fr.animesync.partage;

import java.net.URI;
import java.util.Locale;

final class Sites {
    private static String host(String url) {
        String checked=VideoLinks.safe(url);
        return checked.isEmpty()?"":URI.create(checked).getHost().toLowerCase(Locale.ROOT);
    }

    static boolean sama(String url) {
        return host(url).matches("(?:www\\.)?anime-sama\\.(?:tv|to)");
    }

    static boolean voir(String url) {
        return VoiranimePage.domain(host(url)) || host(url).matches("(?:(?:www|v[0-9]+)\\.)?(?:voiranime\\.(?:com|tv|to)|voir-anime\\.to)");
    }

    static String name(String url) {
        if(sama(url))return "Anime-Sama";
        if(voir(url))return "Voiranime";
        return "";
    }

    static String canonical(String url) {
        VoiranimePage.Route route=VoiranimePage.route(url);
        if(route!=null)return route.url;
        if(sama(url) && host(url).endsWith(".to") && ShareLink.resolve(url,1)!=null)
            return "https://anime-sama.tv"+URI.create(url).getRawPath();
        return url;
    }

    static boolean seasonPage(String url) {
        return sama(url) && ShareLink.resolve(url,1)!=null;
    }

    static String language(String url,String language) {
        if(!seasonPage(url) || !(language.equals("vf") || language.equals("vostfr")))return "";
        return canonical(url).replaceFirst("/(?:vf|vostfr)/?(?:[?].*)?$","/"+language+"/");
    }
}
