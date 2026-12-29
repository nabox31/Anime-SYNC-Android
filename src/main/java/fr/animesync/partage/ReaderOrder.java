package fr.animesync.partage;

import android.content.SharedPreferences;
import java.util.*;
import fr.animesync.partage.VoiranimePage.Reader;

/** Persist explicit host choices only. Temporary failures belong to one open player. */
final class ReaderOrder {
    private static final String PREFERRED="player.preferredHost",MANUAL="player.manualHosts";
    private static final long RETRY_AFTER=10*60000L;
    private static final int LIMIT=32;
    private final Set<String> manual=new HashSet<>();
    private final LinkedHashMap<String,Long> failures=new LinkedHashMap<>();
    private String preferred="";

    void read(SharedPreferences prefs) {
        preferred=prefs.getString(PREFERRED,"");
        manual.clear();
        manual.addAll(prefs.getStringSet(MANUAL,Collections.emptySet()));
    }

    void save(SharedPreferences prefs) {
        prefs.edit().putString(PREFERRED,preferred).putStringSet(MANUAL,new HashSet<>(manual)).apply();
    }

    void reset(){preferred="";manual.clear();failures.clear();}
    boolean preferred(String host){return !host.isEmpty() && host.equals(preferred);}
    boolean manual(String host){return manual.contains(host);}
    void prefer(String host){preferred=host;manual.remove(host);failures.remove(host);}
    void normal(String host){
        if(preferred(host))preferred="";
        manual.remove(host);
        failures.remove(host);
    }
    boolean exclude(String host) {
        if(manual.size()>=LIMIT && !manual(host))return false;
        normal(host);
        manual.add(host);
        return true;
    }

    void failed(String host,long now) {
        failures.remove(host);
        failures.put(host,now);
        if(failures.size()>LIMIT)failures.remove(failures.keySet().iterator().next());
    }
    void succeeded(String host){failures.remove(host);}
    boolean delayed(String host,long now) {
        Long time=failures.get(host);
        return time!=null && now>=time && now-time<RETRY_AFTER;
    }
    int rank(Reader reader,String lastGood,long now) {
        String host=reader.link.host();
        int priority=preferred(host)?0:reader.link.playable()?1:host.equalsIgnoreCase(lastGood)?2:3;
        return delayed(host,now)?priority+4:priority;
    }
}
