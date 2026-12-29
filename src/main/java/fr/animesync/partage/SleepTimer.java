package fr.animesync.partage;

/** All time values are elapsed realtime, never calendar time. */
final class SleepTimer {
    static final int[] MINUTES={15,30,45,60,90};
    private long deadline;
    private int episodes;

    void disable(){deadline=0;episodes=0;}
    void minutes(int count,long now) {
        if(count<1 || count>180)throw new IllegalArgumentException();
        episodes=0;
        deadline=now+count*60000L;
    }
    void plan(int count,int minutes,long now) {
        if(count<1 || count>240 || minutes<1 || minutes>240)throw new IllegalArgumentException();
        episodes=count;
        deadline=now+minutes*60000L;
    }
    void after(int count){
        if(count<1 || count>3)throw new IllegalArgumentException();
        deadline=0;
        episodes=count;
    }
    long remaining(long now){return Math.max(0,deadline-now);}
    boolean scheduled(){return deadline>0;}
    boolean enabled(){return scheduled() || episodes>0;}
    boolean expired(long now){return scheduled() && now>=deadline;}
    boolean onEnd(long now) {
        if(expired(now) || (episodes>0 && --episodes==0)) {
            disable();
            return true;
        }
        return false;
    }
    String label(long now) {
        if(scheduled())return ((remaining(now)+59999)/60000)+" min";
        if(episodes==1)return "Fin d’épisode";
        return episodes>1?episodes+" épisodes":"Minuteur";
    }
}
