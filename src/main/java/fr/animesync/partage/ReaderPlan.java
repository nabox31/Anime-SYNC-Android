package fr.animesync.partage;

import java.util.*;
import fr.animesync.partage.VideoLinks.Link;
import fr.animesync.partage.VoiranimePage.Reader;

/** One play gesture, one ordered, finite list of readers. No address survives the session. */
final class ReaderPlan {
    private static final int MAX_READERS=6, MAX_VARIANTS=2;
    private final List<Reader> queue=new ArrayList<>();
    private final Set<String> attempted=new HashSet<>();
    private final Deque<Link> alternatives=new ArrayDeque<>();
    private int index;
    final boolean automatic;

    ReaderPlan(VoiranimePage page,Reader selected,String lastGood) {
        this(page,selected,lastGood,new ReaderOrder(),0L);
    }

    ReaderPlan(VoiranimePage page,Reader selected,String lastGood,ReaderOrder order,long now) {
        automatic=selected==null;
        if(!automatic) {
            queue.add(selected);
            return;
        }
        List<Reader> sorted=new ArrayList<>(page.readers);
        sorted.removeIf(r->order.manual(r.link.host()));
        sorted.sort(Comparator.comparingInt(r->order.rank(r,lastGood,now)));
        Set<String> seen=new HashSet<>();
        for(Reader reader:sorted) {
            if(seen.add(reader.link.url))queue.add(reader);
            if(queue.size()==MAX_READERS)break;
        }
    }

    int size(){return queue.size();}
    int number(){return index;}
    boolean hasNext(){return index<size();}

    Reader next() {
        alternatives.clear();
        return hasNext()?queue.get(index++):null;
    }

    void offer(List<Link> items) {
        for(Link item:items) {
            if(alternatives.size()>=MAX_VARIANTS)break;
            if(item.playable() && !VideoLinks.safe(item.url).isEmpty() && !attempted.contains(item.url))
                alternatives.add(item);
        }
    }

    Link take() {
        while(!alternatives.isEmpty()) {
            Link media=alternatives.remove();
            if(attempted.add(media.url))return media;
        }
        return null;
    }
}
