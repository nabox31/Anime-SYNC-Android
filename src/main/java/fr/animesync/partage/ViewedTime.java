package fr.animesync.partage;

import java.util.*;

/** Union of played media intervals within this episode, without counting skips or replays twice. */
final class ViewedTime {
    private final NavigableMap<Long,Long> intervals=new TreeMap<>();
    private long start=-1;

    void reset() {intervals.clear();start=-1;}

    void start(long position) {
        if(start<0 && position>=0)start=position;
    }

    void stop(long position) {
        long left=start;
        start=-1;
        if(left<0 || position<=left)return;
        long right=position;
        Map.Entry<Long,Long> previous=intervals.floorEntry(left);
        if(previous!=null && previous.getValue()>=left)left=previous.getKey();
        Map.Entry<Long,Long> next;
        while((next=intervals.ceilingEntry(left))!=null && next.getKey()<=right) {
            right=Math.max(right,next.getValue());
            intervals.remove(next.getKey());
        }
        // Keep space bounded even under a very high number of discontinuities.
        if(intervals.size()<512)intervals.put(left,right);
    }

    boolean complete(long duration) {
        if(duration<=0)return false;
        long watched=0;
        for(Map.Entry<Long,Long> interval:intervals.entrySet()) {
            if(interval.getKey()>=duration)break;
            watched+=Math.min(duration,interval.getValue())-interval.getKey();
        }
        return watched>=duration*0.8;
    }
}
