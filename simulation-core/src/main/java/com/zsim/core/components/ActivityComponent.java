package com.zsim.core.components;

import com.zsim.core.schedule.ActivityType;

import java.util.Objects;

public final class ActivityComponent implements Component {

    private ActivityType intendedActivity =
            ActivityType.IDLE;

    private ActivityType currentActivity =
            ActivityType.IDLE;

    public ActivityType getIntendedActivity() {
        return intendedActivity;
    }

    public ActivityType getCurrentActivity() {
        return currentActivity;
    }

    public void setIntendedActivity(ActivityType activity) {
        intendedActivity = Objects.requireNonNull(activity);
    }

    public void setCurrentActivity(ActivityType activity) {
        currentActivity = Objects.requireNonNull(activity);
    }
}
