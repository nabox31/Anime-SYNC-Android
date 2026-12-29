package fr.animesync.partage;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class UpdateJob extends JobService {
    private Updates.Check check;
    @Override public boolean onStartJob(JobParameters args) {
        if(!Updates.automatic(this))return false;
        check=Updates.check(this,false,ok->{check=null;jobFinished(args,false);});
        return true;
    }
    @Override public boolean onStopJob(JobParameters args) {
        if(check!=null)check.stop();
        check=null;
        return false;
    }
}
